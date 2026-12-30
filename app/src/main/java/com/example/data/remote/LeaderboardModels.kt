package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class LeaderboardMetric(val label: String, val unit: String) {
    ALL_TIME("All-Time", "min"),
    THIS_WEEK("This Week", "min"),
    STREAK("Streak", "days"),
    FINE("Fine", "₹"),
}

/**
 * Public non-PII leaderboard document stored at /leaderboard_entries/{userId}.
 * Avoids `is`-prefixed Boolean properties and never writes the `@DocumentId` field.
 */
@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarInitials: String = "S",
    val avatarColorIndex: Long = 0L,
    val totalFocusMinutes: Long = 0L,
    val weekFocusMinutes: Long = 0L,
    val todayFocusMinutes: Long = 0L,
    val completedSessions: Long = 0L,
    val currentStreakDays: Long = 0L,
    val punctualityScore: Long = 100L,
    val distractionsBlocked: Long = 0L,
    val totalFineRs: Long = 0L,
    val listed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun metricValue(metric: LeaderboardMetric): Long = when (metric) {
        LeaderboardMetric.ALL_TIME -> totalFocusMinutes
        LeaderboardMetric.THIS_WEEK -> weekFocusMinutes
        LeaderboardMetric.STREAK -> currentStreakDays
        LeaderboardMetric.FINE -> totalFineRs
    }
}

data class LocalLeaderboardStats(
    val totalFocusMinutes: Int,
    val weekFocusMinutes: Int,
    val todayFocusMinutes: Int,
    val completedSessions: Int,
    val currentStreakDays: Int,
    val punctualityScore: Int,
    val distractionsBlocked: Int,
    val totalFineRs: Int,
)

object LeaderboardFormatters {
    const val MAX_DISPLAY_NAME_LENGTH = 40

    fun sanitizeDisplayName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Focused Learner" }.take(MAX_DISPLAY_NAME_LENGTH)
    }

    fun computeInitials(displayName: String): String {
        val parts = sanitizeDisplayName(displayName)
            .split(" ")
            .filter { it.isNotBlank() }
        val raw = when {
            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}"
            parts.isNotEmpty() -> parts.first().take(2)
            else -> "FL"
        }
        return raw.uppercase(Locale.getDefault()).take(2).ifBlank { "FL" }
    }

    fun colorIndexForUid(uid: String): Int {
        if (uid.isBlank()) return 0
        val hash = uid.hashCode()
        return (hash and Int.MAX_VALUE) % 8
    }

    fun sortEntries(
        entries: List<LeaderboardEntry>,
        metric: LeaderboardMetric,
    ): List<LeaderboardEntry> = when (metric) {
        LeaderboardMetric.FINE -> entries.sortedWith(
            compareBy<LeaderboardEntry> { it.totalFineRs }
                .thenByDescending { it.totalFocusMinutes }
                .thenByDescending { it.completedSessions }
                .thenBy { it.displayName.lowercase(Locale.getDefault()) }
        )
        else -> entries.sortedWith(
            compareByDescending<LeaderboardEntry> { it.metricValue(metric) }
                .thenByDescending { it.totalFocusMinutes }
                .thenByDescending { it.completedSessions }
                .thenBy { it.displayName.lowercase(Locale.getDefault()) }
        )
    }

    fun formatDuration(minutes: Long): String {
        return if (minutes >= 60L) {
            val h = minutes / 60L
            val m = minutes % 60L
            if (m == 0L) "${h}h" else "${h}h ${m}m"
        } else {
            "${minutes}m"
        }
    }

    fun formatMetricValue(entry: LeaderboardEntry, metric: LeaderboardMetric): String = when (metric) {
        LeaderboardMetric.ALL_TIME -> formatDuration(entry.totalFocusMinutes)
        LeaderboardMetric.THIS_WEEK -> formatDuration(entry.weekFocusMinutes)
        LeaderboardMetric.STREAK -> "${entry.currentStreakDays}d"
        LeaderboardMetric.FINE -> "₹${entry.totalFineRs}"
    }
}
