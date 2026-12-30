package com.example.service

import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ChronoLockApp
import com.example.LockShieldContent
import com.example.MainActivity
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.ui.theme.ChronoLockTheme
import com.example.ui.theme.DesignTemplate
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Displays a true full-screen TYPE_APPLICATION_OVERLAY window directly on top of any blocked app.
 * Unlike startActivity() from background services, WindowManager overlays cannot be silently dropped
 * by Android Background Activity Launch (BAL) restrictions when SYSTEM_ALERT_WINDOW is granted.
 */
object BlockOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var pendingDismissRunnable: Runnable? = null
    @Volatile
    private var activeTargetKey: String = ""

    fun isShowing(): Boolean = overlayView != null

    fun currentTargetKey(): String = activeTargetKey

    fun show(
        context: Context,
        targetUnlockKey: String,
        displayName: String,
    ): Boolean {
        val appContext = context.applicationContext
        if (!Settings.canDrawOverlays(appContext)) return false

        mainHandler.post {
            showOnMainThread(appContext, targetUnlockKey, displayName)
        }
        return true
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dismissOnMainThread(appContext)
        } else {
            mainHandler.post { dismissOnMainThread(appContext) }
        }
    }

    private fun showOnMainThread(
        appContext: Context,
        targetUnlockKey: String,
        displayName: String,
    ) {
        if (!Settings.canDrawOverlays(appContext)) return
        if (overlayView != null && activeTargetKey == targetUnlockKey) return

        dismissOnMainThread(appContext)

        val app = appContext as? ChronoLockApp ?: return
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return

        val owner = OverlayLifecycleOwner()
        owner.performRestore()

        val rootContainer = OverlayRootContainer(appContext) {
            returnToChronoLock(appContext)
        }.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            isFocusableInTouchMode = true
            requestFocus()
        }

        val composeView = ComposeView(appContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)

            setContent {
                val scope = rememberCoroutineScope()
                val timerState by app.container.timerEngine.state.collectAsStateWithLifecycle()
                val settings by app.container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                    initialValue = UserSettings()
                )
                val activeTemplate = DesignTemplate.fromId(settings.designTemplateId)
                val hasActiveCountdown = timerState.targetEndEpochMs > 0L
                val locale = LocalLocale.current.platformLocale
                val unlockFormatter = remember(locale) { SimpleDateFormat("h:mm a", locale) }
                val friendlyUnlock = if (hasActiveCountdown) {
                    remember(unlockFormatter, timerState.targetEndEpochMs) {
                        unlockFormatter.format(Date(timerState.targetEndEpochMs))
                    }
                } else {
                    "Tomorrow"
                }

                ChronoLockTheme(
                    template = activeTemplate,
                    darkTheme = settings.darkTheme,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LockShieldContent(
                            blockedAppName = displayName,
                            isPreview = false,
                            remainingTime = if (hasActiveCountdown) timerState.formattedRemaining else "Limit Reached",
                            unlockTime = friendlyUnlock,
                            sessionLabel = if (hasActiveCountdown) "Focus Lock" else "Daily App Cap",
                            totalFineRs = settings.totalFineRs,
                            passFineAmountRs = SettingsRepository.FINE_APP_PASS_RS,
                            rewardPassesAvailable = settings.rewardPassesAvailable,
                            blockedAttempts = timerState.blockedAttemptsThisSession,
                            onContinueStudy = {
                                returnToChronoLock(appContext)
                            },
                            onUseFreePass = {
                                scope.launch {
                                    val consumed = app.container.settingsRepository.consumeRewardPass()
                                    if (!consumed) {
                                        Toast.makeText(
                                            appContext,
                                            "No free passes left",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        return@launch
                                    }
                                    if (targetUnlockKey.isNotBlank()) {
                                        app.container.bridge.grantTemporaryUnlock(
                                            targetUnlockKey,
                                            SettingsRepository.TEMP_UNLOCK_DURATION_MS,
                                        )
                                    }
                                    Toast.makeText(
                                        appContext,
                                        "Free pass used · $displayName open for 5 min",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    dismissOnMainThread(appContext)
                                }
                            },
                            onPayFineToOpen = {
                                scope.launch {
                                    val added = app.container.settingsRepository.addAppPassFine()
                                    if (targetUnlockKey.isNotBlank()) {
                                        app.container.bridge.grantTemporaryUnlock(
                                            targetUnlockKey,
                                            SettingsRepository.TEMP_UNLOCK_DURATION_MS,
                                        )
                                    }
                                    Toast.makeText(
                                        appContext,
                                        "₹$added fine added · $displayName open for 5 min",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    dismissOnMainThread(appContext)
                                }
                            },
                        )
                    }
                }
            }
        }

        rootContainer.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }

        val added = runCatching { wm.addView(rootContainer, params) }.isSuccess
        if (added) {
            overlayView = rootContainer
            lifecycleOwner = owner
            activeTargetKey = targetUnlockKey
        } else {
            owner.destroy()
            LockShieldLauncher.launchShieldActivityFallback(appContext, displayName, targetUnlockKey)
        }
    }

    private fun returnToChronoLock(appContext: Context) {
        LockShieldLauncher.markReturningToChronoLock()
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching { nm?.cancel(NotificationHelper.NOTIF_ID_SHIELD) }

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        // Launch while the overlay window is STILL attached so Android grants foreground/BAL exemption.
        val launchedViaService = FocusAccessibilityService.startActivityFromService(intent)
        if (!launchedViaService) {
            val startedDirect = runCatching { appContext.startActivity(intent) }.isSuccess
            if (!startedDirect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic().apply {
                    setPendingIntentCreatorBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                }
                val pi = PendingIntent.getActivity(
                    appContext,
                    NotificationHelper.NOTIF_ID_SHIELD + 20,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                runCatching {
                    pi.send(appContext, 0, null, null, null, null, options.toBundle())
                }
            }
        }

        // Dismiss slightly after MainActivity launches (MainActivity.onResume also dismisses immediately).
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable { dismissOnMainThread(appContext) }
        pendingDismissRunnable = runnable
        mainHandler.postDelayed(runnable, 400L)
    }

    private fun dismissOnMainThread(appContext: Context) {
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissRunnable = null
        val view = overlayView
        val owner = lifecycleOwner
        overlayView = null
        lifecycleOwner = null
        activeTargetKey = ""
        if (view != null) {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            runCatching { wm?.removeViewImmediate(view) }
        }
        owner?.destroy()
    }

    private class OverlayRootContainer(
        context: Context,
        private val onBackPressed: () -> Unit,
    ) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    onBackPressed()
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun performRestore() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            runCatching {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
    }
}
