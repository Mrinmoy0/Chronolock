package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

object ExamCountdownHelper {

    fun daysRemaining(examDateEpochMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        if (examDateEpochMs <= 0L) return -1
        val startToday = midnightMs(nowMs)
        val startExam = midnightMs(examDateEpochMs)
        val diffMs = startExam - startToday
        if (diffMs < 0L) return -1
        return ceil(diffMs / 86_400_000.0).toInt().coerceAtLeast(0)
    }

    fun suggestedDailyMinutes(
        examDateEpochMs: Long,
        totalTargetHours: Int,
        fallbackMinutes: Int = 180,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        val days = daysRemaining(examDateEpochMs, nowMs)
        if (days < 0) return fallbackMinutes.coerceIn(30, 600)
        val effectiveDays = days.coerceAtLeast(1)
        val totalMinutes = totalTargetHours.coerceIn(1, 1000) * 60
        val raw = ceil(totalMinutes.toDouble() / effectiveDays.toDouble()).toInt()
        val rounded = ((raw + 7) / 15) * 15
        return rounded.coerceIn(30, 480)
    }

    fun formatDateLabel(epochMs: Long): String {
        if (epochMs <= 0L) return "Pick date"
        return SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(epochMs))
    }

    fun formatDailyTarget(minutes: Int): String {
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m / day"
            hrs > 0 -> "${hrs}h / day"
            else -> "${mins}m / day"
        }
    }

    fun midnightMs(epochMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /** Material 3 DatePicker works strictly in UTC midnight for calendar days. */
    fun localToUtcDatePickerMs(localEpochMs: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localEpochMs }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0,
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun utcDatePickerMsToLocalNoon(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return Calendar.getInstance().apply {
            clear()
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                12,
                0,
                0,
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
