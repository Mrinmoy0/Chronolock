package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AppCategory
import com.example.data.model.SessionStatus
import com.example.data.model.StrictnessTier

@Entity(tableName = "subjects")
data class StudySubject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorIndex: Int,
    val targetWeeklyMinutes: Int = 300,
    val isArchived: Boolean = false,
)

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val categoryName: String = AppCategory.SOCIAL.name,
    val isBlocked: Boolean = true,
    val isInstalled: Boolean = false,
    val blockedCountTotal: Int = 0,
) {
    val category: AppCategory
        get() = runCatching { AppCategory.valueOf(categoryName) }.getOrDefault(AppCategory.OTHER)
}

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subjectId: Long,
    val subjectName: String,
    val subjectColorIndex: Int,
    val startEpochMs: Long,
    val plannedEndEpochMs: Long,
    val actualEndEpochMs: Long,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val strictnessName: String = StrictnessTier.STRICT.name,
    val statusName: String = SessionStatus.COMPLETED.name,
    val blockedAttempts: Int = 0,
    val roundNumber: Int = 1,
) {
    val strictness: StrictnessTier
        get() = runCatching { StrictnessTier.valueOf(strictnessName) }.getOrDefault(StrictnessTier.STRICT)

    val status: SessionStatus
        get() = runCatching { SessionStatus.valueOf(statusName) }.getOrDefault(SessionStatus.COMPLETED)
}

@Entity(tableName = "study_schedules")
data class StudyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subjectId: Long,
    val subjectName: String,
    val subjectColorIndex: Int,
    val startHour: Int,
    val startMinute: Int,
    val focusMinutes: Int,
    val breakMinutes: Int,
    val rounds: Int,
    /** Bitmask for days of week: bit 0 = Mon ... bit 6 = Sun */
    val daysMask: Int,
    val strictnessName: String = StrictnessTier.IRONCLAD.name,
    val isEnabled: Boolean = true,
) {
    val strictness: StrictnessTier
        get() = runCatching { StrictnessTier.valueOf(strictnessName) }.getOrDefault(StrictnessTier.IRONCLAD)

    fun isActiveOnDayIndex(mondayZeroIndex: Int): Boolean {
        return (daysMask and (1 shl mondayZeroIndex)) != 0
    }
}
