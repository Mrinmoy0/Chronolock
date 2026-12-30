package com.example.service

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.example.ChronoLockApp
import com.example.LockShieldActivity
import com.example.data.prefs.BlockerStateBridge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared launcher that records blocked-app intercepts, posts the shield notification,
 * and shows the full-screen WindowManager overlay (or LockShieldActivity fallback) immediately.
 */
object LockShieldLauncher {

    @Volatile
    private var returningToChronoLockUntilElapsedMs: Long = 0L

    fun markReturningToChronoLock(graceMs: Long = 1800L) {
        returningToChronoLockUntilElapsedMs = SystemClock.elapsedRealtime() + graceMs.coerceAtLeast(0L)
    }

    fun clearReturningToChronoLock() {
        returningToChronoLockUntilElapsedMs = 0L
    }

    fun triggerShield(
        context: Context,
        bridge: BlockerStateBridge,
        targetUnlockKey: String,
        displayName: String,
        targetEndEpochMs: Long,
        cooldownMs: Long = 1200L,
    ): Boolean {
        if (SystemClock.elapsedRealtime() < returningToChronoLockUntilElapsedMs) return false
        if (!bridge.tryClaimIntercept(targetUnlockKey, cooldownMs)) return false

        val app = context.applicationContext as? ChronoLockApp
        if (app != null) {
            app.container.timerEngine.onBlockedAppIntercepted(targetUnlockKey, displayName)
        } else {
            bridge.recordIntercept(displayName)
        }

        val formattedUnlock = if (targetEndEpochMs > 0L) {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(targetEndEpochMs))
        } else {
            "session end"
        }

        NotificationHelper.postShieldInterceptAlert(
            context = context,
            appName = displayName,
            unlockTimeFormatted = formattedUnlock,
            blockedPkg = targetUnlockKey,
        )

        if (Settings.canDrawOverlays(context)) {
            BlockOverlayController.show(
                context = context,
                targetUnlockKey = targetUnlockKey,
                displayName = displayName,
            )
        } else {
            launchShieldActivityFallback(
                context = context,
                displayName = displayName,
                targetUnlockKey = targetUnlockKey,
            )
        }
        return true
    }

    fun launchShieldActivityFallback(
        context: Context,
        displayName: String,
        targetUnlockKey: String,
    ) {
        val shieldIntent = Intent(context, LockShieldActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(LockShieldActivity.EXTRA_BLOCKED_APP_NAME, displayName)
            putExtra(LockShieldActivity.EXTRA_BLOCKED_PKG, targetUnlockKey)
            putExtra(LockShieldActivity.EXTRA_IS_PREVIEW, false)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
            val pi = PendingIntent.getActivity(
                context,
                NotificationHelper.NOTIF_ID_SHIELD + 10,
                shieldIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val sent = runCatching {
                pi.send(context, 0, null, null, null, null, options.toBundle())
            }.isSuccess
            if (!sent) {
                runCatching { context.startActivity(shieldIntent, options.toBundle()) }
            }
        } else {
            runCatching { context.startActivity(shieldIntent) }
        }
    }

    fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val ai = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}
