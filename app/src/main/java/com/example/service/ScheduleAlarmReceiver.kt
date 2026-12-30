package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.db.StudyScheduleEntity
import java.util.Calendar

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Scheduled Study Block"
        val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Focus Session"
        val focusMin = intent.getIntExtra(EXTRA_FOCUS_MIN, 25)
        val scheduleId = intent.getIntExtra(EXTRA_SCHEDULE_ID, 0)

        NotificationHelper.createChannels(context)
        NotificationHelper.postScheduleReminder(
            context = context,
            title = "Time to lock in: $title",
            subtitle = "$subject · ${focusMin}m strict Pomodoro starts now.",
            id = scheduleId,
        )
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_FOCUS_MIN = "extra_focus_min"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

        fun scheduleNextAlarm(context: Context, schedule: StudyScheduleEntity) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(context, schedule)

            if (!schedule.isEnabled || schedule.daysMask == 0) {
                am.cancel(pi)
                return
            }

            val nextTriggerMs = computeNextTriggerMs(schedule) ?: return
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMs, pi)
            }
        }

        fun cancelAlarm(context: Context, schedule: StudyScheduleEntity) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(buildPendingIntent(context, schedule))
        }

        private fun buildPendingIntent(context: Context, schedule: StudyScheduleEntity): PendingIntent {
            val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, schedule.title)
                putExtra(EXTRA_SUBJECT, schedule.subjectName)
                putExtra(EXTRA_FOCUS_MIN, schedule.focusMinutes)
                putExtra(EXTRA_SCHEDULE_ID, schedule.id.toInt())
            }
            return PendingIntent.getBroadcast(
                context,
                schedule.id.toInt() + 5000,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun computeNextTriggerMs(schedule: StudyScheduleEntity, nowMs: Long = System.currentTimeMillis()): Long? {
            if (!schedule.isEnabled || schedule.daysMask == 0) return null
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            for (offsetDays in 0..7) {
                val candidate = cal.clone() as Calendar
                candidate.add(Calendar.DAY_OF_YEAR, offsetDays)
                candidate.set(Calendar.HOUR_OF_DAY, schedule.startHour)
                candidate.set(Calendar.MINUTE, schedule.startMinute)
                candidate.set(Calendar.SECOND, 0)
                candidate.set(Calendar.MILLISECOND, 0)

                if (candidate.timeInMillis <= nowMs) continue
                val mondayZero = calendarDayToMondayZero(candidate.get(Calendar.DAY_OF_WEEK))
                if (schedule.isActiveOnDayIndex(mondayZero)) {
                    return candidate.timeInMillis
                }
            }
            return null
        }

        fun calendarDayToMondayZero(calendarDay: Int): Int {
            return when (calendarDay) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                Calendar.SUNDAY -> 6
                else -> 0
            }
        }
    }
}
