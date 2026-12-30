package com.example.data.model

enum class TimerPhase(val label: String, val shortLabel: String) {
    IDLE("Ready to Focus", "Ready"),
    FOCUS("Focus Time", "Focus"),
    SHORT_BREAK("Short Break", "Break"),
    LONG_BREAK("Long Break", "Rest"),
}

enum class StrictnessTier(
    val label: String,
    val badge: String,
    val description: String,
    val allowPause: Boolean,
    val cooldownSeconds: Int,
    val requireTypedPledge: Boolean,
    val requireCode: Boolean,
) {
    STANDARD(
        label = "Gentle",
        badge = "Gentle",
        description = "Blocks distracting apps while studying. Pause anytime; ending early requires captcha & ₹20 fine.",
        allowPause = true,
        cooldownSeconds = 0,
        requireTypedPledge = false,
        requireCode = false,
    ),
    STRICT(
        label = "Focused",
        badge = "Focused",
        description = "No pause button. Ending early requires captcha & ₹20 fine.",
        allowPause = false,
        cooldownSeconds = 10,
        requireTypedPledge = true,
        requireCode = false,
    ),
    IRONCLAD(
        label = "Locked",
        badge = "Locked",
        description = "Strongest focus mode. No pause button; ending early requires captcha & ₹20 fine.",
        allowPause = false,
        cooldownSeconds = 20,
        requireTypedPledge = true,
        requireCode = true,
    ),
}

enum class SessionStatus(val label: String) {
    COMPLETED("Done"),
    BROKEN("Ended early"),
    IN_PROGRESS("Active"),
}

enum class AppCategory(val label: String) {
    SOCIAL("Social"),
    VIDEO("Video"),
    GAMES("Games"),
    OTHER("Other"),
}

data class PomodoroPreset(
    val id: String,
    val name: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val roundsPerCycle: Int = 4,
)

val DEFAULT_PRESETS = listOf(
    PomodoroPreset("sprint", "Quick", 15, 3, 10, 4),
    PomodoroPreset("classic", "Classic", 25, 5, 15, 4),
    PomodoroPreset("deep", "Deep", 50, 10, 20, 3),
    PomodoroPreset("exam", "Exam", 90, 20, 30, 2),
)

data class KnownDistractionApp(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val defaultBlocked: Boolean = true,
)

const val YOUTUBE_PACKAGE = "com.google.android.youtube"
const val YOUTUBE_SHORTS_UNLOCK_KEY = "com.google.android.youtube#shorts"

val KNOWN_SOCIAL_CATALOG = listOf(
    KnownDistractionApp("com.instagram.android", "Instagram", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.zhiliaoapp.musically", "TikTok", AppCategory.SOCIAL, true),
    KnownDistractionApp(YOUTUBE_PACKAGE, "YouTube", AppCategory.VIDEO, false),
    KnownDistractionApp("com.twitter.android", "X (Twitter)", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.reddit.frontpage", "Reddit", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.facebook.katana", "Facebook", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.snapchat.android", "Snapchat", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.instagram.barcelona", "Threads", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.discord", "Discord", AppCategory.SOCIAL, true),
    KnownDistractionApp("com.pinterest", "Pinterest", AppCategory.SOCIAL, false),
    KnownDistractionApp("tv.twitch.android.app", "Twitch", AppCategory.VIDEO, true),
    KnownDistractionApp("com.netflix.mediaclient", "Netflix", AppCategory.VIDEO, true),
)
