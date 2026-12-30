package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.example.ChronoLockApp
import com.example.data.model.TimerPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.createChannels(this)
        val app = application as ChronoLockApp
        val engineState = app.container.timerEngine.state.value

        val initialNotif = NotificationHelper.buildTimerNotification(
            context = this,
            title = if (engineState.phase == TimerPhase.FOCUS) "Focus Session" else engineState.phase.label,
            subtitle = when {
                engineState.isPaused -> "Paused · ${engineState.formattedRemaining} remaining"
                engineState.isAppLockActive -> "${engineState.blockedAppsCount} apps locked until ${engineState.formattedTargetEnd}"
                else -> "Break active · ends ${engineState.formattedTargetEnd}"
            },
            remainingText = engineState.formattedRemaining,
            progressPercent = (engineState.progress * 100f).toInt(),
            isLocked = engineState.isAppLockActive,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_TIMER,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_TIMER, initialNotif)
        }

        startNotificationUpdater(app)
        return START_STICKY
    }

    private fun startNotificationUpdater(app: ChronoLockApp) {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            while (isActive) {
                val state = app.container.timerEngine.state.value
                if (state.phase == TimerPhase.IDLE) {
                    BlockOverlayController.dismiss(this@FocusTimerService)
                    stopSelf()
                    break
                }
                val notif = NotificationHelper.buildTimerNotification(
                    context = this@FocusTimerService,
                    title = if (state.phase == TimerPhase.FOCUS) "Focus Session" else state.phase.label,
                    subtitle = when {
                        state.isPaused -> "Paused · ${state.formattedRemaining} remaining"
                        state.isAppLockActive -> "Strict lock · ${state.blockedAppsCount} apps blocked · ends ${state.formattedTargetEnd}"
                        else -> "Unlocked break · ends ${state.formattedTargetEnd}"
                    },
                    remainingText = state.formattedRemaining,
                    progressPercent = (state.progress * 100f).toInt(),
                    isLocked = state.isAppLockActive,
                )
                nm?.notify(NotificationHelper.NOTIF_ID_TIMER, notif)

                // Backup foreground enforcement using Usage Access when lock is active
                if (state.isAppLockActive && !state.isPaused) {
                    val snap = app.container.bridge.readSnapshot()
                    if (snap.isLocked && !snap.isPaused && snap.blockedPackages.isNotEmpty()) {
                        val fgPkg = AppUsageHelper.getCurrentForegroundPackage(this@FocusTimerService)
                        if (fgPkg != null &&
                            fgPkg != packageName &&
                            fgPkg in snap.blockedPackages &&
                            !app.container.bridge.isTemporarilyUnlocked(fgPkg)
                        ) {
                            LockShieldLauncher.triggerShield(
                                context = this@FocusTimerService,
                                bridge = app.container.bridge,
                                targetUnlockKey = fgPkg,
                                displayName = LockShieldLauncher.resolveAppLabel(this@FocusTimerService, fgPkg),
                                targetEndEpochMs = snap.targetEndEpochMs,
                                cooldownMs = 1500L,
                            )
                        }
                    }
                } else {
                    BlockOverlayController.dismiss(this@FocusTimerService)
                }
                delay(1000L)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FocusTimerService::class.java))
            }
        }
    }
}
