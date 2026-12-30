package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.db.StudySessionEntity
import com.example.data.remote.LeaderboardFormatters
import com.example.data.remote.LeaderboardMetric
import com.example.data.remote.LeaderboardRepository
import com.example.data.remote.LocalLeaderboardStats
import com.example.data.remote.StudyGroupsRepository
import com.example.data.remote.UiState
import com.example.ui.FocusAnalytics
import com.example.ui.LeaderboardSnapshot
import com.example.ui.LeaderboardViewModel
import com.example.ui.StudyGroupsViewModel
import com.example.ui.auth.signOutFromLeaderboard
import com.example.ui.components.LeaderboardPodium
import com.example.ui.components.LeaderboardRowCard
import com.example.ui.components.LeaderboardSettingsSheet
import com.example.ui.components.LiveAmbientBackdrop
import com.example.ui.components.LivePulseDot
import com.example.ui.components.StudyGroupsSection
import com.example.ui.components.SwissCard
import com.example.ui.theme.ClockNumberStyle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun LeaderboardRoute(
    userId: String,
    preferredDisplayName: String,
    analytics: FocusAnalytics,
    sessions: List<StudySessionEntity>,
    isCloudBackedUp: Boolean,
    modifier: Modifier = Modifier,
    hasLocalCustomName: Boolean = false,
    isDarkMode: Boolean = true,
    onToggleDarkMode: (Boolean) -> Unit = {},
    openProfileTrigger: Boolean = false,
    onConsumeOpenProfile: () -> Unit = {},
    onProfileNameChanged: (String) -> Unit = {},
) {
    val auth = remember { Firebase.auth }
    val localStats = remember(analytics) {
        LocalLeaderboardStats(
            totalFocusMinutes = analytics.totalCompletedMinutes,
            weekFocusMinutes = analytics.weekMinutes,
            todayFocusMinutes = analytics.todayMinutes,
            completedSessions = analytics.completedCount,
            currentStreakDays = analytics.currentStreakDays,
            punctualityScore = analytics.punctualityScorePercent,
            distractionsBlocked = analytics.totalDistractionsBlocked,
            totalFineRs = analytics.totalFineRs,
        )
    }

    val safeDefaultName = remember(preferredDisplayName) {
        LeaderboardFormatters.sanitizeDisplayName(preferredDisplayName)
    }

    key(userId) {
        val viewModel: LeaderboardViewModel = viewModel(
            key = userId,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    LeaderboardViewModel(
                        repository = LeaderboardRepository(db, auth),
                        currentUserId = userId,
                        defaultDisplayName = safeDefaultName,
                    )
                }
            },
        )
        val groupsViewModel: StudyGroupsViewModel = viewModel(
            key = "groups_$userId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    StudyGroupsViewModel(
                        repository = StudyGroupsRepository(db, auth),
                        currentUserId = userId,
                    )
                }
            },
        )
        LeaderboardAuthenticatedView(
            userId = userId,
            viewModel = viewModel,
            groupsViewModel = groupsViewModel,
            preferredDisplayName = safeDefaultName,
            hasLocalCustomName = hasLocalCustomName,
            localStats = localStats,
            sessions = sessions,
            isCloudBackedUp = isCloudBackedUp,
            isDarkMode = isDarkMode,
            onToggleDarkMode = onToggleDarkMode,
            openProfileTrigger = openProfileTrigger,
            onConsumeOpenProfile = onConsumeOpenProfile,
            onProfileNameChanged = onProfileNameChanged,
            modifier = modifier,
        )
    }
}

