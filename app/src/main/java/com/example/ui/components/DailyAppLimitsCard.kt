package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.db.BlockedAppEntity

private val LIMIT_MINUTE_OPTIONS = listOf(10, 15, 20, 30, 45, 60, 90, 120)

@Composable
fun DailyAppLimitsCard(
    apps: List<BlockedAppEntity>,
    limits: Map<String, Int>,
    todayUsageMinutes: Map<String, Int>,
    usageStatsGranted: Boolean,
    onRequestUsageStats: () -> Unit,
    onSetDailyLimit: (packageName: String, limitMinutes: Int) -> Unit,
    onRemoveDailyLimit: (packageName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPickerDialog by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<Pair<BlockedAppEntity, Int>?>(null) }

    val appsByPkg = remember(apps) { apps.associateBy { it.packageName } }
    val activeEntries = remember(limits, appsByPkg) {
        limits.entries.map { (pkg, cap) ->
            val entity = appsByPkg[pkg] ?: BlockedAppEntity(
                packageName = pkg,
                displayName = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                categoryName = "OTHER",
                isBlocked = false,
                isInstalled = false,
            )
            entity to cap
        }.sortedBy { it.first.displayName }
    }

    SwissCard(modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily app limits",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Warns gently & pauses after cap",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { showPickerDialog = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_daily_limit_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (!usageStatsGranted) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Allow Usage Check to track daily app minutes accurately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = onRequestUsageStats,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }

            if (activeEntries.isEmpty()) {
                Text(
                    text = "No daily caps set yet. Tap Add to set a soft daily cap on apps like YouTube or Chrome.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                activeEntries.forEach { (app, capMin) ->
                    val usedMin = todayUsageMinutes[app.packageName] ?: 0
                    val ratio = (usedMin.toFloat() / capMin.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val overLimit = usageStatsGranted && usedMin >= capMin
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (overLimit) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        onClick = { editingApp = app to capMin },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_limit_row_${app.packageName}"),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (usageStatsGranted) {
                                            "$usedMin / $capMin min today" + if (overLimit) " · Paused" else ""
                                        } else {
                                            "$capMin min/day cap"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (overLimit) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveDailyLimit(app.packageName) },
                                    modifier = Modifier.testTag("remove_limit_${app.packageName}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove limit for ${app.displayName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (usageStatsGranted) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = when {
                                        overLimit -> MaterialTheme.colorScheme.error
                                        ratio >= 0.8f -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.secondary
                                    },
                                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPickerDialog) {
        AppLimitPickerDialog(
            apps = apps,
            initialApp = null,
            initialMinutes = 30,
            onDismiss = { showPickerDialog = false },
            onSave = { pkg, mins ->
                showPickerDialog = false
                onSetDailyLimit(pkg, mins)
            },
        )
    }

    editingApp?.let { (app, currentMin) ->
        AppLimitPickerDialog(
            apps = apps,
            initialApp = app,
            initialMinutes = currentMin,
            onDismiss = { editingApp = null },
            onSave = { pkg, mins ->
                editingApp = null
                onSetDailyLimit(pkg, mins)
            },
        )
    }
}

@Composable
private fun AppLimitPickerDialog(
    apps: List<BlockedAppEntity>,
    initialApp: BlockedAppEntity?,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (packageName: String, limitMinutes: Int) -> Unit,
) {
    var selectedApp by remember { mutableStateOf(initialApp) }
    var selectedMinutes by remember { mutableIntStateOf(initialMinutes) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(apps, search) {
        apps.filter {
            search.isBlank() || it.displayName.contains(search, ignoreCase = true)
        }.sortedWith(compareByDescending<BlockedAppEntity> { it.isInstalled }.thenBy { it.displayName })
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = if (selectedApp == null) "Pick an app" else "Daily cap · ${selectedApp?.displayName}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (selectedApp == null) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search apps...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                onClick = { selectedApp = item },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = item.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LIMIT_MINUTE_OPTIONS.chunked(4).forEach { rowOptions ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowOptions.forEach { mins ->
                                val selected = mins == selectedMinutes
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { selectedMinutes = mins },
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = "${mins}m",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    if (selectedApp != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = { onSave(selectedApp!!.packageName, selectedMinutes) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("save_daily_limit_button"),
                        ) {
                            Text("Save Limit")
                        }
                    }
                }
            }
        }
    }
}
