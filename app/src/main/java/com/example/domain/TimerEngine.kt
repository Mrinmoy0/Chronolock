package com.example.domain

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.db.StudySessionEntity
import com.example.data.model.PomodoroPreset
import com.example.data.model.SessionStatus
import com.example.data.model.StrictnessTier
import com.example.data.model.TimerPhase
import com.example.data.prefs.ActiveLockSnapshot
import com.example.data.repository.ChronoRepository
import com.example.service.FocusTimerService
import com.example.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TimerState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isAppLockActive: Boolean = false,
    val strictness: StrictnessTier = StrictnessTier.IRONCLAD,
    val subjectId: Long = 0L,
    val subjectName: String = "Focus Session",
    val subjectColorIndex: Int = 0,
    val presetName: String = "25/5 Classic",
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val roundsPerCycle: Int = 4,
    val currentRound: Int = 1,
    val totalDurationMs: Long = 25L * 60_000L,
    val remainingMs: Long = 25L * 60_000L,
    val startEpochMs: Long = 0L,
    val targetEndEpochMs: Long = 0L,
    val blockedAppsCount: Int = 0,
    val blockedAttemptsThisSession: Int = 0,
    val lastInterceptedApp: String = "",
    val activeSessionId: Long = 0L,
    val statusBanner: String? = null,
    val lastCompletedSummary: String? = null,
) {
    val progress: Float
        get() = if (totalDurationMs <= 0L) 0f
        else ((totalDurationMs - remainingMs).toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

    val formattedRemaining: String
        get() {
            val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

    val formattedTargetEnd: String
        get() {
            if (targetEndEpochMs <= 0L) {
                val projected = System.currentTimeMillis() + remainingMs
                return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(projected))
            }
            return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(targetEndEpochMs))
        }

    val canPause: Boolean
        get() = phase != TimerPhase.IDLE && (phase != TimerPhase.FOCUS || strictness.allowPause)

    val isStrictLockedFocus: Boolean
        get() = phase == TimerPhase.FOCUS && isRunning && !strictness.allowPause
}

/**
 * Monotonic, drift-free punctual Pomodoro engine backed by SystemClock.elapsedRealtime().
 */
