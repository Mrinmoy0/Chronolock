package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.DesignTemplate
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun LivePulseDot(
    color: Color,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    size: Dp = 7.dp,
) {
    if (!isActive) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(size * 2.1f),
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_dot")
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_scale",
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_alpha",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2.1f)
            .drawBehind {
                val baseRadius = size.toPx() / 2f
                drawCircle(
                    color = color.copy(alpha = ringAlpha),
                    radius = baseRadius * ringScale,
                    center = center,
                )
                drawCircle(
                    color = color,
                    radius = baseRadius,
                    center = center,
                )
            },
    ) {}
}

@Composable
fun LiveClockPill(
    isFocusActive: Boolean,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val delayMs = 1000L - (nowMs % 1000L)
            delay(delayMs.coerceIn(100L, 1000L))
        }
    }

    val locale = LocalLocale.current.platformLocale
    val clockFormatter = remember(locale) { SimpleDateFormat("h:mm:ss a", locale) }
    val formattedTime = remember(clockFormatter, nowMs / 1000L) {
        clockFormatter.format(Date(nowMs))
    }

    val dotColor = if (isFocusActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val pillBg = if (isFocusActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    }

    Surface(
        shape = CircleShape,
        color = pillBg,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.28f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        ) {
            LivePulseDot(color = dotColor, isActive = isFocusActive, size = 6.dp)
            Text(
                text = formattedTime,
                style = ClockNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
fun LiveFocusWave(
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val bar1: Float
    val bar2: Float
    val bar3: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "focus_wave")
        val a1 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar1",
        )
        val a2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(1150, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar2",
        )
        val a3 by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(780, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar3",
        )
        bar1 = a1
        bar2 = a2
        bar3 = a3
    } else {
        bar1 = 0.35f
        bar2 = 0.55f
        bar3 = 0.35f
    }

    androidx.compose.foundation.Canvas(
        modifier = modifier
            .width(15.dp)
            .height(16.dp),
    ) {
        val barW = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val corner = CornerRadius(barW / 2f, barW / 2f)
        val fractions = floatArrayOf(bar1, bar2, bar3)
        for (i in 0..2) {
            val h = size.height * fractions[i]
            val top = (size.height - h) / 2f
            val left = i * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barW, h),
                cornerRadius = corner,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatePickerSheet(
    activeTemplate: DesignTemplate,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectTemplate: (DesignTemplate) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Color templates",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Switch between dark and white mode or pick a live palette.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Dark / White Mode On-Off Switch Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (isDarkMode) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.tertiaryContainer
                                ),
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = if (isDarkMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = if (isDarkMode) "Dark mode" else "White mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (isDarkMode) "Toggle off for crisp white theme" else "Toggle on for sleek dark theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("theme_mode_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            DesignTemplate.entries.forEach { template ->
                val selected = template == activeTemplate
                val previewBg = template.bgFor(isDarkMode)
                val previewCard = template.cardFor(isDarkMode)
                val previewPrimary = template.primaryFor(isDarkMode)
                val previewSecondary = template.secondaryFor(isDarkMode)
                val previewTertiary = template.tertiaryFor(isDarkMode)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onSelectTemplate(template)
                            onDismiss()
                        }
                        .testTag("template_option_${template.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        // Mini live app palette preview card reflecting current Dark/White mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = previewBg,
                            border = BorderStroke(1.dp, previewPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.size(width = 62.dp, height = 42.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(5.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = previewCard,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        modifier = Modifier.padding(horizontal = 5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(previewPrimary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(previewSecondary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(previewTertiary)
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = template.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (selected) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = template.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected template",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveAmbientBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val bg = MaterialTheme.colorScheme.background
    val isLightSurface = bg.luminance() > 0.5f
    val orbScale = if (isLightSurface) 0.55f else 1f

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val topColor = androidx.compose.ui.graphics.lerp(
                primaryContainer,
                secondaryContainer,
                0.28f,
            ).copy(alpha = ((if (isLightSurface) 0.52f else 0.72f) * intensity).coerceIn(0f, 1f))
            val midColor = androidx.compose.ui.graphics.lerp(
                bg,
                primaryContainer,
                if (isLightSurface) 0.16f else 0.24f,
            )
            val bottomColor = androidx.compose.ui.graphics.lerp(
                bg,
                androidx.compose.ui.graphics.lerp(secondaryContainer, tertiaryContainer, 0.35f),
                (if (isLightSurface) 0.20f else 0.32f) * intensity,
            )
            val verticalBg = Brush.verticalGradient(colors = listOf(topColor, midColor, bottomColor))

            val primaryOrbCenter = Offset(w * 0.22f, h * 0.14f)
            val primaryOrbRadius = (w * 0.68f).coerceAtLeast(10f)
            val primaryOrb = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.20f * intensity * orbScale),
                    primary.copy(alpha = 0.05f * intensity * orbScale),
                    Color.Transparent,
                ),
                center = primaryOrbCenter,
                radius = primaryOrbRadius,
            )

            val secondaryOrbCenter = Offset(w * 0.80f, h * 0.36f)
            val secondaryOrbRadius = (w * 0.60f).coerceAtLeast(10f)
            val secondaryOrb = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = 0.16f * intensity * orbScale),
                    secondary.copy(alpha = 0.04f * intensity * orbScale),
                    Color.Transparent,
                ),
                center = secondaryOrbCenter,
                radius = secondaryOrbRadius,
            )

            val tertiaryOrbCenter = Offset(w * 0.65f, h * 0.82f)
            val tertiaryOrbRadius = (w * 0.62f).coerceAtLeast(10f)
            val tertiaryOrb = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = 0.11f * intensity * orbScale),
                    primary.copy(alpha = 0.04f * intensity * orbScale),
                    Color.Transparent,
                ),
                center = tertiaryOrbCenter,
                radius = tertiaryOrbRadius,
            )

            onDrawBehind {
                if (size.width <= 0f || size.height <= 0f) return@onDrawBehind
                drawRect(brush = verticalBg, size = size)
                drawCircle(brush = primaryOrb, radius = primaryOrbRadius, center = primaryOrbCenter)
                drawCircle(brush = secondaryOrb, radius = secondaryOrbRadius, center = secondaryOrbCenter)
                drawCircle(brush = tertiaryOrb, radius = tertiaryOrbRadius, center = tertiaryOrbCenter)
            }
        }
    )
}