@Composable
private fun LeaderboardAuthenticatedView(
    userId: String,
    viewModel: LeaderboardViewModel,
    groupsViewModel: StudyGroupsViewModel,
    preferredDisplayName: String,
    hasLocalCustomName: Boolean,
    localStats: LocalLeaderboardStats,
    sessions: List<StudySessionEntity>,
    isCloudBackedUp: Boolean,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    openProfileTrigger: Boolean,
    onConsumeOpenProfile: () -> Unit,
    onProfileNameChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val selectedMetric by viewModel.selectedMetric.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isErrorFeedback by viewModel.isErrorFeedback.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showGroupsTab by remember { mutableStateOf(false) }

    val myGroups by groupsViewModel.myGroups.collectAsStateWithLifecycle()
    val selectedGroupCode by groupsViewModel.selectedGroupCode.collectAsStateWithLifecycle()
    val selectedGroupMembers by groupsViewModel.selectedGroupMembers.collectAsStateWithLifecycle()
    val selectedGroupMetric by groupsViewModel.selectedMetric.collectAsStateWithLifecycle()
    val isGroupsBusy by groupsViewModel.isBusy.collectAsStateWithLifecycle()
    val groupsFeedback by groupsViewModel.feedback.collectAsStateWithLifecycle()
    val isGroupsError by groupsViewModel.isErrorFeedback.collectAsStateWithLifecycle()

    LaunchedEffect(openProfileTrigger) {
        if (openProfileTrigger) {
            showSettingsSheet = true
            onConsumeOpenProfile()
        }
    }

    androidx.activity.compose.BackHandler(enabled = showGroupsTab && selectedGroupCode != null) {
        groupsViewModel.selectGroup(null)
    }

    // Keep user's cloud stats synced when local study progress updates
    LaunchedEffect(localStats) {
        viewModel.syncIfChanged(localStats)
    }

    // Track current user display name/visibility for settings sheet
    val currentSnapshot = (uiState as? UiState.Success)?.data
    val myEntry = currentSnapshot?.myEntry
    val activeDisplayName = preferredDisplayName.takeIf { it.isNotBlank() }
        ?: myEntry?.displayName?.takeIf { it.isNotBlank() }
        ?: "Focused Learner"

    LaunchedEffect(localStats, activeDisplayName, myGroups) {
        if (myGroups.isNotEmpty()) {
            groupsViewModel.syncIfChanged(activeDisplayName, localStats)
        }
    }
    val avatarColorIndex = myEntry?.avatarColorIndex?.toInt()
        ?: LeaderboardFormatters.colorIndexForUid(userId)
    val isListed = myEntry?.listed ?: true

    // Hydrate local profile name from cloud if the user reinstalled and cloud already has a saved name
    LaunchedEffect(myEntry?.displayName, hasLocalCustomName) {
        val cloudName = myEntry?.displayName?.takeIf { it.isNotBlank() }
        if (cloudName != null && !hasLocalCustomName && cloudName != preferredDisplayName) {
            onProfileNameChanged(cloudName)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LiveAmbientBackdrop(intensity = 0.9f, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .fillMaxSize(),
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Leaderboard",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        LivePulseDot(
                            color = MaterialTheme.colorScheme.secondary,
                            isActive = true,
                            size = 6.dp,
                        )
                    }
                    Text(
                        text = currentSnapshot?.let { snap ->
                            "${snap.rankedEntries.size} ${if (snap.rankedEntries.size == 1) "student" else "students"} ranked live"
                        } ?: "Syncing live rankings...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.forceSync(localStats) },
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("leaderboard_sync_button"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync stats",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("leaderboard_profile_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Leaderboard profile settings",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Transient Feedback Banner
            AnimatedVisibility(visible = feedback != null, enter = fadeIn(), exit = fadeOut()) {
                SwissCard(
                    containerColor = if (isErrorFeedback) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    borderColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = if (isErrorFeedback) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isErrorFeedback) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = feedback.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isErrorFeedback) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = viewModel::clearFeedback) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss message",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Global vs Private Study Groups Segmented Toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 4.dp),
            ) {
                listOf(false to "Global Ranks", true to "Study Groups (${myGroups.size})").forEach { (isGroup, label) ->
                    val selected = showGroupsTab == isGroup
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showGroupsTab = isGroup }
                            .testTag(if (isGroup) "tab_study_groups" else "tab_global_ranks"),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            }

            if (showGroupsTab) {
                StudyGroupsSection(
                    currentUserId = userId,
                    groups = myGroups,
                    selectedGroupCode = selectedGroupCode,
                    selectedGroupMembers = selectedGroupMembers,
                    selectedMetric = selectedGroupMetric,
                    isBusy = isGroupsBusy,
                    feedback = groupsFeedback,
                    isErrorFeedback = isGroupsError,
                    onSelectGroup = groupsViewModel::selectGroup,
                    onSelectMetric = groupsViewModel::selectMetric,
                    onCreateGroup = { name -> groupsViewModel.createGroup(name, activeDisplayName, localStats) },
                    onJoinGroup = { code -> groupsViewModel.joinGroup(code, activeDisplayName, localStats) },
                    onLeaveOrDeleteGroup = groupsViewModel::leaveOrDeleteGroup,
                    onClearFeedback = groupsViewModel::clearFeedback,
                    modifier = Modifier.weight(1f),
                )
            } else {
            // Color-coded Metric Selector Pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                LeaderboardMetric.entries.forEach { metric ->
                    val selected = metric == selectedMetric
                    val metricAccent = when (metric) {
                        LeaderboardMetric.ALL_TIME -> MaterialTheme.colorScheme.primary
                        LeaderboardMetric.THIS_WEEK -> MaterialTheme.colorScheme.secondary
                        LeaderboardMetric.STREAK -> MaterialTheme.colorScheme.tertiary
                        LeaderboardMetric.FINE -> MaterialTheme.colorScheme.error
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (selected) metricAccent else metricAccent.copy(alpha = 0.10f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) metricAccent else metricAccent.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { viewModel.selectMetric(metric) }
                            .testTag("leaderboard_metric_${metric.name.lowercase()}"),
                    ) {
                        Text(
                            text = metric.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = if (selected) Color.White else metricAccent,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "leaderboard_state_transition",
                modifier = Modifier.weight(1f),
            ) { state ->
            when (state) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Loading live rankings...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(24.dp),
                    ) {
                        SwissCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "Couldn't load leaderboard",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { viewModel.forceSync(localStats) },
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("leaderboard_retry_button"),
                                ) {
                                    Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    LeaderboardSuccessList(
                        snapshot = state.data,
                        localStats = localStats,
                        displayName = activeDisplayName,
                        onOpenSettings = { showSettingsSheet = true },
                        onSyncNow = { viewModel.forceSync(localStats) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
            }
        }
    }

    if (showSettingsSheet) {
        LeaderboardSettingsSheet(
            displayName = activeDisplayName,
            avatarColorIndex = avatarColorIndex,
            isListed = isListed,
            hasEntry = myEntry != null,
            isDarkMode = isDarkMode,
            onToggleDarkMode = onToggleDarkMode,
            onSaveName = { newName ->
                onProfileNameChanged(newName)
                viewModel.updateDisplayName(newName, localStats)
            },
            onToggleListed = { listed -> viewModel.setVisibility(listed, localStats) },
            onSyncNow = { viewModel.forceSync(localStats) },
            onRemoveEntry = { viewModel.removeMyEntry() },
            onSignOut = {
                signOutFromLeaderboard(
                    credentialManager = credentialManager,
                    scope = scope,
                )
            },
            onDismiss = { showSettingsSheet = false },
        )
    }
}

@Composable
private fun LeaderboardSuccessList(
    snapshot: LeaderboardSnapshot,
    localStats: LocalLeaderboardStats,
    displayName: String,
    onOpenSettings: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val myEntry = snapshot.myEntry
    val isHidden = myEntry != null && !myEntry.listed

    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Vibrant Gradient Your Standing Banner Card
        item(key = "my_standing") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            )
                        )
                    )
                    .clickable(onClick = onOpenSettings)
                    .testTag("leaderboard_my_standing_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        if (isHidden) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Hidden from rankings",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                text = snapshot.myRank?.let { "#$it" } ?: "--",
                                style = ClockNumberStyle.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHidden) "Hidden from rankings" else "Your standing",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = "${LeaderboardFormatters.formatDuration(localStats.totalFocusMinutes.toLong())} · ${localStats.currentStreakDays}d streak · ₹${localStats.totalFineRs} fine",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = if (isHidden) "Private" else "Edit",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Top 3 Podium
        if (snapshot.rankedEntries.isNotEmpty()) {
            item(key = "podium") {
                LeaderboardPodium(
                    topEntries = snapshot.rankedEntries.take(3),
                    metric = snapshot.selectedMetric,
                )
            }
        }

        if (snapshot.rankedEntries.isEmpty()) {
            item(key = "empty_state") {
                SwissCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No public rankings yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Publish your study stats to appear on the live leaderboard and keep yourself accountable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onSyncNow,
                            shape = CircleShape,
                            modifier = Modifier.testTag("leaderboard_publish_empty_button"),
                        ) {
                            Text("Publish My Stats")
                        }
                    }
                }
            }
        } else {
            item(key = "list_header") {
                Text(
                    text = "All Rankings",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
            }

            items(
                items = snapshot.rankedEntries,
                key = { it.entry.userId.ifBlank { it.entry.id } },
            ) { rankedItem ->
                LeaderboardRowCard(
                    item = rankedItem,
                    metric = snapshot.selectedMetric,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}
