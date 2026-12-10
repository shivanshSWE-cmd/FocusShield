package com.shivansh.focusshield.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.LockEngine
import com.shivansh.focusshield.ui.components.CountdownRing
import com.shivansh.focusshield.ui.components.SproutMascot
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.MutedSkyDim
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmCoralDim
import com.shivansh.focusshield.ui.theme.WarmSlate
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.categoryColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: FocusShieldViewModel,
    onGoToSetup: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.homeState.collectAsState()
    var showAddTask by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = DeepCharcoal,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTask = true },
                containerColor = SoftSageGreen,
                contentColor = Color(0xFF0E1710)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Task or Quick Reminder")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepCharcoal)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.isShieldHealthy) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = WarmCoralDim,
                        border = BorderStroke(1.dp, WarmCoral)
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
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarmCoral, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Enable Accessibility & Overlay in Shield Setup.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                            TextButton(onClick = onGoToSetup) {
                                Text("Setup", color = SoftSageGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Sprout Companion + 12:00 Countdown Ring Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SproutMascot(
                            mood = state.sproutMood,
                            growthStatus = state.plantGrowth,
                            growthProgress = state.lockProgress
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = DeepCharcoal,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "${state.reelsTodayCount}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (state.reelsTodayCount >= 20) WarmCoral else MutedSkyBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Reels / Shorts Today",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = DeepCharcoal,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = LockEngine.formatMinutes(state.plantGrowth.todayStudyMinutes),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SoftSageGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Studied Today",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        CountdownRing(
                            isLockActive = state.isLockActive,
                            remainingMillis = state.remainingMillis,
                            progress = state.lockProgress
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
                                    viewModel.start12MinLock(state.tasks.firstOrNull { !it.isCompleted })
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isLockActive) WarmCoral else SoftSageGreen,
                                contentColor = Color(0xFF0E1710)
                            )
                        ) {
                            Icon(
                                imageVector = if (state.isLockActive) Icons.Rounded.Lock else FocusShieldIcons.SproutLeaf,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.isLockActive) "Open Lock Screen" else "Start 12-Min Lock",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (state.allowedSingleAppName.isNotBlank()) {
                            Text(
                                text = "Allowed during lock: Phone Calls + ${state.allowedSingleAppName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSkyBlue
                            )
                        } else {
                            Text(
                                text = "Allowed during lock: Phone Calls (pick 1 utility app in Shield Setup)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Today's Study, Coding & Quick Reminders
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Study & Quick Reminders",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    val pendingCount = state.tasks.count { !it.isCompleted }
                    Text(
                        text = "$pendingCount pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSkyBlue
                    )
                }
            }

            if (state.tasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = WarmSlate,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("All clear for today", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Tap + to add a Study/Coding task or quick +5m / +10m / +15m reminder.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(items = state.tasks, key = { it.id }) { task ->
                    CalmTaskRow(
                        task = task,
                        onToggle = { viewModel.toggleTaskCompleted(task) },
                        onDelete = { viewModel.deleteTask(task) }
                    )
                }
            }
        }
    }

    if (showAddTask) {
        QuickTaskReminderDialog(
            onDismiss = { showAddTask = false },
            onSave = { title, category, quickMin, customHour, customMin ->
                viewModel.addQuickTask(title, category, quickMin, customHour, customMin)
                showAddTask = false
            }
        )
    }
}

@Composable
private fun CalmTaskRow(
    task: StudyTaskEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val catColor = categoryColor(task.category)
    val timeText = task.scheduledTimeEpochMillis?.let {
        val lt = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
        String.format(Locale.US, "%02d:%02d", lt.hour, lt.minute)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarmSlate,
        border = BorderStroke(1.dp, if (task.isCompleted) SoftSageDim else SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = SoftSageGreen,
                    uncheckedColor = MutedSkyBlue,
                    checkmarkColor = DeepCharcoal
                )
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = WarmSlateElevated
                    ) {
                        Text(
                            text = task.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (timeText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = FocusShieldIcons.AlarmClock,
                                contentDescription = null,
                                tint = MutedSkyBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(timeText, style = MaterialTheme.typography.labelMedium, color = MutedSkyBlue)
                        }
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
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTaskReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, quickMinutes: Int?, customHour: Int?, customMin: Int?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(StudyTaskEntity.CATEGORY_STUDY) }
    var reminderMode by remember { mutableStateOf("NONE") } // NONE | 5 | 10 | 15 | CUSTOM
    var customHour by remember { mutableIntStateOf(20) }
    var customMinute by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlate,
        title = { Text("Add Task or Quick Reminder", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What are you working on?") },
                    placeholder = { Text("e.g., Solve 2 DP problems") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoftSageGreen,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        StudyTaskEntity.CATEGORY_STUDY,
                        StudyTaskEntity.CATEGORY_CODING,
                        StudyTaskEntity.CATEGORY_REMINDER
                    ).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftSageDim,
                                selectedLabelColor = SoftSageGreen
                            )
                        )
                    }
                }

                Text("Quick Nudge Timer", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "NONE" to "No Alarm",
                        "5" to "+5 min",
                        "10" to "+10 min",
                        "15" to "+15 min",
                        "CUSTOM" to "Custom"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = reminderMode == key,
                            onClick = { reminderMode = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MutedSkyDim,
                                selectedLabelColor = MutedSkyBlue
                            )
                        )
                    }
                }

                if (reminderMode == "CUSTOM") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Time: ${String.format(Locale.US, "%02d:%02d", customHour, customMinute)}",
                            color = MutedSkyBlue
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { customHour = (customHour + 1) % 24 }) { Text("+1h") }
                            OutlinedButton(onClick = { customMinute = (customMinute + 15) % 60 }) { Text("+15m") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val quickMin = reminderMode.toIntOrNull()
                    val cHour = if (reminderMode == "CUSTOM") customHour else null
                    val cMin = if (reminderMode == "CUSTOM") customMinute else null
                    onSave(title, category, quickMin, cHour, cMin)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SoftSageGreen, contentColor = DeepCharcoal)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
