package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.remote.LeaderboardFormatters
import com.example.service.PermissionStatusHelper
import com.example.ui.MainViewModel
import com.example.ui.auth.authStateFlow
import com.example.ui.screens.AppSignInScreen
import com.example.ui.screens.BlockerScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.LeaderboardRoute
import com.example.ui.screens.LogScreen
import com.example.ui.screens.PermissionGateScreen
import com.example.ui.theme.ChronoLockTheme
import com.example.ui.theme.subjectColorFromIndex
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class ChronoDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    FOCUS(R.string.nav_focus, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_focus"),
    BLOCKER(R.string.nav_blocker, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_blocker"),
    LEADERBOARD(R.string.nav_leaderboard, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_leaderboard"),
    LOG(R.string.nav_log, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_log"),
}

@Composable
private fun destinationAccentColor(dest: ChronoDestination): Color = when (dest) {
    ChronoDestination.FOCUS -> MaterialTheme.colorScheme.primary
    ChronoDestination.BLOCKER -> MaterialTheme.colorScheme.secondary
    ChronoDestination.LEADERBOARD -> MaterialTheme.colorScheme.tertiary
    ChronoDestination.LOG -> subjectColorFromIndex(3)
}

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        com.example.service.BlockOverlayController.dismiss(this)
        com.example.service.LockShieldLauncher.clearReturningToChronoLock()
        val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
        runCatching { nm?.cancel(com.example.service.NotificationHelper.NOTIF_ID_SHIELD) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()

            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

            SideEffect {
                val style = if (settings.darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            ChronoLockTheme(
                template = com.example.ui.theme.DesignTemplate.fromId(settings.designTemplateId),
                darkTheme = settings.darkTheme,
            ) {
                val user = currentUser
                if (user == null) {
                    AppSignInScreen()
                } else {
                    val resolvedName = remember(
                        settings.profileDisplayName,
                        user.displayName,
                        user.email,
                    ) {
                        val raw = settings.profileDisplayName.takeIf { it.isNotBlank() }
                            ?: user.displayName?.takeIf { it.isNotBlank() }
                            ?: user.email?.substringBefore("@")
                            ?: "Focused Learner"
                        LeaderboardFormatters.sanitizeDisplayName(raw)
                    }
                    key(user.uid) {
                        ChronoLockRoot(
                            viewModel = viewModel,
                            userId = user.uid,
                            userDisplayName = resolvedName,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChronoLockRoot(
    viewModel: MainViewModel,
    userId: String,
    userDisplayName: String,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val blockedApps by viewModel.blockedApps.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val isCloudSynced by viewModel.isCloudSynced.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val searchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedAppCategory.collectAsStateWithLifecycle()
    val onlyBlocked by viewModel.onlyBlockedFilter.collectAsStateWithLifecycle()
    val todayAppUsageMinutes by viewModel.todayAppUsageMinutes.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(ChronoDestination.FOCUS) }
    var openProfileTrigger by rememberSaveable { mutableStateOf(false) }

    // Return to Focus tab when user presses Back on secondary tabs
    BackHandler(enabled = currentTab != ChronoDestination.FOCUS) {
        currentTab = ChronoDestination.FOCUS
    }

    // Refresh real Accessibility/UsageStats/Notification permissions on every resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions()
    }

    val openShieldPreview: () -> Unit = {
        val previewIntent = Intent(context, LockShieldActivity::class.java).apply {
            putExtra(
                LockShieldActivity.EXTRA_BLOCKED_APP_NAME,
                timerState.lastInterceptedApp.ifBlank { "Instagram" },
            )
            putExtra(LockShieldActivity.EXTRA_IS_PREVIEW, true)
        }
        context.startActivity(previewIntent)
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val activity = context as? android.app.Activity
            val shouldExplain = activity != null &&
                androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            if (askedNotificationOnce && !shouldExplain && !permissionStatus.notificationsGranted) {
                PermissionStatusHelper.openAppDetailsSettings(context)
            } else {
                askedNotificationOnce = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            PermissionStatusHelper.openAppDetailsSettings(context)
        }
    }

    if (!permissionStatus.allPermissionsGranted) {
        PermissionGateScreen(
            permissionStatus = permissionStatus,
            userName = userDisplayName,
            onRequestAccessibility = { PermissionStatusHelper.openAccessibilitySettings(context) },
            onRequestOverlay = { PermissionStatusHelper.openOverlaySettings(context) },
            onRequestUsageStats = { PermissionStatusHelper.openUsageAccessSettings(context) },
            onRequestNotifications = requestNotifications,
            onRefreshStatus = { viewModel.refreshPermissions() },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            ChronoDestination.entries.forEach { dest ->
                                val selected = dest == currentTab
                                val accent = destinationAccentColor(dest)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = accent,
                                        selectedTextColor = accent,
                                        indicatorColor = accent.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        ChronoDestination.entries.forEach { dest ->
                            val selected = dest == currentTab
                            val accent = destinationAccentColor(dest)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = accent,
                                    selectedTextColor = accent,
                                    indicatorColor = accent.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 140)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 90))
                    },
                    label = "tab_transition",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    when (tab) {
                        ChronoDestination.FOCUS -> FocusScreen(
                            timerState = timerState,
                            userName = userDisplayName,
                            userColorIndex = LeaderboardFormatters.colorIndexForUid(userId),
                            settings = settings,
                            permissionStatus = permissionStatus,
                            todayMinutes = analytics.todayMinutes,
                            onSelectPreset = viewModel::selectPreset,
                            onSetCustomDurations = viewModel::setCustomDurations,
                            onStartFocus = {
                                val latestPerms = viewModel.refreshPermissionsAndGet()
                                if (!latestPerms.allPermissionsGranted) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Please allow all required permissions first",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                    return@FocusScreen
                                }
                                viewModel.startFocus()
                            },
                            onStartBreak = viewModel::startBreak,
                            onTogglePause = viewModel::togglePause,
                            onSkipBreak = viewModel::skipBreak,
                            onEmergencyAbort = viewModel::emergencyAbort,
                            onDismissBanner = viewModel::clearBanner,
                            onOpenBlockerTab = { currentTab = ChronoDestination.BLOCKER },
                            onOpenProfile = {
                                openProfileTrigger = true
                                currentTab = ChronoDestination.LEADERBOARD
                            },
                            onSelectTemplate = { tpl -> viewModel.setDesignTemplate(tpl.id, settings.darkTheme) },
                            onToggleDarkMode = viewModel::setDarkTheme,
                            onSaveExamPlan = viewModel::saveExamPlan,
                            onClearExamPlan = viewModel::clearExamPlan,
                        )

                        ChronoDestination.BLOCKER -> BlockerScreen(
                            apps = blockedApps,
                            searchQuery = searchQuery,
                            selectedCategory = selectedCategory,
                            onlyBlocked = onlyBlocked,
                            settings = settings,
                            permissionStatus = permissionStatus,
                            isLockActive = timerState.isAppLockActive,
                            todayUsageMinutes = todayAppUsageMinutes,
                            getAppIcon = viewModel::getAppIcon,
                            onSearchChange = viewModel::setSearchQuery,
                            onCategorySelect = viewModel::selectCategoryFilter,
                            onToggleApp = viewModel::toggleAppBlocked,
                            onBlockAllSocial = viewModel::blockAllSocial,
                            onRefreshApps = viewModel::refreshInstalledApps,
                            onRequestAccessibility = { PermissionStatusHelper.openAccessibilitySettings(context) },
                            onRequestOverlay = { PermissionStatusHelper.openOverlaySettings(context) },
                            onRequestUsageStats = { PermissionStatusHelper.openUsageAccessSettings(context) },
                            onRequestNotifications = requestNotifications,
                            onSetBlockYouTubeShorts = viewModel::setBlockYouTubeShorts,
                            onSetLockDuringBreaks = viewModel::setLockDuringBreaks,
                            onSetAutoStartNext = viewModel::setAutoStartNextPhase,
                            onSetSoundChime = viewModel::setSoundChimeEnabled,
                            onSetHaptic = viewModel::setHapticEnabled,
                            onSetDailyLimit = viewModel::setAppDailyLimit,
                            onRemoveDailyLimit = viewModel::removeAppDailyLimit,
                            onPreviewShield = openShieldPreview,
                        )

                        ChronoDestination.LEADERBOARD -> LeaderboardRoute(
                            userId = userId,
                            preferredDisplayName = userDisplayName,
                            hasLocalCustomName = settings.profileDisplayName.isNotBlank(),
                            analytics = analytics,
                            sessions = sessions,
                            isCloudBackedUp = isCloudSynced,
                            isDarkMode = settings.darkTheme,
                            onToggleDarkMode = viewModel::setDarkTheme,
                            openProfileTrigger = openProfileTrigger,
                            onConsumeOpenProfile = { openProfileTrigger = false },
                            onProfileNameChanged = viewModel::setProfileDisplayName,
                        )

                        ChronoDestination.LOG -> LogScreen(
                            analytics = analytics,
                            sessions = sessions,
                            settings = settings,
                            onUpdateDailyGoal = viewModel::setDailyGoalMinutes,
                            isCloudBackedUp = isCloudSynced,
                        )
                    }
                }
            }
        }
    }
}
