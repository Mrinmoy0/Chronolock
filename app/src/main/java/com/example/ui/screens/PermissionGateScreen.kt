package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.service.BlockerPermissionStatus
import com.example.ui.components.LiveAmbientBackdrop
import com.example.ui.components.LivePulseDot
import com.example.ui.components.StatusPill
import com.example.ui.components.SwissCard
import com.example.ui.theme.subjectColorFromIndex

/**
 * Mandatory permission setup gate shown right after Google Sign-In and whenever any required
 * permission is disabled. Ensures App Blocker, Display Over Other Apps, Usage Access, and
 * Notifications are all granted before entering the app or starting a focus timer.
 */
@Composable
fun PermissionGateScreen(
    permissionStatus: BlockerPermissionStatus,
    userName: String,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestUsageStats: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = permissionStatus.grantedCount.toFloat() / permissionStatus.totalRequiredCount.toFloat(),
        animationSpec = tween(durationMillis = 360),
        label = "perm_gate_progress",
    )

    val nextAction: () -> Unit = when {
        !permissionStatus.accessibilityEnabled -> onRequestAccessibility
        !permissionStatus.overlayGranted -> onRequestOverlay
        !permissionStatus.usageStatsGranted -> onRequestUsageStats
        !permissionStatus.notificationsGranted -> onRequestNotifications
        else -> onRefreshStatus
    }

    val nextActionLabel = when {
        !permissionStatus.accessibilityEnabled -> "Turn On App Blocker"
        !permissionStatus.overlayGranted -> "Allow Display Over Apps"
        !permissionStatus.usageStatsGranted -> "Allow Usage Access"
        !permissionStatus.notificationsGranted -> "Allow Notifications"
        else -> "Continue to ChronoLock"
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LiveAmbientBackdrop(intensity = 1.0f, modifier = Modifier.fillMaxSize())

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    LivePulseDot(
                        color = MaterialTheme.colorScheme.primary,
                        isActive = true,
                        size = 7.dp,
                    )
                    Text(
                        text = "Required Permissions · ${permissionStatus.grantedCount}/${permissionStatus.totalRequiredCount}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (userName.isNotBlank()) "Hi $userName, allow permissions first" else "Allow permissions to start",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Turn on all 4 permissions below so ChronoLock can block distracting apps and open the lock & fine screen automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
            )

            GatePermissionCard(
                stepNumber = 1,
                icon = Icons.Rounded.AccessibilityNew,
                title = "App Blocker (Accessibility)",
                subtitle = "Detects the moment you open a blocked app during focus time.",
                granted = permissionStatus.accessibilityEnabled,
                accentColor = MaterialTheme.colorScheme.primary,
                testTag = "gate_perm_accessibility_button",
                onClick = onRequestAccessibility,
            )

            GatePermissionCard(
                stepNumber = 2,
                icon = Icons.Rounded.Layers,
                title = "Display Over Other Apps",
                subtitle = "Required to pop the full-screen lock & ₹5 fine window over blocked apps.",
                granted = permissionStatus.overlayGranted,
                accentColor = MaterialTheme.colorScheme.error,
                testTag = "gate_perm_overlay_button",
                onClick = onRequestOverlay,
            )

            GatePermissionCard(
                stepNumber = 3,
                icon = Icons.Rounded.BarChart,
                title = "Usage Access",
                subtitle = "Tracks daily app caps and backs up the blocker while your timer runs.",
                granted = permissionStatus.usageStatsGranted,
                accentColor = subjectColorFromIndex(3),
                testTag = "gate_perm_usage_button",
                onClick = onRequestUsageStats,
            )

            GatePermissionCard(
                stepNumber = 4,
                icon = Icons.Rounded.NotificationsActive,
                title = "Notifications",
                subtitle = "Keeps your study countdown running reliably and alerts when done.",
                granted = permissionStatus.notificationsGranted,
                accentColor = MaterialTheme.colorScheme.tertiary,
                testTag = "gate_perm_notifications_button",
                onClick = onRequestNotifications,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = nextAction,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("gate_next_permission_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = nextActionLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            OutlinedButton(
                onClick = onRefreshStatus,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("gate_refresh_permissions_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Check Permissions Again")
            }
        }
    }
}

@Composable
private fun GatePermissionCard(
    stepNumber: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    SwissCard(
        containerColor = if (granted) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        borderColor = if (granted) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
        } else {
            accentColor.copy(alpha = 0.25f)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (granted) MaterialTheme.colorScheme.secondary else accentColor),
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "$stepNumber. $title",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (granted) {
                StatusPill(
                    text = "On",
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                Button(
                    onClick = onClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(testTag),
                ) {
                    Text(
                        text = "Turn On",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
