package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_TIMER = "chronolock_timer_channel"
    const val CHANNEL_ALERT = "chronolock_alert_channel"
    const val CHANNEL_SHIELD = "chronolock_shield_channel"

    const val NOTIF_ID_TIMER = 1001
    const val NOTIF_ID_ALERT = 1002
    const val NOTIF_ID_SHIELD = 1003
    const val NOTIF_ID_SCHEDULE = 1004

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.notification_channel_timer_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_timer_desc)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.notification_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_alert_desc)
            enableVibration(true)
        }

        val shieldChannel = NotificationChannel(
            CHANNEL_SHIELD,
            context.getString(R.string.notification_channel_shield_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_shield_desc)
            enableVibration(true)
        }

        nm.createNotificationChannels(listOf(timerChannel, alertChannel, shieldChannel))
    }

    fun buildTimerNotification(
        context: Context,
        title: String,
        subtitle: String,
        remainingText: String,
        progressPercent: Int,
        isLocked: Boolean,
    ): Notification {
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val colorRes = if (isLocked) R.color.chrono_vermilion else R.color.chrono_teal

        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setColor(context.getColor(colorRes))
            .setContentTitle("$remainingText  ·  $title")
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun postPhaseCompleteAlert(context: Context, title: String, message: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val pi = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setColor(context.getColor(R.color.chrono_vermilion))
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(NOTIF_ID_ALERT, notif) }
    }

    fun postShieldInterceptAlert(
        context: Context,
        appName: String,
        unlockTimeFormatted: String,
        blockedPkg: String = "",
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val shieldIntent = Intent(context, com.example.LockShieldActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(com.example.LockShieldActivity.EXTRA_BLOCKED_APP_NAME, appName)
            putExtra(com.example.LockShieldActivity.EXTRA_BLOCKED_PKG, blockedPkg)
            putExtra(com.example.LockShieldActivity.EXTRA_IS_PREVIEW, false)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_ID_SHIELD,
            shieldIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_SHIELD)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setColor(context.getColor(R.color.chrono_crimson))
            .setContentTitle("$appName blocked by ChronoLock")
            .setContentText("Focus lock active until $unlockTimeFormatted · Tap to unlock or pay ₹5 fine.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_SHIELD, notif) }
    }

    fun postScheduleReminder(context: Context, title: String, subtitle: String, id: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val pi = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setColor(context.getColor(R.color.chrono_vermilion))
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(NOTIF_ID_SCHEDULE + id, notif) }
    }

    fun postDailyLimitWarning(context: Context, appName: String, remainingMinutes: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setColor(context.getColor(R.color.chrono_vermilion))
            .setContentTitle("$appName · ${remainingMinutes.coerceAtLeast(1)} min left today")
            .setContentText("You're close to your daily limit. It will pause once reached.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_SHIELD + appName.hashCode().coerceIn(-500, 500) + 600, notif) }
    }
}
