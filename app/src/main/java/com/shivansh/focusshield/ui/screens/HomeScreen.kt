package com.shivansh.focusshield.ui.screens

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.SubtleMutedText
import com.shivansh.focusshield.ui.theme.TabularMetricStyle
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSandDim
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import com.shivansh.focusshield.ui.theme.categoryColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: FocusShieldViewModel,
    onGoToSetup: () -> Unit,
    onGoToInsights: () -> Unit,
    onGoToRecall: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.homeState.collectAsState()

    var showAddTask by remember { mutableStateOf(false) }
    var selectedSessionMin by remember { mutableIntStateOf(25) }
    var recallFlipped by remember { mutableStateOf(false) }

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
        containerColor = MatteObsidian,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTask = true },
                containerColor = CalmSageGreen,
                contentColor = MatteObsidian
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Study Task or Reminder")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MatteObsidian)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Gamification Bar: Streak Flame (tnum), Focus XP Pill, & Progression Tier Badge
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TopStatBadge(
                        label = "${state.plantGrowth.streakDays}d Streak",
                        accent = WarmSandAmber,
                        containerColor = WarmSandDim
                    )
                    TopStatBadge(
                        label = "${state.plantGrowth.focusXpTotal} XP",
                        accent = CalmSageGreen,
                        containerColor = CalmSageDim
                    )
                    TopStatBadge(
                        label = "IQ Index ${state.cognitiveSharpnessIndex}",
                        accent = CalmSageGreen,
                        containerColor = CalmSageDim
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TopStatBadge(
                        label = state.plantGrowth.tierName,
                        accent = MutedSteelBlue,
                        containerColor = WarmSlateElevated
                    )
                }
            }

            if (!state.isShieldHealthy) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = WarmSandDim,
                        border = BorderStroke(1.dp, WarmSandAmber)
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
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarmSandAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Enable Accessibility & Overlay in Shield to guard Reels/Shorts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlabasterText
                                )
                            }
                            TextButton(onClick = onGoToSetup) {
                                Text("Setup", color = CalmSageGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Morning "Yesterday's Review" Card
            state.morningRecap?.let { recap ->
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                        shape = RoundedCornerShape(16.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "MORNING RECAP • SCORE ${recap.netFocusScore}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CalmSageGreen
                                )
                                IconButton(
                                    onClick = { viewModel.dismissMorningRecap() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MutedCoolGray, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = recap.headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = AlabasterText
                            )
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.dismissMorningRecap()
                                    viewModel.startPresentSession(
                                        durationMinutes = selectedSessionMin,
                                        beastMode = state.beastModeSelected,
                                        task = state.tasks.firstOrNull { !it.isCompleted }
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                            ) {
                                Text("Start Today's First Present Session", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Centerpiece Hero: Evolving 5-Stage Tree Companion + Focus vs. Scroll Ring + Present Sessions
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = WarmSlateSurface,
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

                        CountdownRing(
                            isLockActive = state.isLockActive,
                            remainingMillis = state.remainingMillis,
                            progress = state.lockProgress,
                            idleDurationLabel = String.format(Locale.US, "%02d:00", selectedSessionMin),
                            focusVsScrollRatio = state.focusVsScrollRatio,
                            beastModeActive = state.activeBeastMode
                        )

                        if (!state.isLockActive) {
                            // Duration Chips + Beast Mode Toggle Pill
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(12, 15, 25, 45, 60).forEach { mins ->
                                    FilterChip(
                                        selected = selectedSessionMin == mins,
                                        onClick = { selectedSessionMin = mins },
                                        label = { Text("${mins}m", style = MaterialTheme.typography.labelMedium) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CalmSageDim,
                                            selectedLabelColor = CalmSageGreen
                                        )
                                    )
                                }
                                FilterChip(
                                    selected = state.beastModeSelected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setBeastModeToggle(!state.beastModeSelected)
                                    },
                                    label = {
                                        Text(
                                            text = if (state.beastModeSelected) "Beast Mode ON" else "Beast Mode",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WarmSandDim,
                                        selectedLabelColor = WarmSandAmber
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (state.isLockActive) {
                                    context.startActivity(
                                        Intent(context, LockOverlayActivity::class.java).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        }
                                    )
                                } else {
                                    viewModel.startPresentSession(
                                        durationMinutes = selectedSessionMin,
                                        beastMode = state.beastModeSelected,
                                        task = state.tasks.firstOrNull { !it.isCompleted }
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isLockActive || state.beastModeSelected) WarmSandAmber else CalmSageGreen,
                                contentColor = MatteObsidian
                            )
                        ) {
                            Icon(
                                imageVector = if (state.isLockActive) Icons.Rounded.Lock else FocusShieldIcons.SproutLeaf,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    state.isLockActive -> "Open Focus Overlay"
                                    state.beastModeSelected -> "Lock In Beast Session (${selectedSessionMin}m)"
                                    else -> "Start Present Session (${selectedSessionMin}m)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Compact Balance Metrics Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniBalanceTile(
                                value = LockEngine.formatMinutes(state.plantGrowth.todayStudyMinutes),
                                label = "Reclaimed Study",
                                valueColor = CalmSageGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MiniBalanceTile(
                                value = LockEngine.formatMinutes(state.todayScrollMinutes),
                                label = "Feed Scroll • ${state.reelsTodayCount} Reels",
                                valueColor = WarmSandAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = if (state.allowedSingleAppName.isNotBlank()) {
                                "Whitelist: Phone Calls + ${state.allowedSingleAppName}"
                            } else {
                                "Whitelist: Phone Calls (pick 1 utility app in Shield)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedCoolGray
                        )
                    }
                }
            }

            // Quick Action Row: 5m / 10m / 15m Quick Study Reminders
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = WarmSlateSurface,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "QUICK STUDY REMINDERS",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSteelBlue
                            )
                            TextButton(onClick = { showAddTask = true }) {
                                Text("Custom +", color = CalmSageGreen)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 10, 15).forEach { min ->
                                OutlinedButton(
                                    onClick = { viewModel.startQuickPresetReminder(min) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SubtleBorder)
                                ) {
                                    Text("${min}m", style = MaterialTheme.typography.labelMedium, color = AlabasterText)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Card: Urges Resisted Today + JOMO Preview + Active Recall Quick Drawer
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onGoToInsights() },
                        shape = RoundedCornerShape(16.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${state.urgesResistedToday}",
                                style = TabularMetricStyle,
                                color = CalmSageGreen
                            )
                            Text(
                                text = "Urges Resisted Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlabasterText
                            )
                            Text(
                                text = "Tap for 9:30 PM JOMO Recap ->",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedCoolGray
                            )
                        }
                    }

                    state.quickRecallQuestion?.let { card ->
                        Surface(
                            modifier = Modifier
                                .weight(1.25f)
                                .clickable { recallFlipped = !recallFlipped },
                            shape = RoundedCornerShape(16.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, if (recallFlipped) CalmSageGreen else SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (recallFlipped) "ANSWER" else "RECALL DRAWER",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSteelBlue
                                    )
                                    Text(
                                        text = "All ->",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CalmSageGreen,
                                        modifier = Modifier.clickable { onGoToRecall() }
                                    )
                                }
                                Text(
                                    text = if (recallFlipped) card.answer else card.question,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlabasterText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Pending Study & Coding Tasks
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Study & Reminder Queue",
                        style = MaterialTheme.typography.titleLarge,
                        color = AlabasterText
                    )
                    val pendingCount = state.tasks.count { !it.isCompleted }
                    Text(
                        text = "$pendingCount pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSteelBlue
                    )
                }
            }

            if (state.tasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("All clear for today", style = MaterialTheme.typography.titleMedium, color = AlabasterText)
                            Text(
                                text = "Use 5m / 10m / 15m chips or + to schedule an exact reminder.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedCoolGray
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
private fun TopStatBadge(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun MiniBalanceTile(
    value: String,
    label: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MatteObsidian,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(text = value, style = TabularMetricStyle, color = valueColor)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MutedCoolGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, if (task.isCompleted) CalmSageDim else SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = CalmSageGreen,
                    uncheckedColor = MutedSteelBlue,
                    checkmarkColor = MatteObsidian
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
                                tint = MutedSteelBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(timeText, style = MaterialTheme.typography.labelMedium, color = MutedSteelBlue)
                        }
                    }
                }
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isCompleted) SubtleMutedText else AlabasterText,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MutedCoolGray, modifier = Modifier.size(19.dp))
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
    var reminderMode by remember { mutableStateOf("NONE") }
    var customHour by remember { mutableIntStateOf(20) }
    var customMinute by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlateSurface,
        title = { Text("Add Task or Quick Reminder", color = AlabasterText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What are you studying?") },
                    placeholder = { Text("e.g., Revise DBMS normalization") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CalmSageGreen,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = AlabasterText,
                        unfocusedTextColor = AlabasterText
                    )
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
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
                                selectedContainerColor = CalmSageDim,
                                selectedLabelColor = CalmSageGreen
                            )
                        )
                    }
                }

                Text("Quick Nudge Timer", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "NONE" to "No Alarm",
                        "5" to "+5m",
                        "10" to "+10m",
                        "15" to "+15m",
                        "CUSTOM" to "Custom"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = reminderMode == key,
                            onClick = { reminderMode = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CalmSageDim,
                                selectedLabelColor = CalmSageGreen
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
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSteelBlue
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
                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedCoolGray) }
        }
    )
}
