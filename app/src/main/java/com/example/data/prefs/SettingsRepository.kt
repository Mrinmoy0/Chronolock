package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.StrictnessTier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "chronolock_settings")

data class UserSettings(
    val defaultStrictness: StrictnessTier = StrictnessTier.STRICT,
    val lockDuringBreaks: Boolean = false,
    val autoStartNextPhase: Boolean = true,
    val soundChimeEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val dailyGoalMinutes: Int = 180,
    val darkTheme: Boolean = true,
    val designTemplateId: String = "studio",
    val selectedPresetId: String = "classic",
    val customFocusMinutes: Int = 25,
    val customShortBreakMinutes: Int = 5,
    val customLongBreakMinutes: Int = 15,
    val totalFineRs: Int = 0,
    val earlyStopFineRs: Int = 0,
    val appPassFineRs: Int = 0,
    val profileDisplayName: String = "",
    val blockYouTubeShorts: Boolean = true,
    val lastFineResetMonthKey: String = "",
    val rewardPassesAvailable: Int = 0,
    val lastRewardedStreakMilestone: Int = 0,
    val examTitle: String = "",
    val examDateEpochMs: Long = 0L,
    val examTotalTargetHours: Int = 100,
    val appDailyLimits: Map<String, Int> = emptyMap(),
)

