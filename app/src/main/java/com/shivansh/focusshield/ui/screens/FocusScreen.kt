package com.shivansh.focusshield.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.ui.components.CountdownRing
import com.shivansh.focusshield.ui.components.CyberCircuitCanvas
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
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    viewModel: FocusShieldViewModel,
    onOpenHealthCheck: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.focusState.collectAsState()
    var showExamDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val readyDurationText = when (state.selectedMode) {
        FocusSessionEntity.MODE_POMODORO_25_5 -> "25:00"
        FocusSessionEntity.MODE_DEEP_FLOW_50_10 -> "50:00"
        FocusSessionEntity.MODE_EXAM_COUNTDOWN_SPRINT -> "45:00"
        else -> "12:00"
    }

    val modeSubtitle = when (if (state.isLockActive) state.activeMode else state.selectedMode) {
        FocusSessionEntity.MODE_POMODORO_25_5 -> "POMODORO 25/5"
        FocusSessionEntity.MODE_DEEP_FLOW_50_10 -> "DEEP FLOW 50/10"
        FocusSessionEntity.MODE_EXAM_COUNTDOWN_SPRINT -> "EXAM SPRINT"
        else -> "ANTI-SCROLL LOCK"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.isShieldHealthy) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonDim,
                    border = BorderStroke(1.dp, CrimsonWarning)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = CrimsonWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Accessibility or Overlay shield is disabled.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                        TextButton(onClick = onOpenHealthCheck) {
                            Text("Fix", color = NeonGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Exam Countdown Sprint Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showExamDialog = true },
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EXAM SPRINT • ${state.examName.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        Text(
                            text = "${state.examDaysRemaining}d ${state.examHoursRemaining}h left • Target ${state.scaledDailyTargetMinutes / 60}h ${state.scaledDailyTargetMinutes % 60}m/day",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    if (state.penaltyMultiplier > 1) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AmberDim,
                            border = BorderStroke(1.dp, AmberAlert)
                        ) {
                            Text(
                                text = "${state.penaltyMultiplier}x PENALTY",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberAlert,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main Execution Ring + Mode Selector + Circuit Canvas
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            FocusSessionEntity.MODE_ANTI_SCROLL_LOCK to "12m Lock",
                            FocusSessionEntity.MODE_POMODORO_25_5 to "25m Pomo",
                            FocusSessionEntity.MODE_DEEP_FLOW_50_10 to "50m Flow",
                            FocusSessionEntity.MODE_EXAM_COUNTDOWN_SPRINT to "45m Sprint"
                        ).forEach { (mode, label) ->
                            val selected = state.selectedMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectFocusMode(mode) },
                                enabled = !state.isLockActive,
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonGreenDim,
                                    selectedLabelColor = NeonGreen,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    CountdownRing(
                        isLockActive = state.isLockActive,
                        remainingMillis = state.remainingMillis,
                        progress = state.lockProgress,
                        readyDurationText = readyDurationText,
                        modeSubtitle = modeSubtitle
                    )

                    CyberCircuitCanvas(
                        growthProgress = if (state.isLockActive) state.lockProgress else (state.todayCompletedSessions / 4f).coerceIn(0.15f, 1f),
                        hasRecentBrokenBranch = state.hasRecentBrokenBranch,
                        completedNodesCount = state.todayCompletedSessions
                    )

                    Button(
                        onClick = {
                            if (state.isLockActive) {
                                context.startActivity(
                                    Intent(context, LockOverlayActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    }
                                )
                            } else {
                                viewModel.startSelectedSession()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isLockActive) CrimsonWarning else NeonGreen,
                            contentColor = if (state.isLockActive) Color.White else Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = if (state.isLockActive) Icons.Rounded.Lock else FocusShieldIcons.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (state.isLockActive) "OPEN ACTIVE LOCK SHIELD" else "ENGAGE LOCK",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricBox(
                            label = "Focused Today",
                            value = "${state.todayFocusedMinutes}m",
                            color = NeonGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBox(
                            label = "Nodes Grown",
                            value = state.todayCompletedSessions.toString(),
                            color = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Active Task Selector Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "LINKED STUDY TASK",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    if (state.pendingTasks.isEmpty()) {
                        Text(
                            text = "No pending tasks. Add one in the Tasks tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        state.pendingTasks.take(4).forEach { task ->
                            val isChosen = task.id == state.selectedTaskId ||
                                (state.selectedTaskId == 0L && task == state.pendingTasks.first())
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectActiveTask(task.id) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isChosen) DarkSlateElevated else PitchBlack,
                                border = BorderStroke(1.dp, if (isChosen) NeonGreen else SlateBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "[${task.subjectTag}] ${task.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${task.completedPomodoros}/${task.estimatedPomodoros}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isChosen) NeonGreen else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExamDialog) {
        ExamSprintDialog(
            initialName = state.examName,
            initialDays = state.examDaysRemaining.toInt().coerceAtLeast(1),
            initialTargetMin = state.scaledDailyTargetMinutes,
            onDismiss = { showExamDialog = false },
            onSave = { name, days, targetMin ->
                viewModel.updateExamSprint(name, days, targetMin)
                showExamDialog = false
            }
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = PitchBlack,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun ExamSprintDialog(
    initialName: String,
    initialDays: Int,
    initialTargetMin: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var daysStr by remember { mutableStateOf(initialDays.toString()) }
    var targetStr by remember { mutableStateOf(initialTargetMin.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSlate,
        title = { Text("Configure Exam Sprint", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exam / Goal Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = daysStr,
                    onValueChange = { daysStr = it.filter(Char::isDigit) },
                    label = { Text("Days Remaining") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = targetStr,
                    onValueChange = { targetStr = it.filter(Char::isDigit) },
                    label = { Text("Base Daily Target (minutes)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        daysStr.toIntOrNull() ?: 14,
                        targetStr.toIntOrNull() ?: 240
                    )
                },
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