class TimerEngine(
    private val context: Context,
    private val repository: ChronoRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var targetElapsedMs: Long = 0L
    private var pausedRemainingMs: Long = 0L

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var sessionLoggedForCurrentRun: Boolean = false

    init {
        restoreIfActive()
    }

    private fun restoreIfActive() {
        val snap = repository.bridge.readSnapshot()
        if (!snap.isLocked || snap.phase == TimerPhase.IDLE) return

        val now = System.currentTimeMillis()
        val fullDurationMs = if (snap.totalDurationMs > 0L) {
            snap.totalDurationMs
        } else {
            snap.focusMinutes.coerceIn(1, 180) * 60_000L
        }
        val safeStartEpoch = if (snap.startEpochMs > 0L) {
            snap.startEpochMs
        } else {
            (snap.targetEndEpochMs - fullDurationMs).takeIf { it > 0L } ?: (now - fullDurationMs)
        }

        // Case 1: Session was paused cleanly in Standard mode
        if (snap.isPaused && snap.pausedRemainingMs > 0L) {
            pausedRemainingMs = snap.pausedRemainingMs
            sessionLoggedForCurrentRun = false
            _state.update {
                it.copy(
                    phase = snap.phase,
                    isRunning = false,
                    isPaused = true,
                    isAppLockActive = true,
                    strictness = StrictnessTier.IRONCLAD,
                    subjectId = snap.subjectId,
                    subjectName = snap.subjectName,
                    subjectColorIndex = snap.subjectColorIndex,
                    focusMinutes = snap.focusMinutes,
                    shortBreakMinutes = snap.shortBreakMinutes,
                    longBreakMinutes = snap.longBreakMinutes,
                    currentRound = snap.currentRound,
                    roundsPerCycle = snap.roundsPerCycle,
                    startEpochMs = safeStartEpoch,
                    targetEndEpochMs = 0L,
                    remainingMs = pausedRemainingMs,
                    totalDurationMs = fullDurationMs,
                    blockedAppsCount = snap.blockedPackages.size,
                    blockedAttemptsThisSession = snap.blockedAttempts,
                    lastInterceptedApp = snap.lastBlockedAppName,
                    activeSessionId = snap.sessionId,
                )
            }
            return
        }

        // Case 2: Session is still running
        if (snap.targetEndEpochMs > now) {
            val remaining = (snap.targetEndEpochMs - now).coerceAtLeast(0L)
            val elapsedNow = SystemClock.elapsedRealtime()
            targetElapsedMs = elapsedNow + remaining
            sessionLoggedForCurrentRun = false
            _state.update {
                it.copy(
                    phase = snap.phase,
                    isRunning = true,
                    isPaused = false,
                    isAppLockActive = true,
                    strictness = StrictnessTier.IRONCLAD,
                    subjectId = snap.subjectId,
                    subjectName = snap.subjectName,
                    subjectColorIndex = snap.subjectColorIndex,
                    focusMinutes = snap.focusMinutes,
                    shortBreakMinutes = snap.shortBreakMinutes,
                    longBreakMinutes = snap.longBreakMinutes,
                    currentRound = snap.currentRound,
                    roundsPerCycle = snap.roundsPerCycle,
                    startEpochMs = safeStartEpoch,
                    targetEndEpochMs = snap.targetEndEpochMs,
                    remainingMs = remaining,
                    totalDurationMs = fullDurationMs.coerceAtLeast(remaining),
                    blockedAppsCount = snap.blockedPackages.size,
                    blockedAttemptsThisSession = snap.blockedAttempts,
                    lastInterceptedApp = snap.lastBlockedAppName,
                    activeSessionId = snap.sessionId,
                )
            }
            startTickLoop()
            return
        }

        // Case 3: Focus session finished while the app process was killed — NEVER lose the completed minutes!
        if (snap.phase == TimerPhase.FOCUS && snap.targetEndEpochMs > 0L) {
            sessionLoggedForCurrentRun = true
            val endEpoch = snap.targetEndEpochMs.coerceAtLeast(safeStartEpoch)
            val completedMin = snap.focusMinutes.coerceIn(1, 180)
            repository.bridge.clearLock()
            FocusTimerService.stop(context)
            scope.launch {
                repository.insertSession(
                    StudySessionEntity(
                        subjectId = snap.subjectId,
                        subjectName = snap.subjectName,
                        subjectColorIndex = snap.subjectColorIndex,
                        startEpochMs = safeStartEpoch,
                        plannedEndEpochMs = endEpoch,
                        actualEndEpochMs = endEpoch,
                        plannedMinutes = completedMin,
                        completedMinutes = completedMin,
                        strictnessName = snap.strictness.name,
                        statusName = SessionStatus.COMPLETED.name,
                        blockedAttempts = snap.blockedAttempts,
                        roundNumber = snap.currentRound,
                    )
                )
                NotificationHelper.postPhaseCompleteAlert(
                    context = context,
                    title = "Study Block Complete!",
                    message = "${completedMin}m saved to your account & today's log.",
                )
                _state.update {
                    it.copy(
                        phase = TimerPhase.IDLE,
                        isRunning = false,
                        isPaused = false,
                        isAppLockActive = false,
                        focusMinutes = completedMin,
                        totalDurationMs = completedMin * 60_000L,
                        remainingMs = completedMin * 60_000L,
                        targetEndEpochMs = 0L,
                        lastCompletedSummary = "Completed ${completedMin}m · Saved to account & today's log",
                    )
                }
            }
        } else {
            repository.bridge.clearLock()
        }
    }

    fun configurePreset(preset: PomodoroPreset) {
        if (_state.value.phase != TimerPhase.IDLE) return
        val durationMs = preset.focusMinutes * 60_000L
        _state.update {
            it.copy(
                presetName = preset.name,
                focusMinutes = preset.focusMinutes,
                shortBreakMinutes = preset.shortBreakMinutes,
                longBreakMinutes = preset.longBreakMinutes,
                roundsPerCycle = preset.roundsPerCycle,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                currentRound = 1,
            )
        }
    }

    fun configureCustomDurations(focusMin: Int, shortBreakMin: Int, longBreakMin: Int) {
        if (_state.value.phase != TimerPhase.IDLE) return
        val durationMs = focusMin.coerceIn(1, 180) * 60_000L
        _state.update {
            it.copy(
                presetName = "$focusMin/$shortBreakMin Custom",
                focusMinutes = focusMin.coerceIn(1, 180),
                shortBreakMinutes = shortBreakMin.coerceIn(1, 30),
                longBreakMinutes = longBreakMin.coerceIn(5, 60),
                totalDurationMs = durationMs,
                remainingMs = durationMs,
            )
        }
    }

    fun selectSubject(id: Long, name: String, colorIndex: Int) {
        if (_state.value.phase != TimerPhase.IDLE && _state.value.isRunning) return
        _state.update {
            it.copy(subjectId = id, subjectName = name, subjectColorIndex = colorIndex)
        }
    }

    fun selectStrictness(tier: StrictnessTier) {
        if (_state.value.phase == TimerPhase.FOCUS && _state.value.isRunning) return
        _state.update { it.copy(strictness = StrictnessTier.IRONCLAD) }
    }

    fun updateBlockedCount(count: Int) {
        _state.update { it.copy(blockedAppsCount = count) }
    }

    fun startFocusSession(
        overrideSubjectId: Long? = null,
        overrideSubjectName: String? = null,
        overrideColorIndex: Int? = null,
        overrideFocusMinutes: Int? = null,
        overrideBreakMinutes: Int? = null,
        overrideRounds: Int? = null,
        overrideStrictness: StrictnessTier? = null,
    ) {
        scope.launch {
            val current = _state.value
            val blockedPkgs = repository.getBlockedPackagesSnapshot()
            val focusMin = overrideFocusMinutes ?: current.focusMinutes
            val breakMin = overrideBreakMinutes ?: current.shortBreakMinutes
            val rounds = overrideRounds ?: current.roundsPerCycle
            val strictness = StrictnessTier.IRONCLAD
            val subjId = overrideSubjectId ?: current.subjectId
            val subjName = overrideSubjectName ?: current.subjectName
            val subjColor = overrideColorIndex ?: current.subjectColorIndex

            val durationMs = focusMin * 60_000L
            val nowEpoch = System.currentTimeMillis()
            val endEpoch = nowEpoch + durationMs
            targetElapsedMs = SystemClock.elapsedRealtime() + durationMs

            val roundNum = if (current.phase == TimerPhase.IDLE) 1 else current.currentRound

            // Pre-insert active session? We track sessionId after completion or early exit
            val nextState = current.copy(
                phase = TimerPhase.FOCUS,
                isRunning = true,
                isPaused = false,
                isAppLockActive = true,
                strictness = strictness,
                subjectId = subjId,
                subjectName = subjName,
                subjectColorIndex = subjColor,
                focusMinutes = focusMin,
                shortBreakMinutes = breakMin,
                roundsPerCycle = rounds,
                currentRound = roundNum,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                startEpochMs = nowEpoch,
                targetEndEpochMs = endEpoch,
                blockedAppsCount = blockedPkgs.size,
                blockedAttemptsThisSession = 0,
                lastInterceptedApp = "",
                statusBanner = "${blockedPkgs.size} apps locked until ${formatClock(endEpoch)}",
                lastCompletedSummary = null,
            )
            sessionLoggedForCurrentRun = false
            _state.value = nextState

            repository.bridge.saveSnapshot(
                ActiveLockSnapshot(
                    isLocked = true,
                    phase = TimerPhase.FOCUS,
                    strictness = strictness,
                    targetEndEpochMs = endEpoch,
                    targetElapsedMs = targetElapsedMs,
                    subjectName = subjName,
                    sessionId = 0L,
                    blockedPackages = blockedPkgs,
                    blockedAttempts = 0,
                    lastBlockedAppName = "",
                    startEpochMs = nowEpoch,
                    totalDurationMs = durationMs,
                    focusMinutes = focusMin,
                    shortBreakMinutes = breakMin,
                    longBreakMinutes = current.longBreakMinutes,
                    subjectId = subjId,
                    subjectColorIndex = subjColor,
                    currentRound = roundNum,
                    roundsPerCycle = rounds,
                    isPaused = false,
                    pausedRemainingMs = 0L,
                )
            )

            FocusTimerService.start(context)
            triggerHapticFeedback(short = true)
            startTickLoop()
        }
    }

    fun startBreakPhase(isLongBreak: Boolean) {
        scope.launch {
            val current = _state.value
            val settings = repository.userSettings.first()
            val breakMin = if (isLongBreak) current.longBreakMinutes else current.shortBreakMinutes
            val durationMs = breakMin * 60_000L
            val nowEpoch = System.currentTimeMillis()
            val endEpoch = nowEpoch + durationMs
            targetElapsedMs = SystemClock.elapsedRealtime() + durationMs

            val nextPhase = if (isLongBreak) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK
            val lockDuringBreak = settings.lockDuringBreaks
            val blockedPkgs = if (lockDuringBreak) repository.getBlockedPackagesSnapshot() else emptySet()

            _state.update {
                it.copy(
                    phase = nextPhase,
                    isRunning = true,
                    isPaused = false,
                    isAppLockActive = lockDuringBreak,
                    totalDurationMs = durationMs,
                    remainingMs = durationMs,
                    startEpochMs = nowEpoch,
                    targetEndEpochMs = endEpoch,
                    statusBanner = if (lockDuringBreak) {
                        "Strict break · apps stay locked"
                    } else {
                        "Break unlocked · breathe & stretch"
                    },
                )
            }

            if (lockDuringBreak) {
                repository.bridge.saveSnapshot(
                    ActiveLockSnapshot(
                        isLocked = true,
                        phase = nextPhase,
                        strictness = current.strictness,
                        targetEndEpochMs = endEpoch,
                        targetElapsedMs = targetElapsedMs,
                        subjectName = "Break",
                        sessionId = 0L,
                        blockedPackages = blockedPkgs,
                        blockedAttempts = 0,
                        lastBlockedAppName = "",
                        startEpochMs = nowEpoch,
                        totalDurationMs = durationMs,
                        focusMinutes = current.focusMinutes,
                        shortBreakMinutes = current.shortBreakMinutes,
                        longBreakMinutes = current.longBreakMinutes,
                        currentRound = current.currentRound,
                        roundsPerCycle = current.roundsPerCycle,
                        isPaused = false,
                        pausedRemainingMs = 0L,
                    )
                )
            } else {
                repository.bridge.clearLock()
            }

            FocusTimerService.start(context)
            startTickLoop()
        }
    }

    fun togglePause() {
        val current = _state.value
        if (!current.canPause) return

        if (current.isRunning) {
            pausedRemainingMs = (targetElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            tickJob?.cancel()
            _state.update {
                it.copy(
                    isRunning = false,
                    isPaused = true,
                    remainingMs = pausedRemainingMs,
                    statusBanner = "Paused (Standard mode)",
                )
            }
            val snap = repository.bridge.readSnapshot()
            if (snap.isLocked) {
                repository.bridge.saveSnapshot(
                    snap.copy(
                        isPaused = true,
                        pausedRemainingMs = pausedRemainingMs,
                        targetEndEpochMs = 0L,
                    )
                )
            }
        } else if (current.isPaused) {
            val endEpoch = System.currentTimeMillis() + pausedRemainingMs
            targetElapsedMs = SystemClock.elapsedRealtime() + pausedRemainingMs
            _state.update {
                it.copy(
                    isRunning = true,
                    isPaused = false,
                    targetEndEpochMs = endEpoch,
                    statusBanner = "Resumed · ends at ${formatClock(endEpoch)}",
                )
            }
            val snap = repository.bridge.readSnapshot()
            if (snap.isLocked) {
                repository.bridge.saveSnapshot(
                    snap.copy(
                        isPaused = false,
                        pausedRemainingMs = 0L,
                        targetEndEpochMs = endEpoch,
                        targetElapsedMs = targetElapsedMs,
                    )
                )
            }
            startTickLoop()
        }
    }

    fun skipBreak() {
        val current = _state.value
        if (current.phase != TimerPhase.SHORT_BREAK && current.phase != TimerPhase.LONG_BREAK) return
        tickJob?.cancel()
        val nextRound = if (current.phase == TimerPhase.LONG_BREAK) 1 else (current.currentRound % current.roundsPerCycle) + 1
        _state.update {
            it.copy(
                phase = TimerPhase.IDLE,
                isRunning = false,
                isPaused = false,
                isAppLockActive = false,
                currentRound = nextRound,
                totalDurationMs = it.focusMinutes * 60_000L,
                remainingMs = it.focusMinutes * 60_000L,
                targetEndEpochMs = 0L,
                statusBanner = null,
            )
        }
        repository.bridge.clearLock()
        FocusTimerService.stop(context)
    }

    fun emergencyAbortSession(useFreePass: Boolean = false) {
        scope.launch {
            val current = _state.value
            tickJob?.cancel()
            var usedFreePass = false
            var chargedRs = 0
            if (current.phase == TimerPhase.FOCUS && !sessionLoggedForCurrentRun) {
                sessionLoggedForCurrentRun = true
                val now = System.currentTimeMillis()
                val safeStart = if (current.startEpochMs > 0L) {
                    current.startEpochMs
                } else {
                    (now - (current.totalDurationMs - current.remainingMs).coerceAtLeast(0L))
                }
                val elapsedMin = ((current.totalDurationMs - current.remainingMs) / 60_000L)
                    .toInt()
                    .coerceAtLeast(0)
                val attempts = repository.bridge.readSnapshot().blockedAttempts
                repository.insertSession(
                    StudySessionEntity(
                        subjectId = current.subjectId,
                        subjectName = current.subjectName,
                        subjectColorIndex = current.subjectColorIndex,
                        startEpochMs = safeStart,
                        plannedEndEpochMs = if (current.targetEndEpochMs > safeStart) current.targetEndEpochMs else now,
                        actualEndEpochMs = now.coerceAtLeast(safeStart),
                        plannedMinutes = current.focusMinutes,
                        completedMinutes = elapsedMin,
                        strictnessName = current.strictness.name,
                        statusName = SessionStatus.BROKEN.name,
                        blockedAttempts = attempts,
                        roundNumber = current.currentRound,
                    )
                )
                if (useFreePass && repository.settings.consumeRewardPass()) {
                    usedFreePass = true
                } else {
                    chargedRs = repository.settings.addEarlyStopFine()
                }
            }
            repository.bridge.clearLock()
            com.example.service.BlockOverlayController.dismiss(context)
            FocusTimerService.stop(context)
            _state.update {
                it.copy(
                    phase = TimerPhase.IDLE,
                    isRunning = false,
                    isPaused = false,
                    isAppLockActive = false,
                    totalDurationMs = it.focusMinutes * 60_000L,
                    remainingMs = it.focusMinutes * 60_000L,
                    targetEndEpochMs = 0L,
                    statusBanner = when {
                        current.phase != TimerPhase.FOCUS -> "Session stopped"
                        usedFreePass -> "Session stopped · 1 free pass used (₹0 fine)"
                        else -> "Session stopped early · ₹$chargedRs fine added"
                    },
                    lastCompletedSummary = null,
                )
            }
        }
    }

    fun onBlockedAppIntercepted(packageName: String, displayName: String) {
        val count = repository.bridge.recordIntercept(displayName)
        _state.update {
            it.copy(
                blockedAttemptsThisSession = count,
                lastInterceptedApp = displayName,
            )
        }
        scope.launch {
            repository.recordBlockedAttempt(packageName, _state.value.activeSessionId)
        }
    }

    fun clearBanner() {
        _state.update { it.copy(statusBanner = null, lastCompletedSummary = null) }
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            var lastEmittedSec = -1L
            while (isActive) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val remaining = (targetElapsedMs - nowElapsed).coerceAtLeast(0L)
                val visibleSec = (remaining + 999L) / 1000L
                if (visibleSec != lastEmittedSec || remaining <= 0L) {
                    lastEmittedSec = visibleSec
                    _state.update { it.copy(remainingMs = remaining) }
                }
                if (remaining <= 0L) {
                    onPhaseFinished()
                    break
                }
                delay(250L)
            }
        }
    }

    private suspend fun onPhaseFinished() {
        val current = _state.value
        val settings = repository.userSettings.first()

        if (settings.soundChimeEnabled) playCompletionChime()
        if (settings.hapticEnabled) triggerHapticFeedback(short = false)

        if (current.phase == TimerPhase.FOCUS) {
            if (sessionLoggedForCurrentRun) return
            sessionLoggedForCurrentRun = true

            val now = System.currentTimeMillis()
            val completedMin = current.focusMinutes.coerceIn(1, 180)
            val safeStart = if (current.startEpochMs > 0L) {
                current.startEpochMs
            } else {
                now - completedMin * 60_000L
            }
            val safePlannedEnd = if (current.targetEndEpochMs >= safeStart) {
                current.targetEndEpochMs
            } else {
                safeStart + completedMin * 60_000L
            }
            val attempts = repository.bridge.readSnapshot().blockedAttempts
            repository.insertSession(
                StudySessionEntity(
                    subjectId = current.subjectId,
                    subjectName = current.subjectName,
                    subjectColorIndex = current.subjectColorIndex,
                    startEpochMs = safeStart,
                    plannedEndEpochMs = safePlannedEnd,
                    actualEndEpochMs = now.coerceAtLeast(safeStart),
                    plannedMinutes = completedMin,
                    completedMinutes = completedMin,
                    strictnessName = current.strictness.name,
                    statusName = SessionStatus.COMPLETED.name,
                    blockedAttempts = attempts,
                    roundNumber = current.currentRound,
                )
            )

            val isLongBreakNext = current.currentRound >= current.roundsPerCycle
            NotificationHelper.postPhaseCompleteAlert(
                context = context,
                title = "Study Block Complete!",
                message = "${completedMin}m added to your account & today's log.",
            )

            _state.update {
                it.copy(
                    lastCompletedSummary = "Completed ${completedMin}m · Saved to account & today's log",
                )
            }

            if (settings.autoStartNextPhase) {
                com.example.service.BlockOverlayController.dismiss(context)
                startBreakPhase(isLongBreak = isLongBreakNext)
            } else {
                repository.bridge.clearLock()
                com.example.service.BlockOverlayController.dismiss(context)
                FocusTimerService.stop(context)
                val nextBreakMin = if (isLongBreakNext) current.longBreakMinutes else current.shortBreakMinutes
                _state.update {
                    it.copy(
                        phase = if (isLongBreakNext) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK,
                        isRunning = false,
                        isPaused = false,
                        isAppLockActive = false,
                        totalDurationMs = nextBreakMin * 60_000L,
                        remainingMs = nextBreakMin * 60_000L,
                        targetEndEpochMs = 0L,
                        statusBanner = "Apps unlocked · tap Start Break",
                    )
                }
            }
        } else {
            // Break finished
            val nextRound = if (current.phase == TimerPhase.LONG_BREAK) 1 else (current.currentRound + 1).coerceAtMost(current.roundsPerCycle)
            NotificationHelper.postPhaseCompleteAlert(
                context = context,
                title = "Break Over — Back on the Clock",
                message = "Round $nextRound (${current.focusMinutes}m) is ready.",
            )
            repository.bridge.clearLock()
            FocusTimerService.stop(context)
            _state.update {
                it.copy(
                    phase = TimerPhase.IDLE,
                    isRunning = false,
                    isPaused = false,
                    isAppLockActive = false,
                    currentRound = nextRound,
                    totalDurationMs = it.focusMinutes * 60_000L,
                    remainingMs = it.focusMinutes * 60_000L,
                    targetEndEpochMs = 0L,
                    statusBanner = "Break complete · ready for Round $nextRound",
                )
            }
        }
    }

    private fun playCompletionChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 320)
            scope.launch(Dispatchers.Default) {
                delay(450L)
                runCatching { tg.release() }
            }
        }
    }

    private fun triggerHapticFeedback(short: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val pattern = if (short) {
                    VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                } else {
                    VibrationEffect.createWaveform(longArrayOf(0, 120, 90, 200), -1)
                }
                vibrator.vibrate(pattern)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (short) 45L else 300L)
            }
        }
    }

    private fun formatClock(epochMs: Long): String {
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMs))
    }
}
