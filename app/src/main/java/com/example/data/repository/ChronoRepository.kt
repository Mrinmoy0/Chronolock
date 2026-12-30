package com.example.data.repository

import android.graphics.drawable.Drawable
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ChronoDao
import com.example.data.db.ChronoDatabase
import com.example.data.db.StudyScheduleEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.StudySubject
import com.example.data.prefs.BlockerStateBridge
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.data.model.StrictnessTier
import kotlinx.coroutines.flow.Flow

class ChronoRepository(
    private val dao: ChronoDao,
    private val installedAppsRepository: InstalledAppsRepository,
    val bridge: BlockerStateBridge,
    val settings: SettingsRepository,
) {
    val subjects: Flow<List<StudySubject>> = dao.observeSubjects()
    val blockedApps: Flow<List<BlockedAppEntity>> = dao.observeBlockedApps()
    val blockedAppCount: Flow<Int> = dao.observeBlockedAppCount()
    val sessions: Flow<List<StudySessionEntity>> = dao.observeSessions()
    val schedules: Flow<List<StudyScheduleEntity>> = dao.observeSchedules()
    val userSettings: Flow<UserSettings> = settings.settingsFlow

    suspend fun ensureSeededAndSyncApps() {
        ChronoDatabase.seedDefaultsIfEmpty(dao)
        val installed = installedAppsRepository.discoverLaunchableApps()
        val installedPkgSet = installed.map { it.packageName }.toSet()
        dao.insertAppsIgnore(installed)
        for (pkg in installedPkgSet) {
            dao.setAppInstalled(pkg, true)
        }
        syncBlockedPackagesToBridge()
    }

    suspend fun syncBlockedPackagesToBridge(): Set<String> {
        val blocked = dao.getBlockedPackageNames().toSet()
        bridge.updateBlockedPackages(blocked)
        return blocked
    }

    fun getAppIcon(packageName: String): Drawable? = installedAppsRepository.getAppIcon(packageName)

    suspend fun toggleAppBlocked(packageName: String, blocked: Boolean) {
        dao.setAppBlocked(packageName, blocked)
        syncBlockedPackagesToBridge()
    }

    suspend fun blockAllSocialApps() {
        val list = dao.getBlockedPackageNames() // warm
        val apps = installedAppsRepository.discoverLaunchableApps()
        val youtubePkg = com.example.data.model.YOUTUBE_PACKAGE
        apps.filter {
            it.category.name == "SOCIAL" ||
                (it.category.name == "VIDEO" && it.packageName != youtubePkg)
        }.forEach {
            dao.setAppBlocked(it.packageName, true)
        }
        com.example.data.model.KNOWN_SOCIAL_CATALOG
            .filter { it.packageName != youtubePkg }
            .forEach {
                dao.setAppBlocked(it.packageName, true)
            }
        syncBlockedPackagesToBridge()
        list.size // keep read explicit
    }

    suspend fun recordBlockedAttempt(packageName: String, sessionId: Long) {
        dao.incrementAppBlockedCount(packageName)
        if (sessionId > 0L) {
            dao.incrementSessionBlockedAttempts(sessionId)
        }
    }

    suspend fun addSubject(name: String, colorIndex: Int, targetWeeklyMinutes: Int = 240): Long {
        return dao.insertSubject(
            StudySubject(
                name = name.trim(),
                colorIndex = colorIndex,
                targetWeeklyMinutes = targetWeeklyMinutes,
            )
        )
    }

    suspend fun deleteSubject(subject: StudySubject) {
        dao.deleteSubject(subject)
    }

    suspend fun insertSession(session: StudySessionEntity): Long = dao.insertSession(session)

    suspend fun getAllSessionsOnce(): List<StudySessionEntity> = dao.getAllSessionsOnce()

    suspend fun mergeRestoredSessions(cloudSessions: List<StudySessionEntity>): Int {
        if (cloudSessions.isEmpty()) return 0
        val existingKeys = dao.getAllSessionsOnce().map { sessionDedupKey(it) }.toSet()
        val missing = cloudSessions.filter { sessionDedupKey(it) !in existingKeys }
        if (missing.isNotEmpty()) {
            dao.insertSessions(missing)
        }
        return missing.size
    }

    private fun sessionDedupKey(s: StudySessionEntity): String =
        "${s.startEpochMs}_${s.actualEndEpochMs}_${s.completedMinutes}_${s.statusName}"

    suspend fun deleteSession(id: Long) = dao.deleteSessionById(id)

    suspend fun saveSchedule(schedule: StudyScheduleEntity): Long {
        return dao.insertSchedule(schedule)
    }

    suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
        dao.setScheduleEnabled(id, enabled)
    }

    suspend fun deleteSchedule(id: Long) {
        dao.deleteScheduleById(id)
    }

    suspend fun getBlockedPackagesSnapshot(): Set<String> = dao.getBlockedPackageNames().toSet()

    suspend fun updateDefaultStrictness(tier: StrictnessTier) = settings.setDefaultStrictness(tier)
}
