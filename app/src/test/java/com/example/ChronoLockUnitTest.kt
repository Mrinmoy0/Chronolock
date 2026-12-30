package com.example

import com.example.data.db.StudyScheduleEntity
import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import com.example.data.model.StrictnessTier
import com.example.data.model.TimerPhase
import com.example.data.prefs.UserSettings
import com.example.data.remote.CloudProgressRepository
import com.example.data.remote.LeaderboardEntry
import com.example.data.remote.LeaderboardFormatters
import com.example.data.remote.LeaderboardMetric
import com.example.domain.AnalyticsCalculator
import com.example.domain.ExamCountdownHelper
import com.example.domain.StudyHistoryBuilder
import com.example.domain.TimerState
import com.example.service.ScheduleAlarmReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ChronoLockUnitTest {

    @Test
    fun strictnessTiers_enforcePauseRules() {
        val standardState = TimerState(
            phase = TimerPhase.FOCUS,
            isRunning = true,
            strictness = StrictnessTier.STANDARD,
        )
        val strictState = standardState.copy(strictness = StrictnessTier.STRICT)
        val ironcladState = standardState.copy(strictness = StrictnessTier.IRONCLAD)

        assertTrue(standardState.canPause)
        assertFalse(strictState.canPause)
        assertTrue(strictState.isStrictLockedFocus)
        assertFalse(ironcladState.canPause)
        assertTrue(ironcladState.isStrictLockedFocus)
        assertTrue(StrictnessTier.IRONCLAD.requireCode)
        assertTrue(StrictnessTier.IRONCLAD.requireTypedPledge)
    }

    @Test
    fun timerFormatting_handlesMinutesAndHours() {
        val short = TimerState(remainingMs = 25L * 60_000L)
        assertEquals("25:00", short.formattedRemaining)

        val long = TimerState(remainingMs = 90L * 60_000L)
        assertEquals("1:30:00", long.formattedRemaining)

        val zero = TimerState(remainingMs = 0L)
        assertEquals("00:00", zero.formattedRemaining)
    }

    @Test
    fun scheduleNextTrigger_findsMatchingWeekday() {
        val monMorning = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 28) // Monday
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val schedule = StudyScheduleEntity(
            title = "Morning Block",
            subjectId = 1L,
            subjectName = "Algorithms",
            subjectColorIndex = 0,
            startHour = 8,
            startMinute = 30,
            focusMinutes = 50,
            breakMinutes = 10,
            rounds = 2,
            daysMask = 0b0000001, // Monday only
            isEnabled = true,
        )

        val next = ScheduleAlarmReceiver.computeNextTriggerMs(schedule, monMorning)
        assertNotNull(next)
        val resultCal = Calendar.getInstance().apply { timeInMillis = next!! }
        assertEquals(Calendar.MONDAY, resultCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun leaderboardFormatters_sanitizeInitialsAndDuration() {
        assertEquals("MP", LeaderboardFormatters.computeInitials("  Maya   Patel "))
        assertEquals("AL", LeaderboardFormatters.computeInitials("Alex"))
        assertEquals("FL", LeaderboardFormatters.computeInitials("   "))
        assertEquals(40, LeaderboardFormatters.sanitizeDisplayName("X".repeat(60)).length)
        assertEquals("45m", LeaderboardFormatters.formatDuration(45L))
        assertEquals("2h", LeaderboardFormatters.formatDuration(120L))
        assertEquals("1h 35m", LeaderboardFormatters.formatDuration(95L))
    }

    @Test
    fun leaderboardFormatters_sortBySelectedMetric() {
        val a = LeaderboardEntry(
            userId = "u1",
            displayName = "Aria",
            totalFocusMinutes = 120,
            weekFocusMinutes = 120,
            currentStreakDays = 2,
            totalFineRs = 25,
        )
        val b = LeaderboardEntry(
            userId = "u2",
            displayName = "Ben",
            totalFocusMinutes = 300,
            weekFocusMinutes = 60,
            currentStreakDays = 9,
            totalFineRs = 5,
        )
        val c = LeaderboardEntry(
            userId = "u3",
            displayName = "Cara",
            totalFocusMinutes = 180,
            weekFocusMinutes = 150,
            currentStreakDays = 5,
            totalFineRs = 0,
        )
        val list = listOf(a, b, c)

        assertEquals(listOf("u2", "u3", "u1"), LeaderboardFormatters.sortEntries(list, LeaderboardMetric.ALL_TIME).map { it.userId })
        assertEquals(listOf("u3", "u1", "u2"), LeaderboardFormatters.sortEntries(list, LeaderboardMetric.THIS_WEEK).map { it.userId })
        assertEquals(listOf("u2", "u3", "u1"), LeaderboardFormatters.sortEntries(list, LeaderboardMetric.STREAK).map { it.userId })
        assertEquals(listOf("u3", "u2", "u1"), LeaderboardFormatters.sortEntries(list, LeaderboardMetric.FINE).map { it.userId })
        assertEquals("₹25", LeaderboardFormatters.formatMetricValue(a, LeaderboardMetric.FINE))
    }

    private fun epochAt(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun session(
        id: Long,
        startMs: Long,
        endMs: Long,
        minutes: Int,
        status: SessionStatus = SessionStatus.COMPLETED,
    ) = StudySessionEntity(
        id = id,
        subjectId = 1L,
        subjectName = "Physics",
        subjectColorIndex = 0,
        startEpochMs = startMs,
        plannedEndEpochMs = endMs,
        actualEndEpochMs = endMs,
        plannedMinutes = minutes,
        completedMinutes = minutes,
        strictnessName = StrictnessTier.STRICT.name,
        statusName = status.name,
    )

    @Test
    fun analyticsCalculator_keepsExactSevenDayRollingWindow() {
        val now = epochAt(2026, Calendar.DECEMBER, 29, 15, 0) // Today
        val sessions = listOf(
            // Today (day 0)
            session(1, epochAt(2026, Calendar.DECEMBER, 29, 14, 0), epochAt(2026, Calendar.DECEMBER, 29, 14, 30), 30),
            // 6 days ago (day -6, still inside 7-day week window!)
            session(2, epochAt(2026, Calendar.DECEMBER, 23, 10, 0), epochAt(2026, Calendar.DECEMBER, 23, 10, 45), 45),
            // 7 days ago (day -7, outside 7-day rolling window but still counted in all-time total!)
            session(3, epochAt(2026, Calendar.DECEMBER, 22, 18, 0), epochAt(2026, Calendar.DECEMBER, 22, 19, 0), 60),
        )

        val result = AnalyticsCalculator.compute(
            allSessions = sessions,
            apps = emptyList(),
            settings = UserSettings(totalFineRs = 25, earlyStopFineRs = 20, appPassFineRs = 5),
            nowEpochMs = now,
        )

        assertEquals(7, result.dailyBars.size)
        assertTrue(result.dailyBars.last().isToday)
        assertEquals(30, result.todayMinutes)
        assertEquals(75, result.weekMinutes)
        assertEquals(135, result.totalCompletedMinutes)
        assertEquals(3, result.completedCount)
        assertEquals(45, result.dailyBars.first().completedMinutes)
        assertEquals(30, result.dailyBars.last().completedMinutes)
        assertEquals(25, result.totalFineRs)
    }

    @Test
    fun analyticsCalculator_creditsMidnightCrossingSessionAndZeroStartToToday() {
        val now = epochAt(2026, Calendar.DECEMBER, 29, 8, 0)
        val crossMidnight = session(
            id = 1,
            startMs = epochAt(2026, Calendar.DECEMBER, 28, 23, 50),
            endMs = epochAt(2026, Calendar.DECEMBER, 29, 0, 15),
            minutes = 25,
        )
        val zeroStart = session(
            id = 2,
            startMs = 0L,
            endMs = epochAt(2026, Calendar.DECEMBER, 29, 7, 30),
            minutes = 50,
        )
        val broken = session(
            id = 3,
            startMs = epochAt(2026, Calendar.DECEMBER, 29, 6, 0),
            endMs = epochAt(2026, Calendar.DECEMBER, 29, 6, 10),
            minutes = 10,
            status = SessionStatus.BROKEN,
        )

        val result = AnalyticsCalculator.compute(
            allSessions = listOf(crossMidnight, zeroStart, broken),
            apps = emptyList(),
            settings = UserSettings(),
            nowEpochMs = now,
        )

        assertEquals(75, result.todayMinutes)
        assertEquals(75, result.weekMinutes)
        assertEquals(75, result.totalCompletedMinutes)
        assertEquals(2, result.completedCount)
        assertEquals(1, result.brokenCount)
        assertEquals(1, result.currentStreakDays)
        assertEquals(1, result.dailyBars.last().brokenCount)
    }

    @Test
    fun analyticsCalculator_countsConsecutiveWeekStreakProperly() {
        val now = epochAt(2026, Calendar.DECEMBER, 29, 12, 0)
        val sessions = (0..6).map { offset ->
            val day = 29 - offset
            session(
                id = (offset + 1).toLong(),
                startMs = epochAt(2026, Calendar.DECEMBER, day, 9, 0),
                endMs = epochAt(2026, Calendar.DECEMBER, day, 9, 25),
                minutes = 25,
            )
        }

        val result = AnalyticsCalculator.compute(
            allSessions = sessions,
            apps = emptyList(),
            settings = UserSettings(),
            nowEpochMs = now,
        )

        assertEquals(7, result.currentStreakDays)
        assertEquals(175, result.weekMinutes)
        assertEquals(175, result.totalCompletedMinutes)
    }

    @Test
    fun studyHistoryBuilder_separates7DayScreenAndMonthWeeks() {
        val now = epochAt(2026, Calendar.DECEMBER, 29, 15, 0)
        val sessions = listOf(
            // Today (Week 0)
            session(1, epochAt(2026, Calendar.DECEMBER, 29, 10, 0), epochAt(2026, Calendar.DECEMBER, 29, 10, 25), 25),
            // 2 days ago (Week 0)
            session(2, epochAt(2026, Calendar.DECEMBER, 27, 14, 0), epochAt(2026, Calendar.DECEMBER, 27, 14, 50), 50),
            // 9 days ago (Week 1 = Last week, NOT in 7-day screen)
            session(3, epochAt(2026, Calendar.DECEMBER, 20, 9, 0), epochAt(2026, Calendar.DECEMBER, 20, 9, 45), 45),
            // 22 days ago (Week 3 = 3 weeks ago)
            session(4, epochAt(2026, Calendar.DECEMBER, 7, 18, 0), epochAt(2026, Calendar.DECEMBER, 7, 18, 30), 30),
            // 40 days ago (outside 1-month window)
            session(5, epochAt(2026, Calendar.NOVEMBER, 19, 10, 0), epochAt(2026, Calendar.NOVEMBER, 19, 10, 60), 60),
        )

        val todayBucket = StudyHistoryBuilder.buildToday(sessions, now)
        assertNotNull(todayBucket)
        assertEquals("Today", todayBucket!!.dayLabel)
        assertEquals(25, todayBucket.completedMinutes)
        assertEquals(1, todayBucket.sessions.size)

        val nextDay = epochAt(2026, Calendar.DECEMBER, 30, 8, 0)
        assertEquals(null, StudyHistoryBuilder.buildToday(sessions, nextDay))

        val last7 = StudyHistoryBuilder.buildLast7Days(sessions, now)
        assertEquals(2, last7.size)
        assertEquals("Today", last7[0].dayLabel)
        assertEquals(25, last7[0].completedMinutes)
        assertEquals(50, last7[1].completedMinutes)

        val weeks = StudyHistoryBuilder.buildMonthWeeks(sessions, now)
        assertEquals(5, weeks.size)
        assertEquals("This week", weeks[0].weekLabel)
        assertEquals(75, weeks[0].totalMinutes)
        assertEquals(7, weeks[0].days.size)
        assertEquals("Last week", weeks[1].weekLabel)
        assertEquals(45, weeks[1].totalMinutes)
        assertEquals("2 weeks ago", weeks[2].weekLabel)
        assertEquals(0, weeks[2].totalMinutes)
        assertEquals("3 weeks ago", weeks[3].weekLabel)
        assertEquals(30, weeks[3].totalMinutes)
        assertEquals(150, weeks.sumOf { it.totalMinutes })
    }

    @Test
    fun cloudSessionKey_isDeterministicAndRuleSafe() {
        val s1 = session(1, 1735450000000L, 1735451500000L, 25, SessionStatus.COMPLETED)
        val s2 = session(99, 1735450000000L, 1735451500000L, 25, SessionStatus.COMPLETED)
        val key1 = CloudProgressRepository.sessionKeyFor(s1)
        val key2 = CloudProgressRepository.sessionKeyFor(s2)
        assertEquals(key1, key2)
        assertTrue(key1.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun examCountdown_datePickerUtcRoundTripPreservesCalendarDayAcrossTimeZones() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles")) // UTC-8
            val now = epochAt(2026, Calendar.DECEMBER, 29, 21, 0)
            val targetLocal = epochAt(2027, Calendar.JANUARY, 5, 12, 0)

            val utcPickerMs = ExamCountdownHelper.localToUtcDatePickerMs(targetLocal)
            val restoredLocal = ExamCountdownHelper.utcDatePickerMsToLocalNoon(utcPickerMs)

            assertEquals(7, ExamCountdownHelper.daysRemaining(restoredLocal, now))
            val restoredCal = Calendar.getInstance().apply { timeInMillis = restoredLocal }
            assertEquals(2027, restoredCal.get(Calendar.YEAR))
            assertEquals(Calendar.JANUARY, restoredCal.get(Calendar.MONTH))
            assertEquals(5, restoredCal.get(Calendar.DAY_OF_MONTH))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
