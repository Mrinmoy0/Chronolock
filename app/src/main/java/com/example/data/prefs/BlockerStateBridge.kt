package com.example.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.model.StrictnessTier
import com.example.data.model.TimerPhase

data class ActiveLockSnapshot(
    val isLocked: Boolean,
    val phase: TimerPhase,
    val strictness: StrictnessTier,
    val targetEndEpochMs: Long,
    val targetElapsedMs: Long,
    val subjectName: String,
    val sessionId: Long,
    val blockedPackages: Set<String>,
    val blockedAttempts: Int,
    val lastBlockedAppName: String,
    val startEpochMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val subjectId: Long = 1L,
    val subjectColorIndex: Int = 0,
    val currentRound: Int = 1,
    val roundsPerCycle: Int = 4,
    val isPaused: Boolean = false,
    val pausedRemainingMs: Long = 0L,
)

/**
 * Synchronous, low-latency bridge shared between FocusAccessibilityService,
 * FocusTimerService, LockShieldActivity, and TimerEngine.
 */
class BlockerStateBridge(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSnapshot(snapshot: ActiveLockSnapshot) {
        prefs.edit {
            putBoolean(KEY_IS_LOCKED, snapshot.isLocked)
            putString(KEY_PHASE, snapshot.phase.name)
            putString(KEY_STRICTNESS, snapshot.strictness.name)
            putLong(KEY_TARGET_EPOCH, snapshot.targetEndEpochMs)
            putLong(KEY_TARGET_ELAPSED, snapshot.targetElapsedMs)
            putString(KEY_SUBJECT_NAME, snapshot.subjectName)
            putLong(KEY_SESSION_ID, snapshot.sessionId)
            putStringSet(KEY_BLOCKED_PACKAGES, snapshot.blockedPackages)
            putInt(KEY_BLOCKED_ATTEMPTS, snapshot.blockedAttempts)
            putString(KEY_LAST_BLOCKED_NAME, snapshot.lastBlockedAppName)
            putLong(KEY_START_EPOCH, snapshot.startEpochMs)
            putLong(KEY_TOTAL_DURATION_MS, snapshot.totalDurationMs)
            putInt(KEY_FOCUS_MINUTES, snapshot.focusMinutes)
            putInt(KEY_SHORT_BREAK_MINUTES, snapshot.shortBreakMinutes)
            putInt(KEY_LONG_BREAK_MINUTES, snapshot.longBreakMinutes)
            putLong(KEY_SUBJECT_ID, snapshot.subjectId)
            putInt(KEY_SUBJECT_COLOR_INDEX, snapshot.subjectColorIndex)
            putInt(KEY_CURRENT_ROUND, snapshot.currentRound)
            putInt(KEY_ROUNDS_PER_CYCLE, snapshot.roundsPerCycle)
            putBoolean(KEY_IS_PAUSED, snapshot.isPaused)
            putLong(KEY_PAUSED_REMAINING_MS, snapshot.pausedRemainingMs)
        }
    }

    fun readSnapshot(): ActiveLockSnapshot {
        val phase = runCatching {
            TimerPhase.valueOf(prefs.getString(KEY_PHASE, TimerPhase.IDLE.name) ?: TimerPhase.IDLE.name)
        }.getOrDefault(TimerPhase.IDLE)
        val strictness = runCatching {
            StrictnessTier.valueOf(
                prefs.getString(KEY_STRICTNESS, StrictnessTier.STRICT.name) ?: StrictnessTier.STRICT.name
            )
        }.getOrDefault(StrictnessTier.STRICT)
        return ActiveLockSnapshot(
            isLocked = prefs.getBoolean(KEY_IS_LOCKED, false),
            phase = phase,
            strictness = strictness,
            targetEndEpochMs = prefs.getLong(KEY_TARGET_EPOCH, 0L),
            targetElapsedMs = prefs.getLong(KEY_TARGET_ELAPSED, 0L),
            subjectName = prefs.getString(KEY_SUBJECT_NAME, "Focus Session") ?: "Focus Session",
            sessionId = prefs.getLong(KEY_SESSION_ID, 0L),
            blockedPackages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet(),
            blockedAttempts = prefs.getInt(KEY_BLOCKED_ATTEMPTS, 0),
            lastBlockedAppName = prefs.getString(KEY_LAST_BLOCKED_NAME, "") ?: "",
            startEpochMs = prefs.getLong(KEY_START_EPOCH, 0L),
            totalDurationMs = prefs.getLong(KEY_TOTAL_DURATION_MS, 0L),
            focusMinutes = prefs.getInt(KEY_FOCUS_MINUTES, 25).coerceIn(1, 180),
            shortBreakMinutes = prefs.getInt(KEY_SHORT_BREAK_MINUTES, 5).coerceIn(1, 30),
            longBreakMinutes = prefs.getInt(KEY_LONG_BREAK_MINUTES, 15).coerceIn(5, 60),
            subjectId = prefs.getLong(KEY_SUBJECT_ID, 1L),
            subjectColorIndex = prefs.getInt(KEY_SUBJECT_COLOR_INDEX, 0),
            currentRound = prefs.getInt(KEY_CURRENT_ROUND, 1).coerceAtLeast(1),
            roundsPerCycle = prefs.getInt(KEY_ROUNDS_PER_CYCLE, 4).coerceAtLeast(1),
            isPaused = prefs.getBoolean(KEY_IS_PAUSED, false),
            pausedRemainingMs = prefs.getLong(KEY_PAUSED_REMAINING_MS, 0L).coerceAtLeast(0L),
        )
    }

    fun updateBlockedPackages(packages: Set<String>) {
        prefs.edit { putStringSet(KEY_BLOCKED_PACKAGES, packages) }
    }

    fun setBlockYouTubeShorts(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BLOCK_YOUTUBE_SHORTS, enabled) }
    }

    fun isBlockYouTubeShortsEnabled(): Boolean {
        return prefs.getBoolean(KEY_BLOCK_YOUTUBE_SHORTS, true)
    }

    fun setDailyAppLimits(limits: Map<String, Int>) {
        prefs.edit { putString(KEY_DAILY_APP_LIMITS, SettingsRepository.serializeLimitsJson(limits)) }
    }

    fun getDailyAppLimits(): Map<String, Int> {
        return SettingsRepository.parseLimitsJson(prefs.getString(KEY_DAILY_APP_LIMITS, null))
    }

    fun hasShownDailyLimitWarning(packageName: String, dayKey: String): Boolean {
        return prefs.getString(KEY_LIMIT_WARN_PREFIX + packageName, "") == dayKey
    }

    fun markDailyLimitWarningShown(packageName: String, dayKey: String) {
        prefs.edit { putString(KEY_LIMIT_WARN_PREFIX + packageName, dayKey) }
    }

    fun tryClaimIntercept(packageName: String, cooldownMs: Long = 1200L): Boolean {
        if (packageName.isBlank()) return false
        val now = System.currentTimeMillis()
        val lastPkg = prefs.getString(KEY_LAST_INTERCEPT_PKG, "").orEmpty()
        val lastMs = prefs.getLong(KEY_LAST_INTERCEPT_MS, 0L)
        if (lastPkg == packageName && (now - lastMs) < cooldownMs) {
            return false
        }
        prefs.edit {
            putString(KEY_LAST_INTERCEPT_PKG, packageName)
            putLong(KEY_LAST_INTERCEPT_MS, now)
        }
        return true
    }

    fun recordIntercept(appName: String): Int {
        val next = prefs.getInt(KEY_BLOCKED_ATTEMPTS, 0) + 1
        prefs.edit {
            putInt(KEY_BLOCKED_ATTEMPTS, next)
            putString(KEY_LAST_BLOCKED_NAME, appName)
        }
        return next
    }

    fun grantTemporaryUnlock(packageName: String, durationMs: Long) {
        if (packageName.isBlank()) return
        val expiresAt = System.currentTimeMillis() + durationMs.coerceAtLeast(0L)
        prefs.edit { putLong(KEY_TEMP_UNLOCK_PREFIX + packageName, expiresAt) }
    }

    fun isTemporarilyUnlocked(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val key = KEY_TEMP_UNLOCK_PREFIX + packageName
        val expiresAt = prefs.getLong(key, 0L)
        if (expiresAt <= 0L) return false
        if (System.currentTimeMillis() < expiresAt) return true
        prefs.edit { remove(key) }
        return false
    }

    fun clearAllTemporaryUnlocks() {
        val tempKeys = prefs.all.keys.filter { it.startsWith(KEY_TEMP_UNLOCK_PREFIX) }
        prefs.edit { tempKeys.forEach { remove(it) } }
    }

    fun clearLock() {
        val tempKeys = prefs.all.keys.filter { it.startsWith(KEY_TEMP_UNLOCK_PREFIX) }
        prefs.edit {
            putBoolean(KEY_IS_LOCKED, false)
            putString(KEY_PHASE, TimerPhase.IDLE.name)
            putLong(KEY_TARGET_EPOCH, 0L)
            putLong(KEY_TARGET_ELAPSED, 0L)
            putLong(KEY_SESSION_ID, 0L)
            putLong(KEY_START_EPOCH, 0L)
            putLong(KEY_TOTAL_DURATION_MS, 0L)
            putBoolean(KEY_IS_PAUSED, false)
            putLong(KEY_PAUSED_REMAINING_MS, 0L)
            putInt(KEY_BLOCKED_ATTEMPTS, 0)
            putString(KEY_LAST_BLOCKED_NAME, "")
            tempKeys.forEach { remove(it) }
        }
    }

    companion object {
        private const val PREFS_NAME = "chronolock_active_state"
        private const val KEY_IS_LOCKED = "is_locked"
        private const val KEY_PHASE = "phase"
        private const val KEY_STRICTNESS = "strictness"
        private const val KEY_TARGET_EPOCH = "target_epoch"
        private const val KEY_TARGET_ELAPSED = "target_elapsed"
        private const val KEY_SUBJECT_NAME = "subject_name"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_BLOCKED_ATTEMPTS = "blocked_attempts"
        private const val KEY_LAST_BLOCKED_NAME = "last_blocked_name"
        private const val KEY_START_EPOCH = "start_epoch"
        private const val KEY_TOTAL_DURATION_MS = "total_duration_ms"
        private const val KEY_FOCUS_MINUTES = "focus_minutes"
        private const val KEY_SHORT_BREAK_MINUTES = "short_break_minutes"
        private const val KEY_LONG_BREAK_MINUTES = "long_break_minutes"
        private const val KEY_SUBJECT_ID = "subject_id"
        private const val KEY_SUBJECT_COLOR_INDEX = "subject_color_index"
        private const val KEY_CURRENT_ROUND = "current_round"
        private const val KEY_ROUNDS_PER_CYCLE = "rounds_per_cycle"
        private const val KEY_IS_PAUSED = "is_paused"
        private const val KEY_PAUSED_REMAINING_MS = "paused_remaining_ms"
        private const val KEY_BLOCK_YOUTUBE_SHORTS = "block_youtube_shorts"
        private const val KEY_DAILY_APP_LIMITS = "daily_app_limits_json"
        private const val KEY_LIMIT_WARN_PREFIX = "limit_warn_day_"
        private const val KEY_TEMP_UNLOCK_PREFIX = "temp_unlock_"
        private const val KEY_LAST_INTERCEPT_PKG = "last_intercept_pkg"
        private const val KEY_LAST_INTERCEPT_MS = "last_intercept_ms"
    }
}

