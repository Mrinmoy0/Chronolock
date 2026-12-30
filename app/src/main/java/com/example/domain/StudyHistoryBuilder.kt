package com.example.domain

import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayHistoryBucket(
    val dayKey: String,
    val dayLabel: String,
    val dateLabel: String,
    val isToday: Boolean,
    val completedMinutes: Int,
    val completedCount: Int,
    val brokenCount: Int,
    val sessions: List<StudySessionEntity>,
)

data class WeekHistoryBucket(
    val weekKey: String,
    val weekLabel: String,
    val dateRangeLabel: String,
    val totalMinutes: Int,
    val completedCount: Int,
    val brokenCount: Int,
    val days: List<DayHistoryBucket>,
)

/**
 * Pure day-wise and time-wise history builders:
 * - last7Days(): exact trailing 7 days for the main Progress screen
 * - lastMonthWeeks(): trailing 30 days (1 month) grouped week by week and expandable to days
 */
object StudyHistoryBuilder {
    const val DAYS_IN_WEEK = 7
    const val DAYS_IN_MONTH = 30

    private fun startOfDay(epochMs: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = epochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun dayKey(cal: Calendar): String = String.format(
        Locale.US,
        "%04d%02d%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )

    private fun dayKey(epochMs: Long): String = dayKey(Calendar.getInstance().apply { timeInMillis = epochMs })

    fun buildToday(
        allSessions: List<StudySessionEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): DayHistoryBucket? {
        val todayCal = startOfDay(nowEpochMs)
        val todayKey = dayKey(todayCal)
        val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        val todaySessions = allSessions.filter { session ->
            val ts = AnalyticsCalculator.effectiveEpochMs(session).takeIf { it > 0L } ?: nowEpochMs
            dayKey(ts) == todayKey
        }.sortedByDescending { AnalyticsCalculator.effectiveEpochMs(it) }

        if (todaySessions.isEmpty()) return null
        val completed = todaySessions.filter { it.status == SessionStatus.COMPLETED && it.completedMinutes > 0 }
        val broken = todaySessions.count { it.status == SessionStatus.BROKEN }
        return DayHistoryBucket(
            dayKey = todayKey,
            dayLabel = "Today",
            dateLabel = shortDateFmt.format(Date(todayCal.timeInMillis)),
            isToday = true,
            completedMinutes = completed.sumOf { it.completedMinutes },
            completedCount = completed.size,
            brokenCount = broken,
            sessions = todaySessions,
        )
    }

    fun buildLast7Days(
        allSessions: List<StudySessionEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<DayHistoryBucket> {
        val todayCal = startOfDay(nowEpochMs)
        val todayKey = dayKey(todayCal)
        val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = dayKey(yesterdayCal)
        val weekdayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        val validKeys = (0 until DAYS_IN_WEEK).map { offset ->
            val cal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            dayKey(cal) to cal.timeInMillis
        }
        val grouped = allSessions.groupBy { session ->
            val ts = AnalyticsCalculator.effectiveEpochMs(session).takeIf { it > 0L } ?: nowEpochMs
            dayKey(ts)
        }

        return validKeys.mapNotNull { (key, dayStartMs) ->
            val list = grouped[key]?.sortedByDescending {
                AnalyticsCalculator.effectiveEpochMs(it)
            }.orEmpty()
            if (list.isEmpty()) return@mapNotNull null
            val dayLabel = when (key) {
                todayKey -> "Today"
                yesterdayKey -> "Yesterday"
                else -> weekdayFmt.format(Date(dayStartMs))
            }
            val completed = list.filter { it.status == SessionStatus.COMPLETED && it.completedMinutes > 0 }
            val broken = list.count { it.status == SessionStatus.BROKEN }
            DayHistoryBucket(
                dayKey = key,
                dayLabel = dayLabel,
                dateLabel = shortDateFmt.format(Date(dayStartMs)),
                isToday = key == todayKey,
                completedMinutes = completed.sumOf { it.completedMinutes },
                completedCount = completed.size,
                brokenCount = broken,
                sessions = list,
            )
        }
    }

    /**
     * Groups the trailing 30 days (1 month) into rolling 7-day weeks ("This week", "Last week",
     * "2 weeks ago", "3 weeks ago", "Earlier this month") where every week expands into day-wise
     * rows and every day expands into individual time-wise sessions.
     */
    fun buildMonthWeeks(
        allSessions: List<StudySessionEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<WeekHistoryBucket> {
        val todayCal = startOfDay(nowEpochMs)
        val todayKey = dayKey(todayCal)
        val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = dayKey(yesterdayCal)
        val weekdayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        val grouped = allSessions.groupBy { session ->
            val ts = AnalyticsCalculator.effectiveEpochMs(session).takeIf { it > 0L } ?: nowEpochMs
            dayKey(ts)
        }

        val weekRanges = listOf(
            0..6,
            7..13,
            14..20,
            21..27,
            28 until DAYS_IN_MONTH,
        )

        return weekRanges.mapIndexed { index, dayOffsetRange ->
            val newestCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -dayOffsetRange.first) }
            val oldestCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -dayOffsetRange.last) }

            val days = dayOffsetRange.map { offset ->
                val dayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
                val key = dayKey(dayCal)
                val daySessions = grouped[key]?.sortedByDescending {
                    AnalyticsCalculator.effectiveEpochMs(it)
                }.orEmpty()
                val completed = daySessions.filter { it.status == SessionStatus.COMPLETED && it.completedMinutes > 0 }
                val broken = daySessions.count { it.status == SessionStatus.BROKEN }
                val dayLabel = when (key) {
                    todayKey -> "Today"
                    yesterdayKey -> "Yesterday"
                    else -> weekdayFmt.format(Date(dayCal.timeInMillis))
                }
                DayHistoryBucket(
                    dayKey = key,
                    dayLabel = dayLabel,
                    dateLabel = shortDateFmt.format(Date(dayCal.timeInMillis)),
                    isToday = key == todayKey,
                    completedMinutes = completed.sumOf { it.completedMinutes },
                    completedCount = completed.size,
                    brokenCount = broken,
                    sessions = daySessions,
                )
            }

            val weekLabel = when (index) {
                0 -> "This week"
                1 -> "Last week"
                2 -> "2 weeks ago"
                3 -> "3 weeks ago"
                else -> "Earlier this month"
            }
            val startText = shortDateFmt.format(Date(oldestCal.timeInMillis))
            val endText = shortDateFmt.format(Date(newestCal.timeInMillis))
            val rangeLabel = if (startText == endText) endText else "$startText – $endText"

            WeekHistoryBucket(
                weekKey = "week_$index",
                weekLabel = weekLabel,
                dateRangeLabel = rangeLabel,
                totalMinutes = days.sumOf { it.completedMinutes },
                completedCount = days.sumOf { it.completedCount },
                brokenCount = days.sumOf { it.brokenCount },
                days = days,
            )
        }
    }
}
