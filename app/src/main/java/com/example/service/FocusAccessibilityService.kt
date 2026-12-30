package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.data.model.YOUTUBE_PACKAGE
import com.example.data.model.YOUTUBE_SHORTS_UNLOCK_KEY
import com.example.data.prefs.BlockerStateBridge
import java.lang.ref.WeakReference

class FocusAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeServiceRef = WeakReference(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeServiceRef?.get() === this) {
            activeServiceRef = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeServiceRef?.get() === this) {
            activeServiceRef = null
        }
        super.onDestroy()
    }

    private var lastContentCheckMs = 0L
    private var lastShortsCheckMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventType = event?.eventType ?: return
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return

        val eventPkg = event.packageName?.toString().orEmpty()
        val isWindowTransition = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        val now = System.currentTimeMillis()

        // Skip redundant binder IPC for high-frequency scroll/content events from ChronoLock or within throttle window
        if (!isWindowTransition) {
            if (eventPkg == packageName || (now - lastContentCheckMs) < 500L) {
                return
            }
            lastContentCheckMs = now
        }

        val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull().orEmpty()

        // If user leaves the blocked app via Home gesture/button while overlay is open, dismiss overlay cleanly
        val isHomeScreen = eventPkg.contains("launcher", ignoreCase = true) ||
            eventPkg.contains(".home", ignoreCase = true) ||
            rootPkg.contains("launcher", ignoreCase = true) ||
            rootPkg.contains(".home", ignoreCase = true)
        if (isWindowTransition &&
            BlockOverlayController.isShowing() &&
            eventPkg != packageName &&
            isHomeScreen
        ) {
            BlockOverlayController.dismiss(this)
            return
        }

        val candidatePkg = when {
            rootPkg.isNotBlank() && !isIgnoredPackage(rootPkg) -> rootPkg
            eventPkg.isNotBlank() && !isIgnoredPackage(eventPkg) -> eventPkg
            else -> return
        }

        val bridge = BlockerStateBridge(applicationContext)

        // 1. Check soft daily app time limits (active even when no Pomodoro session is running)
        val dailyLimits = bridge.getDailyAppLimits()
        val limitPkg = when {
            dailyLimits.containsKey(candidatePkg) -> candidatePkg
            eventPkg.isNotBlank() && dailyLimits.containsKey(eventPkg) -> eventPkg
            else -> null
        }
        if (limitPkg != null && !bridge.isTemporarilyUnlocked(limitPkg)) {
            val dailyLimitMin = dailyLimits[limitPkg] ?: 0
            if (dailyLimitMin > 0) {
                val usedMin = AppUsageHelper.getTodayUsageMinutes(this, limitPkg)
                val appLabel = LockShieldLauncher.resolveAppLabel(this, limitPkg)
                if (usedMin >= dailyLimitMin) {
                    LockShieldLauncher.triggerShield(
                        context = this,
                        bridge = bridge,
                        targetUnlockKey = limitPkg,
                        displayName = "$appLabel (Daily limit)",
                        targetEndEpochMs = 0L,
                    )
                    return
                } else {
                    val warnThreshold = (dailyLimitMin - 5).coerceAtLeast((dailyLimitMin * 0.8f).toInt())
                    val dayKey = AppUsageHelper.todayDayKey()
                    if (usedMin >= warnThreshold && !bridge.hasShownDailyLimitWarning(limitPkg, dayKey)) {
                        bridge.markDailyLimitWarningShown(limitPkg, dayKey)
                        NotificationHelper.postDailyLimitWarning(this, appLabel, dailyLimitMin - usedMin)
                    }
                }
            }
        }

        // 2. Check active focus timer block list
        val snap = bridge.readSnapshot()
        if (!snap.isLocked || snap.isPaused) return

        if (snap.targetEndEpochMs > 0L && now >= snap.targetEndEpochMs) {
            bridge.clearLock()
            return
        }

        val blockedPkg = when {
            candidatePkg in snap.blockedPackages -> candidatePkg
            eventPkg.isNotBlank() && eventPkg in snap.blockedPackages -> eventPkg
            else -> null
        }

        if (blockedPkg != null) {
            if (bridge.isTemporarilyUnlocked(blockedPkg)) return
            LockShieldLauncher.triggerShield(
                context = this,
                bridge = bridge,
                targetUnlockKey = blockedPkg,
                displayName = LockShieldLauncher.resolveAppLabel(this, blockedPkg),
                targetEndEpochMs = snap.targetEndEpochMs,
            )
            return
        }

        // 3. YouTube allowed for learning, with YouTube Shorts Blocker active
        val activeYt = candidatePkg == YOUTUBE_PACKAGE || eventPkg == YOUTUBE_PACKAGE
        if (activeYt &&
            bridge.isBlockYouTubeShortsEnabled() &&
            !bridge.isTemporarilyUnlocked(YOUTUBE_SHORTS_UNLOCK_KEY)
        ) {
            if (!isWindowTransition && (now - lastShortsCheckMs) < 550L) {
                return
            }
            lastShortsCheckMs = now
            if (isYouTubeShortsVisible()) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                LockShieldLauncher.triggerShield(
                    context = this,
                    bridge = bridge,
                    targetUnlockKey = YOUTUBE_SHORTS_UNLOCK_KEY,
                    displayName = "YouTube Shorts",
                    targetEndEpochMs = snap.targetEndEpochMs,
                )
            }
        }
    }

    private fun isIgnoredPackage(pkg: String): Boolean {
        return pkg == packageName || pkg == "com.android.systemui" || pkg == "android"
    }

    private fun isYouTubeShortsVisible(): Boolean {
        val root = rootInActiveWindow ?: return false
        return try {
            SHORTS_VIEW_IDS.any { viewId ->
                val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
                !nodes.isNullOrEmpty()
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    companion object {
        @Volatile
        private var activeServiceRef: WeakReference<FocusAccessibilityService>? = null

        fun startActivityFromService(intent: Intent): Boolean {
            val service = activeServiceRef?.get() ?: return false
            return runCatching {
                service.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        private val SHORTS_VIEW_IDS = listOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_progress_bar",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/shorts_container",
        )
    }
}
