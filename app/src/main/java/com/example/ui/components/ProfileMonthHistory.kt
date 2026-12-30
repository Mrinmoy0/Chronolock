package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import com.example.domain.DayHistoryBucket
import com.example.domain.StudyHistoryBuilder
import com.example.domain.WeekHistoryBucket
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.subjectColorFromIndex
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Full 1-month (30-day) history grouped week by week.
 * Tapping a week expands to show each day; tapping a day expands to show individual
 * time-wise sessions with zero subject labels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileMonthHistorySheet(
    sessions: List<StudySessionEntity>,
    isCloudBackedUp: Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
                .testTag("month_history_sheet"),
        ) {
            ProfileMonthHistorySection(
                sessions = sessions,
                isCloudBackedUp = isCloudBackedUp,
            )
        }
    }
}

@Composable
fun ProfileMonthHistorySection(
    sessions: List<StudySessionEntity>,
    isCloudBackedUp: Boolean,
    modifier: Modifier = Modifier,
) {
    val weeks = remember(sessions) { StudyHistoryBuilder.buildMonthWeeks(sessions) }
    val monthTotalMinutes = remember(weeks) { weeks.sumOf { it.totalMinutes } }
    val maxWeekMinutes = remember(weeks) { weeks.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1 }
    var expandedWeekKey by remember { mutableStateOf<String?>(weeks.firstOrNull()?.weekKey) }
    var expandedDayKey by remember { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Column {
                    Text(
                        text = "1-Month History",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${formatDurationShort(monthTotalMinutes)} · Tap a week to expand days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isCloudBackedUp) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "Backed up to cloud",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        weeks.forEachIndexed { idx, week ->
            val isExpanded = expandedWeekKey == week.weekKey
            val accent = subjectColorFromIndex(idx)
            WeekHistoryAccordionCard(
                week = week,
                maxWeekMinutes = maxWeekMinutes,
                accent = accent,
                isExpanded = isExpanded,
                expandedDayKey = expandedDayKey,
                onToggleWeek = {
                    expandedWeekKey = if (isExpanded) null else week.weekKey
                    expandedDayKey = null
                },
                onToggleDay = { dayKey ->
                    expandedDayKey = if (expandedDayKey == dayKey) null else dayKey
                },
            )
        }
    }
}

@Composable
private fun WeekHistoryAccordionCard(
    week: WeekHistoryBucket,
    maxWeekMinutes: Int,
    accent: Color,
    isExpanded: Boolean,
    expandedDayKey: String?,
    onToggleWeek: () -> Unit,
    onToggleDay: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isExpanded) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) accent.copy(alpha = 0.38f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_history_${week.weekKey}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleWeek)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (week.totalMinutes > 0) accent else MaterialTheme.colorScheme.outlineVariant),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = week.weekLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = week.dateRangeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (week.totalMinutes.toFloat() / maxWeekMinutes.toFloat()).coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatDurationShort(week.totalMinutes),
                        style = ClockNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = if (week.totalMinutes > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${week.completedCount} done",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse week" else "Expand week",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                    week.days.forEach { day ->
                        DayExpandableRow(
                            day = day,
                            accent = accent,
                            isExpanded = expandedDayKey == day.dayKey,
                            onToggle = { onToggleDay(day.dayKey) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayExpandableRow(
    day: DayHistoryBucket,
    accent: Color,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val hasSessions = day.sessions.isNotEmpty()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (day.isToday) accent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_history_day_${day.dayKey}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasSessions, onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "${day.dayLabel} · ${day.dateLabel}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (day.isToday || hasSessions) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (hasSessions) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (day.completedMinutes > 0) formatDurationShort(day.completedMinutes)
                    else if (day.brokenCount > 0) "${day.brokenCount} early"
                    else "—",
                    style = ClockNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = if (day.completedMinutes > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasSessions) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Hide day sessions" else "Show day sessions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded && hasSessions,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                ) {
                    day.sessions.forEach { session ->
                        TimeWiseSessionLine(session = session)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeWiseSessionLine(session: StudySessionEntity) {
    val locale = LocalLocale.current.platformLocale
    val timeFmt = remember(locale) { SimpleDateFormat("h:mm a", locale) }
    val endMs = if (session.actualEndEpochMs > 0L) session.actualEndEpochMs else session.startEpochMs
    val startMs = if (session.startEpochMs > 0L) session.startEpochMs else endMs
    val isCompleted = session.status == SessionStatus.COMPLETED
    val statusColor = if (isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "${timeFmt.format(Date(startMs))} – ${timeFmt.format(Date(endMs))}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${session.completedMinutes}m",
            style = ClockNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = statusColor,
        )
        StatusPill(
            text = if (isCompleted) "Done" else "+₹20",
            color = statusColor,
        )
    }
}

private fun formatDurationShort(totalMinutes: Int): String {
    return if (totalMinutes >= 60) {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${totalMinutes}m"
    }
}
