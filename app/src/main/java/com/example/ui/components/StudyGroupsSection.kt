package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.GroupChallengeMetric
import com.example.data.remote.LeaderboardFormatters
import com.example.data.remote.StudyGroup
import com.example.data.remote.StudyGroupMember
import com.example.ui.theme.ClockNumberStyle

@Composable
fun StudyGroupsSection(
    currentUserId: String,
    groups: List<StudyGroup>,
    selectedGroupCode: String?,
    selectedGroupMembers: List<StudyGroupMember>,
    selectedMetric: GroupChallengeMetric,
    isBusy: Boolean,
    feedback: String?,
    isErrorFeedback: Boolean,
    onSelectGroup: (String?) -> Unit,
    onSelectMetric: (GroupChallengeMetric) -> Unit,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onLeaveOrDeleteGroup: (StudyGroup) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var confirmRemoveGroup by remember { mutableStateOf<StudyGroup?>(null) }

    val selectedGroup = remember(groups, selectedGroupCode) {
        groups.firstOrNull { it.joinCode == selectedGroupCode || it.id == selectedGroupCode }
    }

    val sortedMembers = remember(selectedGroupMembers, selectedMetric) {
        when (selectedMetric) {
            GroupChallengeMetric.THIS_WEEK ->
                selectedGroupMembers.sortedWith(
                    compareByDescending<StudyGroupMember> { it.weekFocusMinutes }
                        .thenByDescending { it.currentStreakDays }
                )
            GroupChallengeMetric.STREAK ->
                selectedGroupMembers.sortedWith(
                    compareByDescending<StudyGroupMember> { it.currentStreakDays }
                        .thenByDescending { it.weekFocusMinutes }
                )
            GroupChallengeMetric.LOWEST_FINE ->
                selectedGroupMembers.sortedWith(
                    compareBy<StudyGroupMember> { it.totalFineRs }
                        .thenByDescending { it.weekFocusMinutes }
                )
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (feedback != null) {
            item(key = "group_feedback") {
                SwissCard(
                    containerColor = if (isErrorFeedback) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    borderColor = Color.Transparent,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isErrorFeedback) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearFeedback) { Text("OK") }
                    }
                }
            }
        }

        if (selectedGroup == null) {
            // Action Buttons: Create + Join by Code
            item(key = "group_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_study_group_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Group")
                    }
                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("join_study_group_button"),
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Join Code")
                    }
                }
            }

            if (groups.isEmpty()) {
                item(key = "groups_empty") {
                    SwissCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "Private Study Challenges",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Create a private room or enter a 6-character code to compete with friends on weekly study time, streaks, and lowest total fine (₹).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(groups, key = { _, g -> g.joinCode.ifBlank { g.id } }) { _, group ->
                    val code = group.joinCode.ifBlank { group.id }
                    SwissCard(
                        onClick = { onSelectGroup(code) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_group_card_$code"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary,
                                            )
                                        )
                                    ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Code $code · ${group.memberUids.size} ${if (group.memberUids.size == 1) "member" else "members"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                text = if (group.ownerUid == currentUserId) "Host" else "Joined",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        } else {
            val code = selectedGroup.joinCode.ifBlank { selectedGroup.id }
            val isOwner = selectedGroup.ownerUid == currentUserId

            item(key = "group_detail_header") {
                SwissCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(
                                onClick = { onSelectGroup(null) },
                                modifier = Modifier.testTag("group_back_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to groups")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedGroup.name,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${selectedGroup.memberUids.size} members competing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { confirmRemoveGroup = selectedGroup },
                                modifier = Modifier.testTag("group_leave_or_delete_button"),
                            ) {
                                Icon(
                                    imageVector = if (isOwner) Icons.Rounded.DeleteOutline else Icons.AutoMirrored.Rounded.ExitToApp,
                                    contentDescription = if (isOwner) "Delete group" else "Leave group",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Column {
                                Text(
                                    text = "JOIN CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = code,
                                    style = ClockNumberStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Group join code", code))
                                        Toast.makeText(context, "Copied code $code", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("copy_group_code_button"),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy join code")
                                }
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Join my ChronoLock study group \"${selectedGroup.name}\"! Use code: $code",
                                            )
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(share, "Share join code"))
                                        }
                                    },
                                    modifier = Modifier.testTag("share_group_code_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share join code")
                                }
                            }
                        }
                    }
                }
            }

            item(key = "group_metrics") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    GroupChallengeMetric.entries.forEach { metric ->
                        val selected = metric == selectedMetric
                        val accent = when (metric) {
                            GroupChallengeMetric.THIS_WEEK -> MaterialTheme.colorScheme.secondary
                            GroupChallengeMetric.STREAK -> MaterialTheme.colorScheme.tertiary
                            GroupChallengeMetric.LOWEST_FINE -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (selected) accent else accent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, if (selected) accent else accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onSelectMetric(metric) }
                                .testTag("group_metric_${metric.name.lowercase()}"),
                        ) {
                            Text(
                                text = metric.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) Color.White else accent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            if (sortedMembers.isEmpty()) {
                item(key = "group_members_loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                itemsIndexed(sortedMembers, key = { _, m -> m.userId.ifBlank { m.id } }) { index, member ->
                    val isMe = member.userId == currentUserId
                    val valueText = when (selectedMetric) {
                        GroupChallengeMetric.THIS_WEEK -> LeaderboardFormatters.formatDuration(member.weekFocusMinutes)
                        GroupChallengeMetric.STREAK -> "${member.currentStreakDays}d"
                        GroupChallengeMetric.LOWEST_FINE -> "₹${member.totalFineRs}"
                    }
                    SwissCard(
                        containerColor = if (isMe) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        borderColor = if (isMe) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = ClockNumberStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(30.dp),
                            )
                            LeaderboardAvatar(
                                initials = member.avatarInitials.ifBlank { "S" },
                                colorIndex = member.avatarColorIndex.toInt(),
                                size = 38.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isMe) "${member.displayName} (You)" else member.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${LeaderboardFormatters.formatDuration(member.weekFocusMinutes)} · ${member.currentStreakDays}d · ₹${member.totalFineRs}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = valueText,
                                style = ClockNumberStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                color = if (selectedMetric == GroupChallengeMetric.LOWEST_FINE) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Study Group") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Group name") },
                    placeholder = { Text("e.g. Exam Squad") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        onCreateGroup(name)
                    },
                    enabled = name.trim().isNotEmpty(),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join with Code") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                    label = { Text("6-character join code") },
                    placeholder = { Text("e.g. CHR7K2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_group_code_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showJoinDialog = false
                        onJoinGroup(code)
                    },
                    enabled = code.length == 6,
                ) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            },
        )
    }

    confirmRemoveGroup?.let { group ->
        val isOwner = group.ownerUid == currentUserId
        AlertDialog(
            onDismissRequest = { confirmRemoveGroup = null },
            title = { Text(if (isOwner) "Delete group?" else "Leave group?") },
            text = {
                Text(
                    if (isOwner) "This deletes \"${group.name}\" for all members."
                    else "You will leave \"${group.name}\". You can rejoin anytime with code ${group.joinCode}."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRemoveGroup = null
                        onLeaveOrDeleteGroup(group)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(if (isOwner) "Delete" else "Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveGroup = null }) { Text("Cancel") }
            },
        )
    }
}
