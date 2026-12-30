package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.StrictnessTier
import com.example.ui.theme.ClockNumberStyle
import com.example.ui.theme.subjectColorFromIndex
import kotlin.random.Random

private fun generateCaptchaCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars.random() }.joinToString("")
}

@Composable
fun EmergencyExitDialog(
    strictness: StrictnessTier,
    earlyStopFineRs: Int = 20,
    rewardPassesAvailable: Int = 0,
    onDismiss: () -> Unit,
    onConfirmAbort: (useFreePass: Boolean) -> Unit,
) {
    var captchaSeed by remember { mutableIntStateOf(0) }
    val requiredCode = remember(captchaSeed) { generateCaptchaCode() }
    val charAngles = remember(captchaSeed) {
        val rng = Random(requiredCode.hashCode())
        List(requiredCode.length) { rng.nextInt(-14, 15).toFloat() }
    }
    var typedCode by remember { mutableStateOf("") }

    val captchaMatches = typedCode.trim().equals(requiredCode, ignoreCase = true)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.emergency_exit_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Styled Visual Captcha Box
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Enter captcha to end session",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(
                            onClick = {
                                captchaSeed++
                                typedCode = ""
                            },
                            modifier = Modifier.testTag("refresh_captcha_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh captcha",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                    ) {
                        val linePrimary = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        val lineSecondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                        val lineTertiary = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                        val bgStart = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        val bgEnd = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.horizontalGradient(listOf(bgStart, bgEnd))),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val rng = Random(requiredCode.hashCode() + 7)
                                val strokeColors = listOf(linePrimary, lineSecondary, lineTertiary)
                                repeat(5) { i ->
                                    drawLine(
                                        color = strokeColors[i % strokeColors.size],
                                        start = Offset(0f, rng.nextFloat() * size.height),
                                        end = Offset(size.width, rng.nextFloat() * size.height),
                                        strokeWidth = 2.dp.toPx(),
                                    )
                                }
                                repeat(18) { i ->
                                    drawCircle(
                                        color = strokeColors[i % strokeColors.size],
                                        radius = rng.nextFloat() * 3.dp.toPx() + 1.dp.toPx(),
                                        center = Offset(
                                            rng.nextFloat() * size.width,
                                            rng.nextFloat() * size.height,
                                        ),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                requiredCode.forEachIndexed { idx, ch ->
                                    Text(
                                        text = ch.toString(),
                                        style = ClockNumberStyle.copy(
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        ),
                                        color = subjectColorFromIndex(idx),
                                        modifier = Modifier.rotate(charAngles[idx]),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = typedCode,
                        onValueChange = { typedCode = it.uppercase().take(6) },
                        placeholder = { Text("Type the 6 characters above") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emergency_code_input"),
                    )
                }

                // Dynamic Fine Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Early stop fine",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "+₹$earlyStopFineRs",
                            style = ClockNumberStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                if (rewardPassesAvailable > 0) {
                    OutlinedButton(
                        onClick = { onConfirmAbort(true) },
                        enabled = captchaMatches,
                        shape = CircleShape,
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (captchaMatches) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.outline,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("emergency_use_free_pass_button"),
                    ) {
                        Text("Use Free Pass ($rewardPassesAvailable left · ₹0 fine)")
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("emergency_keep_studying_button"),
                    ) {
                        Text("Keep Going")
                    }
                    OutlinedButton(
                        onClick = { onConfirmAbort(false) },
                        enabled = captchaMatches,
                        shape = CircleShape,
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (captchaMatches) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.outline,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("emergency_confirm_abort_button"),
                    ) {
                        Text("Stop (+₹$earlyStopFineRs)")
                    }
                }
            }
        }
    }
}

