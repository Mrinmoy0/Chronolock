package com.example.domain

import com.example.data.db.BlockedAppEntity
import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import com.example.data.prefs.UserSettings
import com.example.ui.DailyFocusBar
import com.example.ui.FocusAnalytics
import com.example.ui.SubjectSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure, deterministic time-management & 7-day rolling analytics calculator.
 * Uses local calendar day boundaries (normalized to 00:00:00.000) and always falls back to
 * actualEndEpochMs/nowEpochMs so completed sessions are never lost to missing start timestamps.
 */
object AnalyticsCalculator {

    const val DAYS_IN_WEEK = 7

    /**
     * Resolves the canonical timestamp used to assign a session to a calendar day.
     * Prefer actualEndEpochMs so a session finished today (e.g., started at 23:50 and completed
     * at 00:15) is immediately credited to today and counted accurately in the 7-day window.
     */
    fun effectiveEpochMs(session: StudySessionEntity): Long = when {
        session.actualEndEpochMs > 0L -> session.actualEndEpochMs
        session.plannedEndEpochMs > 0L -> session.plannedEndEpochMs
        session.startEpochMs > 0L -> session.startEpochMs
        else -> 0L
    }

    private fun startOfDayCalendar(epochMs: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = epochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun dayKey(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d%02d%02d", y, m, d)
    }

    private fun dayKey(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d%02d%02d", y, m, d)
    }

    fun compute(
        allSessions: List<StudySessionEntity>,
        apps: List<BlockedAppEntity>,
        settings: UserSettings,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): FocusAnalytics {
        val completed = allSessions.filter {
            it.status == SessionStatus.COMPLETED && it.completedMinutes > 0
        }
        val broken = allSessions.filter { it.status == SessionStatus.BROKEN }
        val total = completed.size + broken.size
        val score = if (total == 0) 100 else ((completed.size * 100f) / total.toFloat()).toInt()

        val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val todayCal = startOfDayCalendar(nowEpochMs)
        val todayKey = dayKey(todayCal)

        val completedByDay: Map<String, List<StudySessionEntity>> = completed.groupBy { session ->
            val ts = effectiveEpochMs(session).takeIf { it > 0L } ?: nowEpochMs
            dayKey(ts)
        }
        val brokenByDay: Map<String, Int> = broken.groupingBy { session ->
            val ts = effectiveEpochMs(session).takeIf { it > 0L } ?: nowEpochMs
            dayKey(ts)
        }.eachCount()

        val todayMinutes = completedByDay[todayKey]?.sumOf { it.completedMinutes } ?: 0

        // Exact 7-day rolling window: (today - 6 days) through today inclusive = 7 full days
        val bars = mutableListOf<DailyFocusBar>()
        val windowCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -(DAYS_IN_WEEK - 1))
        }
        var weekMinutes = 0
        for (i in 0 until DAYS_IN_WEEK) {
            val key = dayKey(windowCal)
            val mins = completedByDay[key]?.sumOf { it.completedMinutes } ?: 0
            val brk = brokenByDay[key] ?: 0
            weekMinutes += mins
            bars.add(
                DailyFocusBar(
                    dayLabel = shortDayFmt.format(Date(windowCal.timeInMillis))
                        .take(2)
                        .uppercase(Locale.getDefault()),
                    completedMinutes = mins,
                    brokenCount = brk,
                    isToday = i == DAYS_IN_WEEK - 1,
                )
            )
            windowCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Consecutive day streak ending today (or yesterday if no session yet today)
        val completedDays = completedByDay.keys
        var streak = 0
        val streakCal = todayCal.clone() as Calendar
        if (dayKey(streakCal) !in completedDays) {
            streakCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (dayKey(streakCal) in completedDays) {
            streak++
            streakCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Subject breakdown (accurate across all completed sessions)
        val subjectMap = completed.groupBy { it.subjectName }
            .map { (name, items) ->
                SubjectSummary(
                    subjectName = name,
                    colorIndex = items.first().subjectColorIndex,
                    totalMinutes = items.sumOf { it.completedMinutes },
                    sessionCount = items.size,
                )
            }
            .sortedByDescending { it.totalMinutes }

        val sessionBlockedSum = allSessions.sumOf { it.blockedAttempts }
        val appBlockedSum = apps.sumOf { it.blockedCountTotal }
        val totalBlocked = maxOf(sessionBlockedSum, appBlockedSum)

        val totalCompletedMinutes = completed.sumOf { it.completedMinutes }

        return FocusAnalytics(
            punctualityScorePercent = score,
            completedCount = completed.size,
            brokenCount = broken.size,
            totalSessions = total,
            todayMinutes = todayMinutes,
            weekMinutes = weekMinutes,
            totalCompletedMinutes = totalCompletedMinutes,
            currentStreakDays = streak,
            totalDistractionsBlocked = totalBlocked,
            totalFineRs = settings.totalFineRs,
            earlyStopFineRs = settings.earlyStopFineRs,
            appPassFineRs = settings.appPassFineRs,
            dailyBars = bars,
            subjectBreakdown = subjectMap,
        )
    }
}
