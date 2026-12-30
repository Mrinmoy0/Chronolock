package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.prefs.UserSettings
import com.example.domain.ExamCountdownHelper
import com.example.ui.theme.ClockNumberStyle
import kotlin.math.roundToInt

@Composable
fun ExamCountdownCard(
    settings: UserSettings,
    onSaveExamPlan: (title: String, dateEpochMs: Long, totalHours: Int, applyAsDailyGoal: Boolean) -> Unit,
    onClearExamPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPlannerDialog by remember { mutableStateOf(false) }
    val hasExam = settings.examDateEpochMs > 0L && settings.examTitle.isNotBlank()
    val daysLeft = if (hasExam) ExamCountdownHelper.daysRemaining(settings.examDateEpochMs) else -1
    val suggestedMin = if (hasExam) {
        ExamCountdownHelper.suggestedDailyMinutes(
            examDateEpochMs = settings.examDateEpochMs,
            totalTargetHours = settings.examTotalTargetHours,
            fallbackMinutes = settings.dailyGoalMinutes,
        )
    } else 0

    if (!hasExam) {
        SwissCard(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
            borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f),
            onClick = { showPlannerDialog = true },
            modifier = modifier
                .fillMaxWidth()
                .testTag("exam_countdown_add_card"),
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Event,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pin exam countdown",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Auto-calculates your daily study target",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open exam planner",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        val badgeText = when {
            daysLeft > 1 -> "$daysLeft days"
            daysLeft == 1 -> "1 day"
            daysLeft == 0 -> "Today!"
            else -> "Done"
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.90f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                        )
                    )
                )
                .testTag("exam_countdown_active_card"),
        ) {
            Surface(
                color = Color.Transparent,
                onClick = { showPlannerDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.examTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = if (daysLeft >= 0) {
                                "${ExamCountdownHelper.formatDateLabel(settings.examDateEpochMs)} · Target ${ExamCountdownHelper.formatDailyTarget(suggestedMin)}"
                            } else {
                                "Exam date passed · Tap to update"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = badgeText,
                            style = ClockNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showPlannerDialog) {
        ExamPlannerDialog(
            initialTitle = settings.examTitle,
            initialDateEpochMs = settings.examDateEpochMs.takeIf { it > 0L }
                ?: (System.currentTimeMillis() + 30L * 86_400_000L),
            initialTotalHours = settings.examTotalTargetHours,
            hasExistingPlan = hasExam,
            onDismiss = { showPlannerDialog = false },
            onSave = { title, dateMs, hours, applyGoal ->
                showPlannerDialog = false
                onSaveExamPlan(title, dateMs, hours, applyGoal)
            },
            onClear = {
                showPlannerDialog = false
                onClearExamPlan()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamPlannerDialog(
    initialTitle: String,
    initialDateEpochMs: Long,
    initialTotalHours: Int,
    hasExistingPlan: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, dateEpochMs: Long, totalHours: Int, applyAsDailyGoal: Boolean) -> Unit,
    onClear: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var selectedDateMs by remember { mutableLongStateOf(initialDateEpochMs) }
    var totalHours by remember { mutableIntStateOf(initialTotalHours.coerceIn(10, 500)) }
    var showDatePicker by remember { mutableStateOf(false) }

    val daysLeft = ExamCountdownHelper.daysRemaining(selectedDateMs).coerceAtLeast(0)
    val suggestedMinutes = ExamCountdownHelper.suggestedDailyMinutes(selectedDateMs, totalHours)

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
                    text = "Exam Countdown & Planner",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(36) },
                    label = { Text("Exam or goal name") },
                    placeholder = { Text("e.g. Semester Finals") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_title_input"),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("exam_pick_date_button"),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(ExamCountdownHelper.formatDateLabel(selectedDateMs))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Total study needed",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${totalHours}h",
                            style = ClockNumberStyle.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = totalHours.toFloat(),
                        onValueChange = { totalHours = ((it.roundToInt() / 5) * 5).coerceIn(10, 500) },
                        valueRange = 10f..500f,
                        modifier = Modifier.testTag("exam_hours_slider"),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "$daysLeft days remaining",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Suggested daily goal: ${ExamCountdownHelper.formatDailyTarget(suggestedMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (hasExistingPlan) {
                        TextButton(onClick = onClear) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove")
                        }
                    } else {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            onSave(
                                title.trim().ifBlank { "Exam" },
                                selectedDateMs,
                                totalHours,
                                true,
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.testTag("exam_save_button"),
                    ) {
                        Text("Save & Apply Goal")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = ExamCountdownHelper.localToUtcDatePickerMs(selectedDateMs),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMs = ExamCountdownHelper.utcDatePickerMsToLocalNoon(it)
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
