package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.domain.StudyHistoryBuilder
import com.example.ui.DailyFocusBar
import com.example.ui.FocusAnalytics
import com.example.ui.components.AnimatedStatNumber
import com.example.ui.components.LiveAmbientBackdrop
import com.example.ui.components.LivePulseDot
import com.example.ui.components.ProfileMonthHistorySheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartFineRulesCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SwissCard
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.subjectColorFromIndex
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun LogScreen(
    analytics: FocusAnalytics,
    sessions: List<StudySessionEntity>,
    settings: UserSettings,
    onUpdateDailyGoal: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isCloudBackedUp: Boolean = false,
) {
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val todayBucket = remember(sessions, resumeTick) { StudyHistoryBuilder.buildToday(sessions) }
    var showMonthHistorySheet by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LiveAmbientBackdrop(intensity = 0.85f, modifier = Modifier.fillMaxSize())
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Your Progress",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${analytics.completedCount} finished · ${analytics.brokenCount} ended early",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Vibrant Gradient Fine Summary Card
            item {
                val startColor = when {
                    analytics.totalFineRs == 0 -> MaterialTheme.colorScheme.secondary
                    analytics.totalFineRs <= 20 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.error
                }
                val endColor = when {
                    analytics.totalFineRs == 0 -> MaterialTheme.colorScheme.primary
                    analytics.totalFineRs <= 20 -> subjectColorFromIndex(3)
                    else -> MaterialTheme.colorScheme.tertiary
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
                        .testTag("total_fine_card"),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(22.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LivePulseDot(color = Color.White, isActive = true, size = 6.dp)
                            Text(
                                text = "Total fine",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                        AnimatedStatNumber(
                            targetValue = analytics.totalFineRs,
                            prefix = "₹",
                            style = ClockNumberStyle.copy(fontSize = 48.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = if (analytics.totalFineRs == 0) {
                                "₹0 fine so far · Stopping early adds ₹${SettingsRepository.FINE_EARLY_STOP_RS}, 5-min app open adds ₹${SettingsRepository.FINE_APP_PASS_RS}."
                            } else {
                                "Early stop: ₹${analytics.earlyStopFineRs} · 5-min app opens: ₹${analytics.appPassFineRs}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }

            // Smart Fine Rules & 7-Day Streak Rewards Card
            item {
                SmartFineRulesCard(
                    settings = settings,
                    currentStreakDays = analytics.currentStreakDays,
                )
            }

            // 2x2 Vibrant Tinted Stat Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            icon = Icons.Rounded.LocalFireDepartment,
                            label = "Streak",
                            value = "${analytics.currentStreakDays} days",
                            accent = MaterialTheme.colorScheme.tertiary,
                            tintContainer = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Rounded.Timer,
                            label = "Today",
                            value = "${analytics.todayMinutes} min",
                            accent = MaterialTheme.colorScheme.primary,
                            tintContainer = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            icon = Icons.Rounded.History,
                            label = "This week",
                            value = formatMinutesCompact(analytics.weekMinutes),
                            accent = MaterialTheme.colorScheme.secondary,
                            tintContainer = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Rounded.Shield,
                            label = "Paused opens",
                            value = "${analytics.totalDistractionsBlocked}",
                            accent = MaterialTheme.colorScheme.error,
                            tintContainer = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Last 7 days",
                    trailing = "Goal ${settings.dailyGoalMinutes} min",
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                SwissCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        FocusBarChart(
                            bars = analytics.dailyBars,
                            goalMinutes = settings.dailyGoalMinutes,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            analytics.dailyBars.forEach { bar ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = bar.dayLabel.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (bar.isToday) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${bar.completedMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                var sliderGoal by androidx.compose.runtime.remember(settings.dailyGoalMinutes) {
                    androidx.compose.runtime.mutableIntStateOf(settings.dailyGoalMinutes)
                }
                SwissCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Daily study goal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "$sliderGoal min",
                                style = ClockNumberStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = sliderGoal.toFloat(),
                            onValueChange = { sliderGoal = ((it.roundToInt() / 15) * 15).coerceIn(30, 480) },
                            onValueChangeFinished = { onUpdateDailyGoal(sliderGoal) },
                            valueRange = 30f..480f,
                            modifier = Modifier.testTag("daily_goal_slider"),
                        )
                    }
                }
            }

            // Separate 1-Month Week-by-Week History sheet
            item {
                SwissCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    onClick = { showMonthHistorySheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_profile_month_history_card"),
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1-Month History",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "View week by week & expand to daily times",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open 1-month history",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    SectionHeader(
                        title = "Today's history",
                        trailing = "${todayBucket?.completedCount ?: 0} done",
                    )
                    Text(
                        text = "Clears daily here · Saved in cloud & 1-Month History",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (todayBucket == null) {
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
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "No sessions yet today",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Today's sessions show here and reset each day while staying saved in cloud & 1-Month History.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item(key = "day_header_${todayBucket.dayKey}") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, start = 4.dp, end = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                text = "${todayBucket.dayLabel} · ${todayBucket.dateLabel}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Text(
                            text = formatMinutesCompact(todayBucket.completedMinutes),
                            style = ClockNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                items(todayBucket.sessions, key = { it.id }) { session ->
                    SessionLedgerRow(
                        session = session,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showMonthHistorySheet) {
        ProfileMonthHistorySheet(
            sessions = sessions,
            isCloudBackedUp = isCloudBackedUp,
            onDismiss = { showMonthHistorySheet = false },
        )
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    tintContainer: Color,
    modifier: Modifier = Modifier,
) {
    SwissCard(
        containerColor = tintContainer,
        borderColor = accent.copy(alpha = 0.25f),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = value,
                style = ClockNumberStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun FocusBarChart(
    bars: List<DailyFocusBar>,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
) {
    val todayTop = MaterialTheme.colorScheme.primary
    val todayBottom = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val goalLineColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)

    var revealed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { revealed = true }
    val growth by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.72f,
            stiffness = 120f,
        ),
        label = "bar_growth",
    )

    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val maxVal = maxOf(goalMinutes, bars.maxOfOrNull { it.completedMinutes } ?: 60, 60).toFloat()
        val slotW = size.width / bars.size.toFloat()
        val barW = slotW * 0.46f
        val topPad = 14.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(10f)

        val goalY = topPad + chartH * (1f - (goalMinutes / maxVal).coerceIn(0f, 1f))
        drawLine(
            color = goalLineColor,
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.6.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )

        bars.forEachIndexed { i, bar ->
            val left = i * slotW + (slotW - barW) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, topPad),
                size = Size(barW, chartH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
            if (bar.completedMinutes > 0) {
                val frac = (bar.completedMinutes / maxVal).coerceIn(0.08f, 1f) * growth
                val filledH = (chartH * frac).coerceAtLeast(0f)
                if (filledH > 1f) {
                    val topY = topPad + chartH - filledH
                    val colorA = if (bar.isToday) todayTop else subjectColorFromIndex(i)
                    val colorB = if (bar.isToday) todayBottom else subjectColorFromIndex(i).copy(alpha = 0.65f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(colorA, colorB),
                            startY = topY,
                            endY = topPad + chartH,
                        ),
                        topLeft = Offset(left, topY),
                        size = Size(barW, filledH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                    if (bar.isToday) {
                        drawCircle(
                            color = Color.White,
                            radius = (barW * 0.2f).coerceAtLeast(3f),
                            center = Offset(left + barW / 2f, topY + barW / 2f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionLedgerRow(
    session: StudySessionEntity,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val locale = LocalLocale.current.platformLocale
    val timeFmt = remember(locale) { SimpleDateFormat("h:mm a", locale) }
    val endMs = if (session.actualEndEpochMs > 0L) session.actualEndEpochMs else session.startEpochMs
    val startMs = if (session.startEpochMs > 0L) session.startEpochMs else endMs
    val rangeText = "${timeFmt.format(Date(startMs))} – ${timeFmt.format(Date(endMs))}"
    val isCompleted = session.status == SessionStatus.COMPLETED
    val statusColor = if (isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error

    SwissCard(
        borderColor = accent.copy(alpha = 0.25f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusColor.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = rangeText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    StatusPill(text = session.status.label, color = statusColor)
                    if (!isCompleted) {
                        StatusPill(text = "+₹20", color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    text = "${session.completedMinutes} min${if (session.blockedAttempts > 0) " · ${session.blockedAttempts} blocked" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatMinutesCompact(totalMinutes: Int): String {
    return if (totalMinutes >= 60) {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${totalMinutes} min"
    }
}
