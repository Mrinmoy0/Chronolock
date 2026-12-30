package com.example.ui

import android.app.Application
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChronoLockApp
import com.example.R
import com.example.data.db.BlockedAppEntity
import com.example.data.db.StudyScheduleEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.StudySubject
import com.example.data.model.AppCategory
import com.example.data.model.DEFAULT_PRESETS
import com.example.data.model.PomodoroPreset
import com.example.data.model.StrictnessTier
import com.example.data.model.TimerPhase
import com.example.data.prefs.UserSettings
import com.example.data.remote.CloudProgressRepository
import com.example.data.remote.LeaderboardFormatters
import com.example.data.remote.LeaderboardRepository
import com.example.data.remote.LocalLeaderboardStats
import com.example.domain.AnalyticsCalculator
import com.example.domain.TimerState
import com.example.service.BlockerPermissionStatus
import com.example.service.PermissionStatusHelper
import com.example.service.ScheduleAlarmReceiver
import com.example.ui.auth.authStateFlow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DailyFocusBar(
    val dayLabel: String,
    val completedMinutes: Int,
    val brokenCount: Int,
    val isToday: Boolean,
)

data class SubjectSummary(
    val subjectName: String,
    val colorIndex: Int,
    val totalMinutes: Int,
    val sessionCount: Int,
)

