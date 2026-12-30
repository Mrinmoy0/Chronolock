package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.service.AppUsageHelper
import com.example.service.PermissionStatusHelper
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.subjectColorFromIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Displays Today (all-day) and 7-day per-app screen time inside the Profile sheet.
 */
@Composable
fun ProfileAppUsageSection(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var report by remember { mutableStateOf<AppUsageHelper.ProfileAppUsageReport?>(null) }
    var showSevenDays by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick) {
        report = withContext(Dispatchers.IO) {
            AppUsageHelper.getProfileUsageReport(context)
        }
    }

    SwissCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_apps_usage_section"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(subjectColorFromIndex(3).copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = subjectColorFromIndex(3),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apps Usage",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val loaded = report
                    val subtitle = when {
                        loaded == null -> "Loading screen time..."
                        !loaded.usageAccessGranted -> "Usage access required"
                        showSevenDays -> "${formatUsageDuration(loaded.weekTotalMinutes)} total · avg ${formatUsageDuration((loaded.weekTotalMinutes / 7).coerceAtLeast(0))}/day"
                        else -> "${formatUsageDuration(loaded.todayTotalMinutes)} used today"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Today (All Day) | 7 Days Toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
            ) {
                UsageRangePill(
                    label = "All Day (Today)",
                    selected = !showSevenDays,
                    onClick = {
                        showSevenDays = false
                        showAllApps = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_usage_tab_today"),
                )
                UsageRangePill(
                    label = "7 Days",
                    selected = showSevenDays,
                    onClick = {
                        showSevenDays = true
                        showAllApps = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_usage_tab_week"),
                )
            }

            val loaded = report
            when {
                loaded == null -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }

                !loaded.usageAccessGranted -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Allow Usage Access to see your daily and 7-day app usage breakdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { PermissionStatusHelper.openUsageAccessSettings(context) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("Allow Usage Access")
                        }
                    }
                }

                else -> {
                    val entries = if (showSevenDays) loaded.weekApps else loaded.todayApps
                    if (entries.isEmpty()) {
                        Text(
                            text = if (showSevenDays) {
                                "No app usage recorded in the last 7 days yet."
                            } else {
                                "No app usage recorded today yet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        val maxMinutes = entries.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
                        val visibleEntries = if (showAllApps || entries.size <= 5) entries else entries.take(5)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            visibleEntries.forEachIndexed { idx, entry ->
                                AppUsageBreakdownRow(
                                    entry = entry,
                                    maxMinutes = maxMinutes,
                                    accent = subjectColorFromIndex(idx),
                                )
                            }
                        }

                        if (entries.size > 5) {
                            TextButton(
                                onClick = { showAllApps = !showAllApps },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("profile_usage_expand_button"),
                            ) {
                                Icon(
                                    imageVector = if (showAllApps) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    if (showAllApps) "Show top 5 apps" else "Show all ${entries.size} apps",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageRangePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AppUsageBreakdownRow(
    entry: AppUsageHelper.AppUsageEntry,
    maxMinutes: Int,
    accent: Color,
) {
    val iconBitmap = rememberAppIconBitmap(entry.packageName)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = "${entry.appName} icon",
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp)),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Text(
                    text = entry.appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = entry.appName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatUsageDuration(entry.totalMinutes),
                    style = ClockNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            LinearProgressIndicator(
                progress = { (entry.totalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.05f, 1f) },
                color = accent,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
            )
        }
    }
}

private fun formatUsageDuration(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
