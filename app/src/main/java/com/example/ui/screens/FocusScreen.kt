package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DEFAULT_PRESETS
import com.example.data.model.PomodoroPreset
import com.example.data.model.TimerPhase
import com.example.data.prefs.UserSettings
import com.example.data.remote.LeaderboardFormatters
import com.example.domain.TimerState
import com.example.service.BlockerPermissionStatus
import com.example.ui.components.ChronometerDial
import com.example.ui.components.CustomDurationDialog
import com.example.ui.components.EmergencyExitDialog
import com.example.ui.components.ExamCountdownCard
import com.example.ui.components.LeaderboardAvatar
import com.example.ui.components.LiveAmbientBackdrop
import com.example.ui.components.LiveAuroraProgressBar
import com.example.ui.components.LiveClockPill
import com.example.ui.components.LiveFocusWave
import com.example.ui.components.StatusPill
import com.example.ui.components.SwissCard
import com.example.ui.components.TemplatePickerSheet
import com.example.ui.theme.DesignTemplate
import com.example.ui.theme.subjectColorFromIndex

@Composable
fun FocusScreen(
    timerState: TimerState,
    userName: String,
    userColorIndex: Int,
    settings: UserSettings,
    permissionStatus: BlockerPermissionStatus,
    todayMinutes: Int,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onSetCustomDurations: (Int, Int, Int) -> Unit,
    onStartFocus: () -> Unit,
    onStartBreak: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onSkipBreak: () -> Unit,
    onEmergencyAbort: (Boolean) -> Unit,
    onDismissBanner: () -> Unit,
    onOpenBlockerTab: () -> Unit,
    onOpenProfile: () -> Unit,
    onSelectTemplate: (DesignTemplate) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onSaveExamPlan: (title: String, dateEpochMs: Long, totalHours: Int, applyAsDailyGoal: Boolean) -> Unit = { _, _, _, _ -> },
    onClearExamPlan: () -> Unit = {},
) {
    var showEmergencyDialog by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    val activeTemplate = DesignTemplate.fromId(settings.designTemplateId)

    val animatedDailyProgress by animateFloatAsState(
        targetValue = (todayMinutes.toFloat() / settings.dailyGoalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "daily_goal_progress",
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LiveAmbientBackdrop(
            intensity = if (timerState.isRunning) 1.2f else 0.95f,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            // Live Clock + Template Picker Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                LiveClockPill(isFocusActive = timerState.isRunning && timerState.phase == TimerPhase.FOCUS)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (settings.darkTheme) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.90f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (settings.darkTheme) MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onToggleDarkMode(!settings.darkTheme) }
                            .testTag("home_dark_mode_toggle"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = if (settings.darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = if (settings.darkTheme) "Switch to white mode" else "Switch to dark mode",
                                tint = if (settings.darkTheme) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (settings.darkTheme) "Dark" else "Light",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (settings.darkTheme) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showTemplateSheet = true }
                            .testTag("template_picker_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Choose design template",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = activeTemplate.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Friendly Greeting Header + Animated Daily Target Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (userName.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfile)
                                .testTag("home_user_name_pill"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            ) {
                                LeaderboardAvatar(
                                    initials = LeaderboardFormatters.computeInitials(userName),
                                    colorIndex = userColorIndex,
                                    size = 24.dp,
                                )
                                Text(
                                    text = "Hi, $userName",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    AnimatedContent(
                        targetState = when {
                            timerState.isRunning && timerState.phase == TimerPhase.FOCUS -> "Stay focused"
                            timerState.phase == TimerPhase.SHORT_BREAK || timerState.phase == TimerPhase.LONG_BREAK -> "Time for a break"
                            else -> "Ready to study"
                        },
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                        },
                        label = "greeting_text",
                    ) { heading ->
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "$todayMinutes of ${settings.dailyGoalMinutes} min today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiveAuroraProgressBar(
                            progress = animatedDailyProgress,
                            height = 7.dp,
                            shimmerActive = todayMinutes > 0 || timerState.isRunning,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ExamCountdownCard(
                settings = settings,
                onSaveExamPlan = onSaveExamPlan,
                onClearExamPlan = onClearExamPlan,
            )

            // Friendly Status / Completion Message
            AnimatedVisibility(
                visible = timerState.lastCompletedSummary != null || timerState.statusBanner != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val message = timerState.lastCompletedSummary ?: timerState.statusBanner.orEmpty()
                val isPositive = timerState.lastCompletedSummary != null
                SwissCard(
                    containerColor = if (isPositive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    borderColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Icon(
                            imageVector = if (isPositive) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (isPositive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Soft Breathing Timer Ring
            ChronometerDial(
                state = timerState,
                modifier = Modifier.fillMaxWidth(0.84f),
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Quick Duration Selector Pill Row (only when idle)
            if (timerState.phase == TimerPhase.IDLE) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    DEFAULT_PRESETS.forEach { preset ->
                        val selected = timerState.focusMinutes == preset.focusMinutes &&
                            timerState.shortBreakMinutes == preset.shortBreakMinutes
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onSelectPreset(preset) }
                                .testTag("preset_${preset.id}"),
                        ) {
                            Text(
                                text = "${preset.focusMinutes} min",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }

                    val isCustomActive = DEFAULT_PRESETS.none {
                        it.focusMinutes == timerState.focusMinutes && it.shortBreakMinutes == timerState.shortBreakMinutes
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (isCustomActive) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCustomActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showCustomDialog = true }
                            .testTag("preset_custom"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Custom duration",
                                tint = if (isCustomActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isCustomActive) "${timerState.focusMinutes}m Custom" else "Custom",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isCustomActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Fully Restricted Lock Banner (always enforced)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Full Restriction · No pause · ₹20 fine to stop early",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Big Friendly Primary Action Button
            PrimaryTimerControls(
                timerState = timerState,
                onStartFocus = onStartFocus,
                onStartBreak = { onStartBreak(timerState.phase == TimerPhase.LONG_BREAK) },
                onTogglePause = onTogglePause,
                onSkipBreak = onSkipBreak,
                onRequestEmergencyExit = { showEmergencyDialog = true },
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Vibrant Tinted Blocked Apps Status Card
            SwissCard(
                containerColor = if (permissionStatus.accessibilityEnabled) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                },
                borderColor = if (permissionStatus.accessibilityEnabled) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                },
                onClick = onOpenBlockerTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (timerState.isAppLockActive) "active_shield_card" else "setup_blocker_prompt_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (permissionStatus.accessibilityEnabled) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (permissionStatus.accessibilityEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (timerState.isAppLockActive) {
                                "${timerState.blockedAppsCount} apps paused right now"
                            } else {
                                "${timerState.blockedAppsCount} distracting apps ready to pause"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = when {
                                timerState.isAppLockActive && timerState.blockedAttemptsThisSession > 0 ->
                                    "${timerState.blockedAttemptsThisSession} opens gently blocked"
                                permissionStatus.accessibilityEnabled -> "App blocker is turned on and ready"
                                else -> "Tap to turn on app blocking"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (timerState.isRunning && timerState.phase == TimerPhase.FOCUS) {
                        LiveFocusWave(
                            color = MaterialTheme.colorScheme.primary,
                            isActive = true,
                        )
                    } else if (permissionStatus.accessibilityEnabled) {
                        StatusPill(
                            text = "On",
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Manage blocked apps",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showEmergencyDialog) {
        EmergencyExitDialog(
            strictness = timerState.strictness,
            earlyStopFineRs = com.example.data.prefs.SettingsRepository.FINE_EARLY_STOP_RS,
            rewardPassesAvailable = settings.rewardPassesAvailable,
            onDismiss = { showEmergencyDialog = false },
            onConfirmAbort = { useFreePass ->
                showEmergencyDialog = false
                onEmergencyAbort(useFreePass)
            },
        )
    }

    if (showCustomDialog) {
        CustomDurationDialog(
            initialFocus = timerState.focusMinutes,
            initialShortBreak = timerState.shortBreakMinutes,
            initialLongBreak = timerState.longBreakMinutes,
            onDismiss = { showCustomDialog = false },
            onSave = onSetCustomDurations,
        )
    }

    if (showTemplateSheet) {
        TemplatePickerSheet(
            activeTemplate = activeTemplate,
            isDarkMode = settings.darkTheme,
            onToggleDarkMode = onToggleDarkMode,
            onSelectTemplate = onSelectTemplate,
            onDismiss = { showTemplateSheet = false },
        )
    }
}

@Composable
private fun PrimaryTimerControls(
    timerState: TimerState,
    onStartFocus: () -> Unit,
    onStartBreak: () -> Unit,
    onTogglePause: () -> Unit,
    onSkipBreak: () -> Unit,
    onRequestEmergencyExit: () -> Unit,
) {
    AnimatedContent(
        targetState = timerState.phase,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 4 })
        },
        label = "primary_controls_phase",
    ) { phase ->
        when (phase) {
            TimerPhase.IDLE -> {
            val shape = RoundedCornerShape(16.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            )
                        )
                    )
                    .clickable(onClick = onStartFocus)
                    .testTag("start_focus_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_start_session),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
        }

        TimerPhase.FOCUS -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (timerState.canPause) {
                    Button(
                        onClick = onTogglePause,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("pause_resume_button"),
                    ) {
                        Icon(
                            imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (timerState.isRunning) "Pause" else "Resume")
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Focus mode active",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Apps paused",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRequestEmergencyExit,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("emergency_exit_button"),
                ) {
                    Text(stringResource(R.string.action_emergency_exit))
                }
            }
        }

        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!timerState.isRunning) {
                    Button(
                        onClick = onStartBreak,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("start_break_button"),
                    ) {
                        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_start_break))
                    }
                } else {
                    OutlinedButton(
                        onClick = onSkipBreak,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("skip_break_button"),
                    ) {
                        Icon(imageVector = Icons.Rounded.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back to study")
                    }
                }
            }
        }
        }
    }
}