@Composable
fun LiveAuroraProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
    shimmerActive: Boolean = true,
) {
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.78f,
            stiffness = 180f,
        ),
        label = "aurora_progress",
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .drawWithCache {
                val fillBrush = Brush.horizontalGradient(
                    colors = listOf(primary, secondary, tertiary),
                    startX = 0f,
                    endX = size.width.coerceAtLeast(1f),
                )
                onDrawBehind {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = track,
                        size = size,
                        cornerRadius = corner,
                    )
                    val fillWidth = (size.width * animatedProgress).coerceAtLeast(if (progress > 0f) size.height else 0f)
                    if (fillWidth > 0f) {
                        drawRoundRect(
                            brush = fillBrush,
                            size = Size(fillWidth, size.height),
                            cornerRadius = corner,
                        )
                    }
                }
            },
    )
}

@Composable
fun AnimatedStatNumber(
    targetValue: Int,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
) {
    val animatedValue by androidx.compose.animation.core.animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "stat_counter",
    )
    Text(
        text = "$prefix$animatedValue$suffix",
        style = style,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun StaggeredEnter(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    var visible by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        visible = true
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(animationSpec = tween(320)) +
            androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.82f,
                    stiffness = 320f,
                ),
                initialOffsetY = { it / 6 },
            ),
        modifier = modifier,
    ) {
        content()
    }
}

@Composable
fun LiveBreathingBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.30f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(start = 8.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
        ) {
            LivePulseDot(color = color, isActive = true, size = 6.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
            )
        }
    }
}

