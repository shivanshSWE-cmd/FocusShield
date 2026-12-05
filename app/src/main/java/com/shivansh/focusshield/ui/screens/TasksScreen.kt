package com.shivansh.focusshield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.SpacedRepetitionScheduler
import com.shivansh.focusshield.ui.theme.AmberAlert
import com.shivansh.focusshield.ui.theme.AmberDim
import com.shivansh.focusshield.ui.theme.CrimsonDim
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.DarkSlateElevated
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.subjectColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private val SUBJECT_FILTERS = listOf("ALL", "DAA", "DBMS", "DA", "COI", "Coding")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(viewModel: FocusShieldViewModel) {
    val state by viewModel.tasksState.collectAsState()
    var showEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }

    Scaffold(
        containerColor = PitchBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showEditor = true
                },
                containerColor = NeonGreen,
                contentColor = Color.Black
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Task")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(PitchBlack)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Tasks & Spaced Revision",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SUBJECT_FILTERS.forEach { tag ->
                        val selected = state.selectedSubjectFilter == tag
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setTaskSubjectFilter(tag) },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGreenDim,
                                selectedLabelColor = NeonGreen,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            if (state.dueRevisions.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = DarkSlate,
                        border = BorderStroke(1.dp, AmberAlert)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "DUE FOR SPACED REVISION (${state.dueRevisions.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberAlert
                            )
                            state.dueRevisions.forEach { rev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "[${rev.subjectTag}] ${rev.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.toggleTaskCompleted(rev) }) {
                                        Text("Revise", color = NeonGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(items = state.allTasks, key = { it.id }) { task ->
                TaskV2Card(
                    task = task,
                    onToggleComplete = { viewModel.toggleTaskCompleted(task) },
                    onEdit = {
                        editingTask = task
                        showEditor = true
                    },
                    onDelete = { viewModel.deleteTask(task) }
                )
            }
        }
    }

    if (showEditor) {
        TaskV2EditorDialog(
            initialTask = editingTask,
            onDismiss = { showEditor = false },
            onSave = { id, title, tag, priority, pomodoros, recurrence, hour, minute ->
                viewModel.saveTask(id, title, tag, priority, pomodoros, recurrence, hour, minute)
                showEditor = false
            }
        )
    }
}

@Composable
private fun TaskV2Card(
    task: StudyTaskEntity,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityLabel = when (task.priority) {
        StudyTaskEntity.PRIORITY_CRITICAL -> "CRITICAL"
        StudyTaskEntity.PRIORITY_MEDIUM -> "MED"
        else -> "LOW"
    }
    val priorityColor = when (task.priority) {
        StudyTaskEntity.PRIORITY_CRITICAL -> CrimsonWarning
        StudyTaskEntity.PRIORITY_MEDIUM -> AmberAlert
        else -> TextSecondary
    }
    val priorityBg = when (task.priority) {
        StudyTaskEntity.PRIORITY_CRITICAL -> CrimsonDim
        StudyTaskEntity.PRIORITY_MEDIUM -> AmberDim
        else -> PitchBlack
    }

    val timeLabel = task.scheduledTimeEpochMillis?.let {
        val t = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
        String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    } ?: "--:--"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = DarkSlate,
        border = BorderStroke(1.dp, if (task.isCompleted) NeonGreenDim else SlateBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggleComplete() },
                colors = CheckboxDefaults.colors(
                    checkedColor = NeonGreen,
                    uncheckedColor = ElectricCyan,
                    checkmarkColor = Color.Black
                )
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = DarkSlateElevated
                    ) {
                        Text(
                            text = task.subjectTag.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = subjectColor(task.subjectTag),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = priorityBg
                    ) {
                        Text(
                            text = priorityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = FocusShieldIcons.Alarm,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isCompleted) TextMuted else TextPrimary,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pomodoros ${task.completedPomodoros}/${task.estimatedPomodoros} • ${task.recurrenceRule} • ${SpacedRepetitionScheduler.stageLabel(task.spacedRepetitionStage)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskV2EditorDialog(
    initialTask: StudyTaskEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, Int, Int, String, Int, Int) -> Unit
) {
    val initialTime = initialTask?.scheduledTimeEpochMillis?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
    }

    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var tag by remember { mutableStateOf(initialTask?.subjectTag ?: "DAA") }
    var priority by remember { mutableIntStateOf(initialTask?.priority ?: StudyTaskEntity.PRIORITY_MEDIUM) }
    var pomodoros by remember { mutableIntStateOf(initialTask?.estimatedPomodoros ?: 2) }
    var recurrence by remember { mutableStateOf(initialTask?.recurrenceRule ?: StudyTaskEntity.RECURRENCE_DAILY) }
    var hour by remember { mutableIntStateOf(initialTime?.hour ?: 19) }
    var minute by remember { mutableIntStateOf(initialTime?.minute ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSlate,
        title = { Text(if (initialTask == null) "New Study Task" else "Edit Study Task", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DAA", "DBMS", "DA", "COI", "Coding").forEach { s ->
                        FilterChip(
                            selected = tag.equals(s, true),
                            onClick = { tag = s },
                            label = { Text(s) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "Low", 2 to "Medium", 3 to "Critical").forEach { (p, label) ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(label) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        StudyTaskEntity.RECURRENCE_NONE,
                        StudyTaskEntity.RECURRENCE_DAILY,
                        StudyTaskEntity.RECURRENCE_WEEKDAYS,
                        StudyTaskEntity.RECURRENCE_CUSTOM_DAYS
                    ).forEach { r ->
                        FilterChip(
                            selected = recurrence == r,
                            onClick = { recurrence = r },
                            label = { Text(r) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Alarm ${String.format(Locale.US, "%02d:%02d", hour, minute)}", color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1h") }
                        OutlinedButton(onClick = { minute = (minute + 15) % 60 }) { Text("+15m") }
                        OutlinedButton(onClick = { pomodoros = (pomodoros % 6) + 1 }) { Text("${pomodoros}P") }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initialTask?.id ?: 0L, title, tag, priority, pomodoros, recurrence, hour, minute) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color.Black)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
