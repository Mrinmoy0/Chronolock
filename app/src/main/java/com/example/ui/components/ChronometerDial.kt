package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TimerPhase
import com.example.domain.TimerState
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.subjectColorFromIndex
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChronometerDial(
    state: TimerState,
    modifier: Modifier = Modifier,
) {
    val targetAccent = when (state.phase) {
        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> MaterialTheme.colorScheme.secondary
        TimerPhase.FOCUS -> MaterialTheme.colorScheme.primary
        TimerPhase.IDLE -> subjectColorFromIndex(state.subjectColorIndex)
    }

    val targetSecondaryAccent = when (state.phase) {
        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> MaterialTheme.colorScheme.primary
        TimerPhase.FOCUS -> MaterialTheme.colorScheme.secondary
        TimerPhase.IDLE -> subjectColorFromIndex(state.subjectColorIndex + 1)
    }

    val tertiaryAccent = MaterialTheme.colorScheme.tertiary

    val activeAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 360),
        label = "dial_accent",
    )

    val secondaryAccent by animateColorAsState(
        targetValue = targetSecondaryAccent,
        animationSpec = tween(durationMillis = 360),
        label = "dial_secondary_accent",
    )

    val cardFill = MaterialTheme.colorScheme.surfaceContainer
    val trackColor = activeAccent.copy(alpha = 0.14f)

    val animatedProgress by animateFloatAsState(
        targetValue = if (state.phase == TimerPhase.IDLE) 0f else state.progress,
        animationSpec = tween(durationMillis = 260),
        label = "dial_progress",
    )

    // Live seconds hand dot angle (sweeps gracefully along inner hairline ring)
    val currentSecond = ((state.remainingMs / 1000L) % 60L).toFloat()
    val secondAngleDeg = ((60f - currentSecond) % 60f) * 6f - 90f

    val locale = LocalLocale.current.platformLocale
    val endClockFormat = remember(locale) { SimpleDateFormat("h:mm a", locale) }
    val friendlyEndTime = remember(endClockFormat, state.targetEndEpochMs, state.remainingMs / 60_000L, state.isRunning) {
        val targetMs = if (state.targetEndEpochMs > 0L) state.targetEndEpochMs
        else System.currentTimeMillis() + state.remainingMs
        endClockFormat.format(Date(targetMs))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(max = 294.dp)
            .aspectRatio(1f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val canvasSize = minOf(size.width, size.height)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val haloRadius = ((canvasSize / 2f - 2.dp.toPx()) * 0.98f).coerceAtLeast(10f)
                    val cardRadius = (canvasSize / 2f - 20.dp.toPx()).coerceAtLeast(10f)
                    val arcRadius = (canvasSize / 2f - 12.dp.toPx()).coerceAtLeast(10f)
                    val innerRingRadius = (cardRadius - 10.dp.toPx()).coerceAtLeast(8f)
                    val arcStroke = 10.dp.toPx()

                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = if (state.isRunning) 0.24f else 0.16f),
                            secondaryAccent.copy(alpha = if (state.isRunning) 0.11f else 0.07f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = haloRadius,
                    )
                    val dialFaceBrush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.08f),
                            cardFill,
                        ),
                        center = center,
                        radius = cardRadius,
                    )
                    val hairlineBrush = Brush.sweepGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.28f),
                            secondaryAccent.copy(alpha = 0.22f),
                            tertiaryAccent.copy(alpha = 0.22f),
                            activeAccent.copy(alpha = 0.28f),
                        ),
                        center = center,
                    )
                    val idleRingBrush = Brush.linearGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.45f),
                            secondaryAccent.copy(alpha = 0.40f),
                            tertiaryAccent.copy(alpha = 0.35f),
                        ),
                    )
                    val activeArcBrush = Brush.linearGradient(
                        colors = listOf(
                            activeAccent,
                            secondaryAccent,
                            tertiaryAccent,
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    )
                    val hairlineStroke = Stroke(width = 1.4.dp.toPx())
                    val trackStroke = Stroke(width = arcStroke)
                    val idleStroke = Stroke(width = arcStroke * 0.65f, cap = StrokeCap.Round)
                    val activeStroke = Stroke(width = arcStroke, cap = StrokeCap.Round)
                    val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                    onDrawBehind {
                        drawCircle(brush = haloBrush, radius = haloRadius, center = center)
                        drawCircle(brush = dialFaceBrush, radius = cardRadius, center = center)
                        drawCircle(
                            brush = hairlineBrush,
                            radius = innerRingRadius,
                            center = center,
                            style = hairlineStroke,
                        )

                        for (i in 0 until 12) {
                            val angle = Math.toRadians(i * 30.0 - 90.0)
                            val pos = Offset(
                                center.x + (cos(angle) * innerRingRadius).toFloat(),
                                center.y + (sin(angle) * innerRingRadius).toFloat(),
                            )
                            val dotColor = when (i % 3) {
                                0 -> activeAccent
                                1 -> secondaryAccent
                                else -> tertiaryAccent
                            }
                            drawCircle(
                                color = dotColor.copy(alpha = if (i % 3 == 0) 0.72f else 0.38f),
                                radius = if (i % 3 == 0) 2.6.dp.toPx() else 1.6.dp.toPx(),
                                center = pos,
                            )
                        }

                        if (state.isRunning) {
                            val secRad = Math.toRadians(secondAngleDeg.toDouble())
                            val secPos = Offset(
                                center.x + (cos(secRad) * innerRingRadius).toFloat(),
                                center.y + (sin(secRad) * innerRingRadius).toFloat(),
                            )
                            drawCircle(
                                color = tertiaryAccent.copy(alpha = 0.32f),
                                radius = 8.dp.toPx(),
                                center = secPos,
                            )
                            drawCircle(
                                color = tertiaryAccent,
                                radius = 3.5.dp.toPx(),
                                center = secPos,
                            )
                        }

                        drawCircle(
                            color = trackColor,
                            radius = arcRadius,
                            center = center,
                            style = trackStroke,
                        )

                        if (animatedProgress <= 0.002f) {
                            drawArc(
                                brush = idleRingBrush,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = idleStroke,
                            )
                        } else {
                            val sweep = animatedProgress * 360f
                            drawArc(
                                brush = activeArcBrush,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = activeStroke,
                            )
                            val dotAngleRad = Math.toRadians(-90.0 + sweep)
                            val dotCenter = Offset(
                                center.x + (cos(dotAngleRad) * arcRadius).toFloat(),
                                center.y + (sin(dotAngleRad) * arcRadius).toFloat(),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 3.6.dp.toPx(),
                                center = dotCenter,
                            )
                        }
                    }
                }
        )

        // Clean, airy center content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(activeAccent.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                if (state.isRunning) {
                    LivePulseDot(color = activeAccent, isActive = true, size = 6.dp)
                } else if (state.isAppLockActive) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Apps paused",
                        tint = activeAccent,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = state.phase.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = activeAccent,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = state.formattedRemaining,
                style = ClockNumberStyle.copy(
                    fontSize = if (state.formattedRemaining.length > 5) 42.sp else 54.sp,
                    letterSpacing = (-1.2).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Finish time",
                    tint = activeAccent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (state.isRunning) "Done at $friendlyEndTime"
                    else "${state.focusMinutes} min study · ${state.shortBreakMinutes} min break",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Friendly pill round dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(state.roundsPerCycle.coerceIn(1, 6)) { index ->
                    val roundNum = index + 1
                    val isFilled = roundNum < state.currentRound ||
                        (roundNum == state.currentRound && state.phase == TimerPhase.FOCUS)
                    val isCurrent = roundNum == state.currentRound
                    Box(
                        modifier = Modifier
                            .size(width = if (isCurrent) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFilled) {
                                    Brush.horizontalGradient(listOf(activeAccent, secondaryAccent))
                                } else {
                                    Brush.horizontalGradient(listOf(activeAccent.copy(alpha = 0.22f), activeAccent.copy(alpha = 0.22f)))
                                }
                            )
                    )
                }
            }
        }
    }
}
