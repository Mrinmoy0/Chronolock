package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.components.rememberAppIconBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.BlockedAppEntity
import com.example.data.model.AppCategory
import com.example.data.prefs.UserSettings
import com.example.service.BlockerPermissionStatus
import com.example.ui.components.DailyAppLimitsCard
import com.example.ui.components.LiveAmbientBackdrop
import com.example.ui.components.LivePulseDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SwissCard
import com.example.ui.theme.subjectColorFromIndex

@Composable
fun BlockerScreen(
    apps: List<BlockedAppEntity>,
    searchQuery: String,
    selectedCategory: AppCategory?,
    onlyBlocked: Boolean,
    settings: UserSettings,
    permissionStatus: BlockerPermissionStatus,
    isLockActive: Boolean,
    getAppIcon: (String) -> Drawable?,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (AppCategory?, Boolean) -> Unit,
    onToggleApp: (BlockedAppEntity, Boolean) -> Unit,
    onBlockAllSocial: () -> Unit,
    onRefreshApps: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestUsageStats: () -> Unit,
    onRequestNotifications: () -> Unit,
    onSetBlockYouTubeShorts: (Boolean) -> Unit,
    onSetLockDuringBreaks: (Boolean) -> Unit,
    onSetAutoStartNext: (Boolean) -> Unit,
    onSetSoundChime: (Boolean) -> Unit,
    onSetHaptic: (Boolean) -> Unit,
    onPreviewShield: () -> Unit,
    modifier: Modifier = Modifier,
    todayUsageMinutes: Map<String, Int> = emptyMap(),
    onRequestOverlay: () -> Unit = {},
    onSetDailyLimit: (String, Int) -> Unit = { _, _ -> },
    onRemoveDailyLimit: (String) -> Unit = {},
) {
    val filteredApps = remember(apps, searchQuery, selectedCategory, onlyBlocked) {
        apps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.displayName.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == null || app.category == selectedCategory
            val matchesBlocked = !onlyBlocked || app.isBlocked
            matchesQuery && matchesCategory && matchesBlocked
        }.sortedWith(
            compareByDescending<BlockedAppEntity> { it.isInstalled }
                .thenByDescending { it.isBlocked }
                .thenBy { it.displayName }
        )
    }

    val blockedCount = remember(apps) { apps.count { it.isBlocked } }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LiveAmbientBackdrop(intensity = 0.8f, modifier = Modifier.fillMaxSize())
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Blocked Apps",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "$blockedCount apps will pause while you study",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefreshApps,
                            modifier = Modifier.testTag("refresh_apps_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh app list",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onPreviewShield,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("blocker_preview_shield_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview")
                        }
                    }
                }
            }

            if (isLockActive) {
                item {
                    SwissCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            LivePulseDot(
                                color = MaterialTheme.colorScheme.primary,
                                isActive = true,
                                size = 7.dp,
                            )
                            Text(
                                text = "Focus time is active. You can change your blocked apps after the timer finishes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Quick setup",
                    trailing = if (permissionStatus.fullyArmed) "All set" else "${permissionStatus.grantedCount}/${permissionStatus.totalRequiredCount} active",
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                SwissCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        PermissionRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "App Blocker",
                            subtitle = "Pauses chosen apps automatically while you study",
                            granted = permissionStatus.accessibilityEnabled,
                            accentColor = MaterialTheme.colorScheme.primary,
                            actionLabel = if (permissionStatus.accessibilityEnabled) "On" else "Turn On",
                            testTag = "perm_accessibility_button",
                            onClick = onRequestAccessibility,
                        )
                        PermissionRow(
                            icon = Icons.Rounded.Layers,
                            title = "Display Over Other Apps",
                            subtitle = "Opens the block & ₹5 fine screen over blocked apps",
                            granted = permissionStatus.overlayGranted,
                            accentColor = MaterialTheme.colorScheme.error,
                            actionLabel = if (permissionStatus.overlayGranted) "On" else "Allow",
                            testTag = "perm_overlay_button",
                            onClick = onRequestOverlay,
                        )
                        PermissionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Timer Alerts",
                            subtitle = "Shows your countdown and gentle finish reminders",
                            granted = permissionStatus.notificationsGranted,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            actionLabel = if (permissionStatus.notificationsGranted) "On" else "Allow",
                            testTag = "perm_notifications_button",
                            onClick = onRequestNotifications,
                        )
                        PermissionRow(
                            icon = Icons.Rounded.BarChart,
                            title = "Usage Access",
                            subtitle = "Tracks daily app caps and backs up app blocking",
                            granted = permissionStatus.usageStatsGranted,
                            accentColor = subjectColorFromIndex(3),
                            actionLabel = if (permissionStatus.usageStatsGranted) "On" else "Allow",
                            testTag = "perm_usage_button",
                            onClick = onRequestUsageStats,
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Preferences", modifier = Modifier.padding(top = 4.dp))
            }

            item {
                SwissCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        RuleToggleRow(
                            title = "Block YouTube Shorts",
                            subtitle = "Keeps learning videos open while pausing Shorts",
                            checked = settings.blockYouTubeShorts,
                            onCheckedChange = onSetBlockYouTubeShorts,
                            testTag = "rule_block_youtube_shorts_switch",
                        )
                        RuleToggleRow(
                            title = "Stay blocked on short breaks",
                            subtitle = "Helps you return to studying on time",
                            checked = settings.lockDuringBreaks,
                            onCheckedChange = onSetLockDuringBreaks,
                            testTag = "rule_lock_breaks_switch",
                        )
                        RuleToggleRow(
                            title = "Auto-start breaks",
                            subtitle = "Smoothly starts your rest when study ends",
                            checked = settings.autoStartNextPhase,
                            onCheckedChange = onSetAutoStartNext,
                            testTag = "rule_auto_chain_switch",
                        )
                        RuleToggleRow(
                            title = "Gentle finish sound",
                            subtitle = "Plays a short chime when a timer completes",
                            checked = settings.soundChimeEnabled,
                            onCheckedChange = onSetSoundChime,
                            testTag = "rule_chime_switch",
                        )
                        RuleToggleRow(
                            title = "Vibration feedback",
                            subtitle = "Light tap when starting or finishing",
                            checked = settings.hapticEnabled,
                            onCheckedChange = onSetHaptic,
                            testTag = "rule_haptic_switch",
                        )
                    }
                }
            }

            item {
                DailyAppLimitsCard(
                    apps = apps,
                    limits = settings.appDailyLimits,
                    todayUsageMinutes = todayUsageMinutes,
                    usageStatsGranted = permissionStatus.usageStatsGranted,
                    onRequestUsageStats = onRequestUsageStats,
                    onSetDailyLimit = onSetDailyLimit,
                    onRemoveDailyLimit = onRemoveDailyLimit,
                )
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    SectionHeader(
                        title = "Choose apps (${filteredApps.size})",
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onBlockAllSocial,
                        enabled = !isLockActive,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("block_all_social_button"),
                    ) {
                        Text("Pause all social", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search apps...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_search_input"),
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    FilterPill(
                        label = "All",
                        selected = selectedCategory == null && !onlyBlocked,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onCategorySelect(null, false) },
                    )
                    FilterPill(
                        label = "Blocked ($blockedCount)",
                        selected = onlyBlocked,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { onCategorySelect(null, true) },
                    )
                    AppCategory.entries.forEachIndexed { idx, category ->
                        FilterPill(
                            label = category.label,
                            selected = selectedCategory == category && !onlyBlocked,
                            accent = subjectColorFromIndex(idx + 1),
                            onClick = { onCategorySelect(category, false) },
                        )
                    }
                }
            }

            if (filteredApps.isEmpty()) {
                item {
                    SwissCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "No apps match your search",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { appItem ->
                    AppBlockRow(
                        app = appItem,
                        lockedOut = isLockActive && appItem.isBlocked,
                        onToggle = { checked -> onToggleApp(appItem, checked) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    accentColor: Color,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (granted) MaterialTheme.colorScheme.secondaryContainer
                    else accentColor.copy(alpha = 0.14f)
                ),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.secondary else accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        if (granted) {
            StatusPill(text = actionLabel, color = MaterialTheme.colorScheme.secondary)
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
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) accent
        else accent.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent else accent.copy(alpha = 0.24f),
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) Color.White else accent,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun AppBlockRow(
    app: BlockedAppEntity,
    lockedOut: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconBitmap = rememberAppIconBitmap(app.packageName)
    val appAccent = remember(app.packageName) {
        subjectColorFromIndex(app.packageName.hashCode())
    }

    SwissCard(
        containerColor = if (app.isBlocked) {
            appAccent.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        borderColor = if (app.isBlocked) {
            appAccent.copy(alpha = 0.34f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "${app.displayName} icon",
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(appAccent.copy(alpha = if (app.isBlocked) 0.92f else 0.18f)),
                ) {
                    Text(
                        text = app.displayName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (app.isBlocked) Color.White else appAccent,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(app.category.label)
                        if (!app.isInstalled) append(" · Ready when installed")
                        if (app.blockedCountTotal > 0) append(" · Paused ${app.blockedCountTotal}×")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Switch(
                checked = app.isBlocked,
                enabled = !lockedOut,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("toggle_app_${app.packageName}"),
            )
        }
    }
}