data class FocusAnalytics(
    val punctualityScorePercent: Int = 100,
    val completedCount: Int = 0,
    val brokenCount: Int = 0,
    val totalSessions: Int = 0,
    val todayMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val totalCompletedMinutes: Int = 0,
    val currentStreakDays: Int = 0,
    val totalDistractionsBlocked: Int = 0,
    val totalFineRs: Int = 0,
    val earlyStopFineRs: Int = 0,
    val appPassFineRs: Int = 0,
    val dailyBars: List<DailyFocusBar> = emptyList(),
    val subjectBreakdown: List<SubjectSummary> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChronoLockApp
    private val repository = app.container.repository
    private val timerEngine = app.container.timerEngine

    val timerState: StateFlow<TimerState> = timerEngine.state

    val subjects: StateFlow<List<StudySubject>> = repository.subjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedApps: StateFlow<List<BlockedAppEntity>> = repository.blockedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val schedules: StateFlow<List<StudyScheduleEntity>> = repository.schedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<StudySessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userSettings: StateFlow<UserSettings> = repository.userSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val analytics: StateFlow<FocusAnalytics> = combine(sessions, blockedApps, userSettings) { list, apps, settings ->
        computeAnalytics(list, apps, settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusAnalytics())

    private val _permissionStatus = MutableStateFlow(PermissionStatusHelper.checkStatus(application))
    val permissionStatus: StateFlow<BlockerPermissionStatus> = _permissionStatus.asStateFlow()

    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    private val _selectedAppCategory = MutableStateFlow<AppCategory?>(null)
    val selectedAppCategory: StateFlow<AppCategory?> = _selectedAppCategory.asStateFlow()

    private val _onlyBlockedFilter = MutableStateFlow(false)
    val onlyBlockedFilter: StateFlow<Boolean> = _onlyBlockedFilter.asStateFlow()

    private val _todayAppUsageMinutes = MutableStateFlow<Map<String, Int>>(emptyMap())
    val todayAppUsageMinutes: StateFlow<Map<String, Int>> = _todayAppUsageMinutes.asStateFlow()

    private val _isCloudSynced = MutableStateFlow(false)
    val isCloudSynced: StateFlow<Boolean> = _isCloudSynced.asStateFlow()

    private val autoSyncMutex = Mutex()
    private var lastAutoSyncedUid: String? = null
    private var lastAutoSyncedSignature: String? = null
    private var restoredForUid: String? = null
    private val uploadedSessionKeys = mutableSetOf<String>()

    private val cloudProgressRepo: CloudProgressRepository? by lazy {
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull() ?: return@lazy null
        val databaseId = runCatching { app.getString(R.string.firestore_database_id) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return@lazy null
        val firestore = runCatching { FirebaseFirestore.getInstance(databaseId) }.getOrNull() ?: return@lazy null
        CloudProgressRepository(firestore, firebaseAuth)
    }

    init {
        viewModelScope.launch {
            repository.blockedAppCount.collect { count ->
                timerEngine.updateBlockedCount(count)
            }
        }
        viewModelScope.launch {
            repository.settings.checkAndApplyMonthlyFineReset()
        }
        viewModelScope.launch {
            var restoredInitialPreset = false
            var lastUsageKeys: Set<String>? = null
            repository.userSettings.collect { settings ->
                repository.bridge.setBlockYouTubeShorts(settings.blockYouTubeShorts)
                repository.bridge.setDailyAppLimits(settings.appDailyLimits)
                if (settings.appDailyLimits.keys != lastUsageKeys) {
                    lastUsageKeys = settings.appDailyLimits.keys.toSet()
                    refreshTodayAppUsage(settings.appDailyLimits.keys)
                }
                if (timerEngine.state.value.phase == TimerPhase.IDLE) {
                    timerEngine.selectStrictness(StrictnessTier.IRONCLAD)
                    if (!restoredInitialPreset) {
                        restoredInitialPreset = true
                        if (settings.selectedPresetId == "custom") {
                            timerEngine.configureCustomDurations(
                                settings.customFocusMinutes,
                                settings.customShortBreakMinutes,
                                settings.customLongBreakMinutes,
                            )
                        } else {
                            DEFAULT_PRESETS.firstOrNull { it.id == settings.selectedPresetId }?.let { preset ->
                                timerEngine.configurePreset(preset)
                            }
                        }
                    }
                }
            }
        }
        observeAndSyncAccountStats()
    }

    /**
     * Restores up to 35 days (1 full month + 1-week buffer) of private session history and fines
     * on sign-in / reinstall BEFORE pushing any local stats, then immediately backs up every new
     * session, 7-day rolling total, fine, and leaderboard update to Firestore from any tab.
     */
    private fun observeAndSyncAccountStats() {
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull() ?: return
        val databaseId = runCatching { app.getString(R.string.firestore_database_id) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return
        val firestore = runCatching { FirebaseFirestore.getInstance(databaseId) }.getOrNull() ?: return
        val leaderboardRepo = LeaderboardRepository(firestore, firebaseAuth)
        val progressRepo = cloudProgressRepo ?: return

        viewModelScope.launch {
            combine(
                repository.sessions,
                repository.blockedApps,
                repository.userSettings,
                firebaseAuth.authStateFlow(),
            ) { sessionList, appList, settings, user ->
                Triple(user, Triple(sessionList, appList, settings), computeAnalytics(sessionList, appList, settings))
            }.collect { (user, raw, snapshot) ->
                val (sessionList, _, settings) = raw
                if (user == null) {
                    lastAutoSyncedUid = null
                    lastAutoSyncedSignature = null
                    restoredForUid = null
                    uploadedSessionKeys.clear()
                    _isCloudSynced.value = false
                    return@collect
                }

                // Step 1: On first sign-in / app open (including fresh reinstall days later),
                // ALWAYS restore cloud sessions & fines into local Room/DataStore BEFORE writing!
                val needsRestore = restoredForUid != user.uid
                if (needsRestore) {
                    var restoredAny = false
                    autoSyncMutex.withLock {
                        if (restoredForUid != user.uid && firebaseAuth.currentUser?.uid == user.uid) {
                            uploadedSessionKeys.clear()
                            lastAutoSyncedUid = user.uid
                            lastAutoSyncedSignature = null
                            val restoreResult = progressRepo.fetchRestoreBundle(user.uid)
                            restoreResult.onSuccess { (cloudSessions, meta) ->
                                restoredForUid = user.uid
                                _isCloudSynced.value = true
                                cloudSessions.forEach { uploadedSessionKeys.add(CloudProgressRepository.sessionKeyFor(it)) }
                                val mergedCount = repository.mergeRestoredSessions(cloudSessions)
                                if (meta != null) {
                                    val metaMonthKey = meta.updatedAt?.toDate()?.let { date ->
                                        val cal = java.util.Calendar.getInstance().apply { time = date }
                                        "%04d-%02d".format(
                                            cal.get(java.util.Calendar.YEAR),
                                            cal.get(java.util.Calendar.MONTH) + 1,
                                        )
                                    }
                                    val sameMonthAsCloud = metaMonthKey == null ||
                                        metaMonthKey == com.example.data.prefs.SettingsRepository.currentMonthKey()
                                    repository.settings.restoreProgressIfHigher(
                                        cloudTotalFineRs = if (sameMonthAsCloud) meta.totalFineRs.toInt() else 0,
                                        cloudEarlyStopFineRs = if (sameMonthAsCloud) meta.earlyStopFineRs.toInt() else 0,
                                        cloudAppPassFineRs = if (sameMonthAsCloud) meta.appPassFineRs.toInt() else 0,
                                        cloudDailyGoalMinutes = meta.dailyGoalMinutes.toInt(),
                                    )
                                }
                                if (settings.profileDisplayName.isBlank()) {
                                    val cloudName = leaderboardRepo.fetchMyDisplayName(user.uid)
                                    if (!cloudName.isNullOrBlank()) {
                                        repository.settings.setProfileDisplayName(cloudName)
                                    }
                                }
                                if (mergedCount > 0) restoredAny = true
                                // Also upload any local sessions missing from cloud (e.g. studied offline before signing in)
                                val missingLocal = repository.getAllSessionsOnce().filter {
                                    CloudProgressRepository.sessionKeyFor(it) !in uploadedSessionKeys
                                }
                                if (missingLocal.isNotEmpty()) {
                                    progressRepo.uploadSessionsBatch(user.uid, missingLocal).onSuccess {
                                        missingLocal.forEach { uploadedSessionKeys.add(CloudProgressRepository.sessionKeyFor(it)) }
                                    }
                                }
                            }.onFailure { err ->
                                Log.w("MainViewModel", "Cloud restore failed", err)
                            }
                        }
                    }
                    // If restore inserted new sessions into Room, wait for the immediate re-emission
                    // with the merged dataset before syncing leaderboard totals.
                    if (restoredAny) return@collect
                }

                // Step 2: Immediately back up any newly completed / broken local sessions
                val pendingUploads = sessionList.filter {
                    CloudProgressRepository.sessionKeyFor(it) !in uploadedSessionKeys
                }
                if (pendingUploads.isNotEmpty() && restoredForUid == user.uid) {
                    autoSyncMutex.withLock {
                        if (firebaseAuth.currentUser?.uid == user.uid) {
                            progressRepo.uploadSessionsBatch(user.uid, pendingUploads).onSuccess {
                                pendingUploads.forEach {
                                    uploadedSessionKeys.add(CloudProgressRepository.sessionKeyFor(it))
                                }
                                _isCloudSynced.value = true
                            }.onFailure { err ->
                                Log.w("MainViewModel", "Cloud session upload failed", err)
                            }
                        }
                    }
                }

                // Grant 1 free waiver pass for every new 7-day study streak milestone
                if (snapshot.currentStreakDays >= com.example.data.prefs.SettingsRepository.STREAK_REWARD_INTERVAL_DAYS) {
                    repository.settings.checkAndGrantStreakReward(snapshot.currentStreakDays)
                }

                // Step 3: Immediately sync progress meta & leaderboard totals
                val stats = LocalLeaderboardStats(
                    totalFocusMinutes = snapshot.totalCompletedMinutes,
                    weekFocusMinutes = snapshot.weekMinutes,
                    todayFocusMinutes = snapshot.todayMinutes,
                    completedSessions = snapshot.completedCount,
                    currentStreakDays = snapshot.currentStreakDays,
                    punctualityScore = snapshot.punctualityScorePercent,
                    distractionsBlocked = snapshot.totalDistractionsBlocked,
                    totalFineRs = snapshot.totalFineRs,
                )
                val sig = listOf(
                    stats.totalFocusMinutes,
                    stats.weekFocusMinutes,
                    stats.todayFocusMinutes,
                    stats.completedSessions,
                    stats.currentStreakDays,
                    stats.punctualityScore,
                    stats.distractionsBlocked,
                    stats.totalFineRs,
                    settings.dailyGoalMinutes,
                ).joinToString("|")

                val hasAnyData = stats.totalFocusMinutes > 0 ||
                    stats.completedSessions > 0 ||
                    stats.totalFineRs > 0 ||
                    stats.distractionsBlocked > 0
                if (lastAutoSyncedSignature == null && !hasAnyData) return@collect
                if (sig == lastAutoSyncedSignature) return@collect

                val preferredName = LeaderboardFormatters.sanitizeDisplayName(
                    settings.profileDisplayName.takeIf { it.isNotBlank() }
                        ?: user.displayName?.takeIf { it.isNotBlank() }
                        ?: user.email?.substringBefore("@")
                        ?: "Focused Learner"
                )
                autoSyncMutex.withLock {
                    if (firebaseAuth.currentUser?.uid != user.uid) return@withLock
                    progressRepo.syncProgressMeta(
                        userId = user.uid,
                        settings = settings,
                        totalDistractionsBlocked = stats.distractionsBlocked,
                    )
                    val result = leaderboardRepo.syncMyEntry(
                        userId = user.uid,
                        preferredDisplayName = preferredName,
                        stats = stats,
                        listed = true,
                        existingEntry = null,
                    )
                    result.onSuccess {
                        lastAutoSyncedSignature = sig
                        _isCloudSynced.value = true
                    }.onFailure { err ->
                        Log.w("MainViewModel", "Instant account sync failed", err)
                    }
                }
            }
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionStatusHelper.checkStatus(app)
        refreshTodayAppUsage(userSettings.value.appDailyLimits.keys)
        viewModelScope.launch { repository.settings.checkAndApplyMonthlyFineReset() }
    }

    fun refreshPermissionsAndGet(): BlockerPermissionStatus {
        val latest = PermissionStatusHelper.checkStatus(app)
        _permissionStatus.value = latest
        refreshTodayAppUsage(userSettings.value.appDailyLimits.keys)
        return latest
    }

    private fun refreshTodayAppUsage(packages: Set<String>) {
        if (packages.isEmpty()) {
            _todayAppUsageMinutes.value = emptyMap()
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _todayAppUsageMinutes.value = com.example.service.AppUsageHelper.getTodayUsageMap(app, packages)
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            repository.ensureSeededAndSyncApps()
        }
    }

    fun getAppIcon(packageName: String): Drawable? = repository.getAppIcon(packageName)

    // Timer controls
    fun selectPreset(preset: PomodoroPreset) {
        timerEngine.configurePreset(preset)
        viewModelScope.launch { repository.settings.setSelectedPreset(preset.id) }
    }

    fun setCustomDurations(focusMin: Int, shortBreakMin: Int, longBreakMin: Int) {
        timerEngine.configureCustomDurations(focusMin, shortBreakMin, longBreakMin)
        viewModelScope.launch {
            repository.settings.setCustomDurations(focusMin, shortBreakMin, longBreakMin)
        }
    }

    fun selectSubject(subject: StudySubject) {
        timerEngine.selectSubject(subject.id, subject.name, subject.colorIndex)
    }

    fun selectStrictness(tier: StrictnessTier) {
        timerEngine.selectStrictness(StrictnessTier.IRONCLAD)
        viewModelScope.launch { repository.updateDefaultStrictness(StrictnessTier.IRONCLAD) }
    }

    fun startFocus() {
        timerEngine.startFocusSession()
    }

    fun startScheduledBlock(schedule: StudyScheduleEntity) {
        timerEngine.startFocusSession(
            overrideSubjectId = schedule.subjectId,
            overrideSubjectName = schedule.subjectName,
            overrideColorIndex = schedule.subjectColorIndex,
            overrideFocusMinutes = schedule.focusMinutes,
            overrideBreakMinutes = schedule.breakMinutes,
            overrideRounds = schedule.rounds,
            overrideStrictness = schedule.strictness,
        )
    }

    fun startBreak(isLong: Boolean = false) = timerEngine.startBreakPhase(isLong)

    fun togglePause() = timerEngine.togglePause()

    fun skipBreak() = timerEngine.skipBreak()

    fun emergencyAbort(useFreePass: Boolean = false) = timerEngine.emergencyAbortSession(useFreePass)

    fun clearBanner() = timerEngine.clearBanner()

    // App blocker controls
    fun setSearchQuery(query: String) {
        _appSearchQuery.value = query
    }

    fun selectCategoryFilter(category: AppCategory?, onlyBlocked: Boolean = false) {
        _selectedAppCategory.value = category
        _onlyBlockedFilter.value = onlyBlocked
    }

    fun toggleAppBlocked(appEntity: BlockedAppEntity, blocked: Boolean) {
        viewModelScope.launch {
            repository.toggleAppBlocked(appEntity.packageName, blocked)
        }
    }

    fun blockAllSocial() {
        viewModelScope.launch {
            repository.blockAllSocialApps()
        }
    }

    // Settings
    fun setBlockYouTubeShorts(enabled: Boolean) {
        repository.bridge.setBlockYouTubeShorts(enabled)
        viewModelScope.launch { repository.settings.setBlockYouTubeShorts(enabled) }
    }

    fun saveExamPlan(title: String, dateEpochMs: Long, totalHours: Int, applyAsDailyGoal: Boolean) {
        viewModelScope.launch {
            repository.settings.setExamPlan(title, dateEpochMs, totalHours)
            if (applyAsDailyGoal) {
                val suggested = com.example.domain.ExamCountdownHelper.suggestedDailyMinutes(
                    examDateEpochMs = dateEpochMs,
                    totalTargetHours = totalHours,
                )
                repository.settings.setDailyGoalMinutes(suggested)
            }
        }
    }

    fun clearExamPlan() {
        viewModelScope.launch { repository.settings.clearExamPlan() }
    }

    fun setAppDailyLimit(packageName: String, limitMinutes: Int) {
        viewModelScope.launch {
            repository.settings.setAppDailyLimit(packageName, limitMinutes)
            val updated = userSettings.value.appDailyLimits.toMutableMap().apply {
                if (limitMinutes <= 0) remove(packageName) else put(packageName, limitMinutes.coerceIn(5, 240))
            }
            repository.bridge.setDailyAppLimits(updated)
            refreshTodayAppUsage(updated.keys)
        }
    }

    fun removeAppDailyLimit(packageName: String) {
        setAppDailyLimit(packageName, 0)
    }

    fun setLockDuringBreaks(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setLockDuringBreaks(enabled) }
    }

    fun setAutoStartNextPhase(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setAutoStartNextPhase(enabled) }
    }

    fun setSoundChimeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setSoundChimeEnabled(enabled) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setHapticEnabled(enabled) }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { repository.settings.setDailyGoalMinutes(minutes) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setDarkTheme(enabled) }
    }

    fun setDesignTemplate(templateId: String, isDark: Boolean) {
        viewModelScope.launch { repository.settings.setDesignTemplate(templateId, isDark) }
    }

    fun setProfileDisplayName(name: String) {
        val safe = LeaderboardFormatters.sanitizeDisplayName(name)
        viewModelScope.launch {
            repository.settings.setProfileDisplayName(safe)
        }
    }

    // Subjects
    fun addSubject(name: String, colorIndex: Int, weeklyGoalMin: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.addSubject(name, colorIndex, weeklyGoalMin)
            timerEngine.selectSubject(id, name.trim(), colorIndex)
        }
    }

    fun deleteSubject(subject: StudySubject) {
        viewModelScope.launch { repository.deleteSubject(subject) }
    }

    // Schedules
    fun saveSchedule(schedule: StudyScheduleEntity) {
        viewModelScope.launch {
            val id = repository.saveSchedule(schedule)
            val saved = schedule.copy(id = id)
            ScheduleAlarmReceiver.scheduleNextAlarm(app, saved)
        }
    }

    fun toggleScheduleEnabled(schedule: StudyScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.setScheduleEnabled(schedule.id, enabled)
            val updated = schedule.copy(isEnabled = enabled)
            ScheduleAlarmReceiver.scheduleNextAlarm(app, updated)
        }
    }

    fun deleteSchedule(schedule: StudyScheduleEntity) {
        viewModelScope.launch {
            ScheduleAlarmReceiver.cancelAlarm(app, schedule)
            repository.deleteSchedule(schedule.id)
        }
    }

    // Session log (deletes both locally and from private cloud backup)
    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val existing = repository.getAllSessionsOnce().firstOrNull { it.id == sessionId }
            repository.deleteSession(sessionId)
            if (existing != null) {
                val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                if (!uid.isNullOrBlank()) {
                    val key = CloudProgressRepository.sessionKeyFor(existing)
                    uploadedSessionKeys.remove(key)
                    cloudProgressRepo?.deleteSession(uid, existing)
                }
            }
        }
    }

    private fun computeAnalytics(
        allSessions: List<StudySessionEntity>,
        apps: List<BlockedAppEntity>,
        settings: UserSettings,
    ): FocusAnalytics = AnalyticsCalculator.compute(
        allSessions = allSessions,
        apps = apps,
        settings = settings,
    )
}