class SettingsRepository(private val context: Context) {
    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val strictness = runCatching {
            StrictnessTier.valueOf(
                prefs[KEY_STRICTNESS] ?: StrictnessTier.STRICT.name
            )
        }.getOrDefault(StrictnessTier.STRICT)
        UserSettings(
            defaultStrictness = strictness,
            lockDuringBreaks = prefs[KEY_LOCK_BREAKS] ?: false,
            autoStartNextPhase = prefs[KEY_AUTO_START] ?: true,
            soundChimeEnabled = prefs[KEY_SOUND_CHIME] ?: true,
            hapticEnabled = prefs[KEY_HAPTIC] ?: true,
            dailyGoalMinutes = prefs[KEY_DAILY_GOAL] ?: 180,
            darkTheme = prefs[KEY_DARK_THEME] ?: true,
            designTemplateId = prefs[KEY_DESIGN_TEMPLATE] ?: "studio",
            selectedPresetId = prefs[KEY_PRESET_ID] ?: "classic",
            customFocusMinutes = prefs[KEY_CUSTOM_FOCUS] ?: 25,
            customShortBreakMinutes = prefs[KEY_CUSTOM_SHORT_BREAK] ?: 5,
            customLongBreakMinutes = prefs[KEY_CUSTOM_LONG_BREAK] ?: 15,
            totalFineRs = prefs[KEY_TOTAL_FINE_RS] ?: 0,
            earlyStopFineRs = prefs[KEY_EARLY_STOP_FINE_RS] ?: 0,
            appPassFineRs = prefs[KEY_APP_PASS_FINE_RS] ?: 0,
            profileDisplayName = prefs[KEY_PROFILE_DISPLAY_NAME] ?: "",
            blockYouTubeShorts = prefs[KEY_BLOCK_YOUTUBE_SHORTS] ?: true,
            lastFineResetMonthKey = prefs[KEY_LAST_FINE_RESET_MONTH] ?: "",
            rewardPassesAvailable = (prefs[KEY_REWARD_PASSES_AVAILABLE] ?: 0).coerceAtLeast(0),
            lastRewardedStreakMilestone = (prefs[KEY_LAST_REWARDED_STREAK] ?: 0).coerceAtLeast(0),
            examTitle = prefs[KEY_EXAM_TITLE] ?: "",
            examDateEpochMs = prefs[KEY_EXAM_DATE_MS] ?: 0L,
            examTotalTargetHours = (prefs[KEY_EXAM_TOTAL_HOURS] ?: 100).coerceIn(10, 500),
            appDailyLimits = parseLimitsJson(prefs[KEY_APP_DAILY_LIMITS_JSON]),
        )
    }

    suspend fun setExamPlan(title: String, dateEpochMs: Long, totalTargetHours: Int) {
        context.settingsDataStore.edit {
            it[KEY_EXAM_TITLE] = title.trim().take(36)
            it[KEY_EXAM_DATE_MS] = dateEpochMs.coerceAtLeast(0L)
            it[KEY_EXAM_TOTAL_HOURS] = totalTargetHours.coerceIn(10, 500)
        }
    }

    suspend fun clearExamPlan() {
        context.settingsDataStore.edit {
            it[KEY_EXAM_TITLE] = ""
            it[KEY_EXAM_DATE_MS] = 0L
        }
    }

    suspend fun setAppDailyLimit(packageName: String, limitMinutes: Int) {
        if (packageName.isBlank()) return
        context.settingsDataStore.edit { prefs ->
            val map = parseLimitsJson(prefs[KEY_APP_DAILY_LIMITS_JSON]).toMutableMap()
            if (limitMinutes <= 0) {
                map.remove(packageName)
            } else {
                map[packageName] = limitMinutes.coerceIn(5, 240)
            }
            prefs[KEY_APP_DAILY_LIMITS_JSON] = serializeLimitsJson(map)
        }
    }

    suspend fun removeAppDailyLimit(packageName: String) {
        setAppDailyLimit(packageName, 0)
    }

    suspend fun setDefaultStrictness(tier: StrictnessTier) {
        context.settingsDataStore.edit { it[KEY_STRICTNESS] = tier.name }
    }

    suspend fun setLockDuringBreaks(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LOCK_BREAKS] = enabled }
    }

    suspend fun setAutoStartNextPhase(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_AUTO_START] = enabled }
    }

    suspend fun setSoundChimeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_SOUND_CHIME] = enabled }
    }

    suspend fun setHapticEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_HAPTIC] = enabled }
    }

    suspend fun setBlockYouTubeShorts(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_BLOCK_YOUTUBE_SHORTS] = enabled }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[KEY_DAILY_GOAL] = minutes.coerceIn(30, 600) }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[KEY_DARK_THEME] = enabled
        }
    }

    suspend fun setDesignTemplate(templateId: String, isDark: Boolean) {
        context.settingsDataStore.edit {
            it[KEY_DESIGN_TEMPLATE] = templateId
            it[KEY_DARK_THEME] = isDark
        }
    }

    suspend fun setSelectedPreset(presetId: String) {
        context.settingsDataStore.edit { it[KEY_PRESET_ID] = presetId }
    }

    suspend fun setCustomDurations(focus: Int, shortBreak: Int, longBreak: Int) {
        context.settingsDataStore.edit {
            it[KEY_PRESET_ID] = "custom"
            it[KEY_CUSTOM_FOCUS] = focus.coerceIn(5, 180)
            it[KEY_CUSTOM_SHORT_BREAK] = shortBreak.coerceIn(1, 30)
            it[KEY_CUSTOM_LONG_BREAK] = longBreak.coerceIn(5, 60)
        }
    }

    suspend fun checkAndApplyMonthlyFineReset(monthKey: String = currentMonthKey()): Boolean {
        var didReset = false
        context.settingsDataStore.edit {
            val lastKey = it[KEY_LAST_FINE_RESET_MONTH].orEmpty()
            if (lastKey.isBlank()) {
                it[KEY_LAST_FINE_RESET_MONTH] = monthKey
            } else if (lastKey != monthKey) {
                it[KEY_TOTAL_FINE_RS] = 0
                it[KEY_EARLY_STOP_FINE_RS] = 0
                it[KEY_APP_PASS_FINE_RS] = 0
                it[KEY_LAST_FINE_RESET_MONTH] = monthKey
                didReset = true
            }
        }
        return didReset
    }

    suspend fun checkAndGrantStreakReward(currentStreakDays: Int): Int {
        var granted = 0
        val milestone = (currentStreakDays / STREAK_REWARD_INTERVAL_DAYS) * STREAK_REWARD_INTERVAL_DAYS
        if (milestone < STREAK_REWARD_INTERVAL_DAYS) return 0
        context.settingsDataStore.edit {
            val lastMilestone = (it[KEY_LAST_REWARDED_STREAK] ?: 0).coerceAtLeast(0)
            if (milestone > lastMilestone) {
                val newlyEarned = (milestone - lastMilestone) / STREAK_REWARD_INTERVAL_DAYS
                it[KEY_REWARD_PASSES_AVAILABLE] = (it[KEY_REWARD_PASSES_AVAILABLE] ?: 0) + newlyEarned
                it[KEY_LAST_REWARDED_STREAK] = milestone
                granted = newlyEarned
            }
        }
        return granted
    }

    suspend fun consumeRewardPass(): Boolean {
        var consumed = false
        context.settingsDataStore.edit {
            val current = (it[KEY_REWARD_PASSES_AVAILABLE] ?: 0).coerceAtLeast(0)
            if (current > 0) {
                it[KEY_REWARD_PASSES_AVAILABLE] = current - 1
                consumed = true
            }
        }
        return consumed
    }

    suspend fun addEarlyStopFine(amountRs: Int? = null): Int {
        var added = 0
        context.settingsDataStore.edit {
            added = (amountRs ?: FINE_EARLY_STOP_RS).coerceAtLeast(0)
            it[KEY_TOTAL_FINE_RS] = (it[KEY_TOTAL_FINE_RS] ?: 0) + added
            it[KEY_EARLY_STOP_FINE_RS] = (it[KEY_EARLY_STOP_FINE_RS] ?: 0) + added
        }
        return added
    }

    suspend fun addAppPassFine(amountRs: Int? = null): Int {
        var added = 0
        context.settingsDataStore.edit {
            added = (amountRs ?: FINE_APP_PASS_RS).coerceAtLeast(0)
            it[KEY_TOTAL_FINE_RS] = (it[KEY_TOTAL_FINE_RS] ?: 0) + added
            it[KEY_APP_PASS_FINE_RS] = (it[KEY_APP_PASS_FINE_RS] ?: 0) + added
        }
        return added
    }

    suspend fun restoreProgressIfHigher(
        cloudTotalFineRs: Int,
        cloudEarlyStopFineRs: Int,
        cloudAppPassFineRs: Int,
        cloudDailyGoalMinutes: Int,
    ) {
        context.settingsDataStore.edit {
            val currentTotal = it[KEY_TOTAL_FINE_RS] ?: 0
            val currentEarly = it[KEY_EARLY_STOP_FINE_RS] ?: 0
            val currentAppPass = it[KEY_APP_PASS_FINE_RS] ?: 0
            if (cloudTotalFineRs > currentTotal) it[KEY_TOTAL_FINE_RS] = cloudTotalFineRs
            if (cloudEarlyStopFineRs > currentEarly) it[KEY_EARLY_STOP_FINE_RS] = cloudEarlyStopFineRs
            if (cloudAppPassFineRs > currentAppPass) it[KEY_APP_PASS_FINE_RS] = cloudAppPassFineRs
            if ((it[KEY_DAILY_GOAL] ?: 0) == 0 && cloudDailyGoalMinutes in 30..600) {
                it[KEY_DAILY_GOAL] = cloudDailyGoalMinutes
            }
        }
    }

    suspend fun setProfileDisplayName(name: String) {
        val safe = name.trim().replace(Regex("\\s+"), " ").take(40)
        context.settingsDataStore.edit {
            it[KEY_PROFILE_DISPLAY_NAME] = safe
        }
    }

    companion object {
        const val DEFAULT_FINE_EARLY_STOP_RS = 20
        const val DEFAULT_FINE_APP_PASS_RS = 5
        const val FINE_EARLY_STOP_RS = DEFAULT_FINE_EARLY_STOP_RS
        const val FINE_APP_PASS_RS = DEFAULT_FINE_APP_PASS_RS
        const val STREAK_REWARD_INTERVAL_DAYS = 7
        const val TEMP_UNLOCK_DURATION_MS = 5L * 60_000L

        fun currentMonthKey(): String {
            val cal = java.util.Calendar.getInstance()
            return "%04d-%02d".format(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1)
        }

        fun parseLimitsJson(raw: String?): Map<String, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = org.json.JSONObject(raw)
                val out = mutableMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = obj.optInt(key, 0)
                    if (v in 5..240) out[key] = v
                }
                out
            }.getOrDefault(emptyMap())
        }

        fun serializeLimitsJson(map: Map<String, Int>): String {
            val obj = org.json.JSONObject()
            map.forEach { (k, v) -> if (v in 5..240) obj.put(k, v) }
            return obj.toString()
        }

        private val KEY_STRICTNESS = stringPreferencesKey("default_strictness")
        private val KEY_LOCK_BREAKS = booleanPreferencesKey("lock_during_breaks")
        private val KEY_AUTO_START = booleanPreferencesKey("auto_start_next")
        private val KEY_SOUND_CHIME = booleanPreferencesKey("sound_chime")
        private val KEY_HAPTIC = booleanPreferencesKey("haptic_enabled")
        private val KEY_DAILY_GOAL = intPreferencesKey("daily_goal_minutes")
        private val KEY_DARK_THEME = booleanPreferencesKey("theme_mode_v2_dark")
        private val KEY_DESIGN_TEMPLATE = stringPreferencesKey("design_template_id")
        private val KEY_PRESET_ID = stringPreferencesKey("selected_preset_id")
        private val KEY_CUSTOM_FOCUS = intPreferencesKey("custom_focus_minutes")
        private val KEY_CUSTOM_SHORT_BREAK = intPreferencesKey("custom_short_break_minutes")
        private val KEY_CUSTOM_LONG_BREAK = intPreferencesKey("custom_long_break_minutes")
        private val KEY_TOTAL_FINE_RS = intPreferencesKey("total_fine_rs")
        private val KEY_EARLY_STOP_FINE_RS = intPreferencesKey("early_stop_fine_rs")
        private val KEY_APP_PASS_FINE_RS = intPreferencesKey("app_pass_fine_rs")
        private val KEY_PROFILE_DISPLAY_NAME = stringPreferencesKey("profile_display_name")
        private val KEY_BLOCK_YOUTUBE_SHORTS = booleanPreferencesKey("block_youtube_shorts")
        private val KEY_LAST_FINE_RESET_MONTH = stringPreferencesKey("last_fine_reset_month_key")
        private val KEY_REWARD_PASSES_AVAILABLE = intPreferencesKey("reward_passes_available")
        private val KEY_LAST_REWARDED_STREAK = intPreferencesKey("last_rewarded_streak_milestone")
        private val KEY_EXAM_TITLE = stringPreferencesKey("exam_title")
        private val KEY_EXAM_DATE_MS = androidx.datastore.preferences.core.longPreferencesKey("exam_date_epoch_ms")
        private val KEY_EXAM_TOTAL_HOURS = intPreferencesKey("exam_total_target_hours")
        private val KEY_APP_DAILY_LIMITS_JSON = stringPreferencesKey("app_daily_limits_json")
    }
}
