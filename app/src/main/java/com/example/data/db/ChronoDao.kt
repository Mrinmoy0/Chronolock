package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChronoDao {

    // Subjects
    @Query("SELECT * FROM subjects WHERE isArchived = 0 ORDER BY id ASC")
    fun observeSubjects(): Flow<List<StudySubject>>

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun countSubjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: StudySubject): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<StudySubject>)

    @Update
    suspend fun updateSubject(subject: StudySubject)

    @Delete
    suspend fun deleteSubject(subject: StudySubject)

    // Blocked Apps
    @Query("SELECT * FROM blocked_apps ORDER BY isBlocked DESC, displayName ASC")
    fun observeBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT packageName FROM blocked_apps WHERE isBlocked = 1")
    suspend fun getBlockedPackageNames(): List<String>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun getBlockedApp(pkg: String): BlockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAppsIgnore(apps: List<BlockedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedApp(app: BlockedAppEntity)

    @Query("UPDATE blocked_apps SET isBlocked = :blocked WHERE packageName = :pkg")
    suspend fun setAppBlocked(pkg: String, blocked: Boolean)

    @Query("UPDATE blocked_apps SET isInstalled = :installed WHERE packageName = :pkg")
    suspend fun setAppInstalled(pkg: String, installed: Boolean)

    @Query("UPDATE blocked_apps SET blockedCountTotal = blockedCountTotal + 1 WHERE packageName = :pkg")
    suspend fun incrementAppBlockedCount(pkg: String)

    @Query("SELECT COUNT(*) FROM blocked_apps WHERE isBlocked = 1")
    fun observeBlockedAppCount(): Flow<Int>

    // Study Sessions
    @Query("SELECT * FROM study_sessions ORDER BY startEpochMs DESC")
    fun observeSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY actualEndEpochMs DESC")
    suspend fun getAllSessionsOnce(): List<StudySessionEntity>

    @Query("SELECT COUNT(*) FROM study_sessions")
    suspend fun countSessions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<StudySessionEntity>)

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("UPDATE study_sessions SET blockedAttempts = blockedAttempts + 1 WHERE id = :id")
    suspend fun incrementSessionBlockedAttempts(id: Long)

    // Study Schedules
    @Query("SELECT * FROM study_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeSchedules(): Flow<List<StudyScheduleEntity>>

    @Query("SELECT COUNT(*) FROM study_schedules")
    suspend fun countSchedules(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: StudyScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<StudyScheduleEntity>)

    @Update
    suspend fun updateSchedule(schedule: StudyScheduleEntity)

    @Query("UPDATE study_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setScheduleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM study_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)
}
