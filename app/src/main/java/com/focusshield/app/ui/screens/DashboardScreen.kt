package com.focusshield.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import com.focusshield.app.ui.theme.FocusShieldIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusshield.app.data.local.StudyTaskEntity
import com.focusshield.app.ui.components.CountdownRing
import com.focusshield.app.ui.components.StudyTaskCard
import com.focusshield.app.ui.components.TaskEditorDialog
import com.focusshield.app.ui.theme.CrimsonDim
import com.focusshield.app.ui.theme.CrimsonWarning
import com.focusshield.app.ui.theme.DarkSlate
import com.focusshield.app.ui.theme.ElectricCyan
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.PitchBlack
import com.focusshield.app.ui.theme.SlateBorder
import com.focusshield.app.ui.theme.TextPrimary
import com.focusshield.app.ui.theme.TextSecondary
import com.focusshield.app.ui.viewmodel.DashboardViewModel

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenHealthCheck: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()

    var showEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }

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
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add Study Task")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(PitchBlack)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isAccessibilityReady || !state.isOverlayReady) {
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
                                    text = "Accessibility or Overlay shield is off.",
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

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = DarkSlate,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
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
                                    viewModel.startManual12MinLock()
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
                                text = if (state.isLockActive) {
                                    "Open Lock Shield View"
                                } else {
                                    "Lock Scrolling (12:00)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatPill(
                                label = "Locks Today",
                                value = state.todayCompletedLocks.toString(),
                                accent = NeonGreen,
                                modifier = Modifier.weight(1f)
                            )
                            StatPill(
                                label = "Doomscrolls Stopped",
                                value = state.todayDoomscrollInterventions.toString(),
                                accent = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Study Checklist",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    val remainingCount = state.tasks.count { !it.isCompleted }
                    Text(
                        text = "$remainingCount pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }

            if (state.tasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkSlate,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No study tasks scheduled",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Tap + to add DAA, DBMS, Data Analytics, Constitution, or coding practice reminders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(
                    items = state.tasks,
                    key = { it.id }
                ) { task ->
                    StudyTaskCard(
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
    }

    if (showEditor) {
        TaskEditorDialog(
            initialTask = editingTask,
            onDismiss = { showEditor = false },
            onSave = { existingId, title, subjectTag, hour, minute, recurring ->
                viewModel.saveTask(
                    existingId = existingId,
                    title = title,
                    subjectTag = subjectTag,
                    reminderHour = hour,
                    reminderMinute = minute,
                    isDailyRecurring = recurring
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = PitchBlack,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}
