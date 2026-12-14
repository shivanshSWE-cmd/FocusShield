package com.shivansh.focusshield.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivansh.focusshield.data.local.DailyStatEntity
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.LockEngine
import com.shivansh.focusshield.ui.components.SproutMascot
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.MutedSteelDim
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.SubtleMutedText
import com.shivansh.focusshield.ui.theme.TabularMetricStyle
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import com.shivansh.focusshield.ui.theme.categoryColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecallAndInsightsScreen(
    viewModel: FocusShieldViewModel,
    initialSubTab: Int = 0 // 0 = Active Recall Deck, 1 = Insights & JOMO Recap
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val recallState by viewModel.recallState.collectAsState()
    val report by viewModel.dayReportState.collectAsState()
    val cognitiveState by viewModel.cognitiveState.collectAsState()

    var subTab by remember { mutableIntStateOf(initialSubTab) }
    LaunchedEffect(initialSubTab) { subTab = initialSubTab }

    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ImportantQuestionEntity?>(null) }
    var flipMode by remember { mutableStateOf(false) }
    var cardIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDayReport()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Scaffold(
        containerColor = MatteObsidian,
        floatingActionButton = {
            if (subTab == 0 && !flipMode) {
                FloatingActionButton(
                    onClick = {
                        editingItem = null
                        showEditor = true
                    },
                    containerColor = CalmSageGreen,
                    contentColor = MatteObsidian
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Important Question")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MatteObsidian)
                .padding(innerPadding)
        ) {
            // Sub-Navigation Segmented Bar (Active Recall | Insights | Cognitive & IQ)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Active Recall", "Insights", "Cognitive & IQ").forEachIndexed { idx, label ->
                    val selected = subTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                subTab = idx
                                if (idx == 1) viewModel.refreshDayReport()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CalmSageDim else WarmSlateSurface,
                        border = BorderStroke(1.dp, if (selected) CalmSageGreen else SubtleBorder)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) CalmSageGreen else MutedCoolGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
            }

            if (subTab == 2) {
                CognitiveAssessmentScreen(state = cognitiveState, viewModel = viewModel)
            } else if (subTab == 0) {
                if (flipMode && recallState.questions.isNotEmpty()) {
                    val item = recallState.questions[cardIndex % recallState.questions.size]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RECALL PRACTICE • ${(cardIndex % recallState.questions.size) + 1} / ${recallState.questions.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSteelBlue
                            )
                            TextButton(onClick = { flipMode = false }) {
                                Text("Back to Deck", color = MutedCoolGray)
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clickable { revealed = !revealed },
                            shape = RoundedCornerShape(20.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, if (revealed) CalmSageGreen else SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (revealed) "ANSWER" else item.category.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (revealed) CalmSageGreen else categoryColor(item.category)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = if (revealed) item.answer else item.question,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AlabasterText,
                                    textAlign = TextAlign.Center
                                )
                                if (revealed && item.revisionNote.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Note: ${item.revisionNote}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSteelBlue,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(
                                    text = if (revealed) "Tap card to see question" else "Tap card to reveal answer",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SubtleMutedText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.markQuestionReviewAgain(item)
                                    revealed = false
                                    cardIndex = (cardIndex + 1) % recallState.questions.size
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, WarmSandAmber)
                            ) {
                                Text("Review Again", color = WarmSandAmber)
                            }
                            Button(
                                onClick = {
                                    viewModel.markQuestionGotIt(item)
                                    revealed = false
                                    cardIndex = (cardIndex + 1) % recallState.questions.size
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                            ) {
                                Text("Got It (+5 XP)", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("ALL", StudyTaskEntity.CATEGORY_STUDY, StudyTaskEntity.CATEGORY_CODING).forEach { cat ->
                                    FilterChip(
                                        selected = recallState.categoryFilter == cat,
                                        onClick = { viewModel.setRecallFilter(cat) },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CalmSageDim,
                                            selectedLabelColor = CalmSageGreen
                                        )
                                    )
                                }
                                FilterChip(
                                    selected = recallState.starredOnly,
                                    onClick = { viewModel.toggleStarredOnly() },
                                    label = { Text("Starred") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MutedSteelDim,
                                        selectedLabelColor = MutedSteelBlue
                                    )
                                )
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    cardIndex = 0
                                    revealed = false
                                    flipMode = true
                                },
                                enabled = recallState.questions.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                            ) {
                                Text("Start Active Recall Session (${recallState.questions.size})", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        items(items = recallState.questions, key = { it.id }) { item ->
                            ImportantQuestionCard(
                                item = item,
                                onToggleStar = { viewModel.toggleQuestionStar(item) },
                                onEdit = {
                                    editingItem = item
                                    showEditor = true
                                },
                                onDelete = { viewModel.deleteQuestion(item) }
                            )
                        }
                    }
                }
            } else {
                // Insights & JOMO Recap View
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // IQ & Cognitive Benchmark Card directly in Insights
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { subTab = 2 },
                            shape = RoundedCornerShape(16.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("IQ & COGNITIVE BENCHMARK", style = MaterialTheme.typography.labelMedium, color = CalmSageGreen)
                                    Text(
                                        text = "Sharpness Index ${cognitiveState.sharpnessIndex}/100 • Dual ${cognitiveState.nBackLevel}-Back",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AlabasterText
                                    )
                                    Text(
                                        text = "35-item timed test, PDF report & Mensa challenge ->",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedCoolGray
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SproutMascot(
                                    mood = report.sproutMood,
                                    growthStatus = report.plantGrowth,
                                    mascotSize = 110.dp,
                                    captionOverride = "JOMO Sanctuary: ${report.verdict.sproutMoodLabel}"
                                )
                                Text(
                                    text = report.verdict.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CalmSageGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = report.verdict.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedCoolGray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // JOMO Core Daily Metrics
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InsightMetricTile(
                                label = "Study Time",
                                value = LockEngine.formatMinutes(report.verdict.studyMinutesToday),
                                accent = CalmSageGreen,
                                modifier = Modifier.weight(1f)
                            )
                            InsightMetricTile(
                                label = "Doomscroll",
                                value = LockEngine.formatMinutes(report.usageSummary.totalScrollingMinutes),
                                accent = WarmSandAmber,
                                modifier = Modifier.weight(1f)
                            )
                            InsightMetricTile(
                                label = "Screen Time",
                                value = if (report.usageSummary.hasUsagePermission) {
                                    LockEngine.formatMinutes(report.usageSummary.totalPhoneScreenMinutes)
                                } else "--",
                                accent = MutedSteelBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InsightMetricTile(
                                label = "Urges Resisted",
                                value = "${report.verdict.urgesResistedToday}",
                                accent = CalmSageGreen,
                                modifier = Modifier.weight(1f)
                            )
                            InsightMetricTile(
                                label = "Reels / Shorts",
                                value = "${report.verdict.reelsToday}",
                                accent = WarmSandAmber,
                                modifier = Modifier.weight(1f)
                            )
                            InsightMetricTile(
                                label = "Tree Health",
                                value = "${report.verdict.treeHealth}%",
                                accent = MutedSteelBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 7-Day Stacked Bar Chart (Reclaimed Study Time vs Scroll Time)
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "7-DAY STUDY VS. SCROLL BALANCE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CalmSageGreen
                                )
                                WeeklyStackedChart(stats = report.weeklyStats)
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    LegendDot(label = "Reclaimed Study", color = CalmSageGreen)
                                    LegendDot(label = "Scroll Time", color = WarmSandAmber)
                                }
                            }
                        }
                    }

                    // 24-Hour Urge Heatmap
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = WarmSlateSurface,
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "24-HOUR URGE HEATMAP (TODAY)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmSandAmber
                                )
                                HourlyUrgeHeatmap(hourlyCounts = report.todayHourlyUrges)
                                Text(
                                    text = "Brighter sand blocks mark hours with more Reels/Shorts temptations or Mindful Pauses.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedCoolGray
                                )
                            }
                        }
                    }

                    if (!report.usageSummary.hasUsagePermission) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = WarmSlateSurface,
                                border = BorderStroke(1.dp, WarmSandAmber)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Grant Usage Access for Full Screen-Time Telemetry",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AlabasterText
                                    )
                                    Button(
                                        onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                                    ) {
                                        Text("Open Usage Access Settings", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else if (report.usageSummary.topAppUsageMinutes.isNotEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = WarmSlateSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "TODAY'S APP BREAKDOWN",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSteelBlue
                                    )
                                    val maxMin = report.usageSummary.topAppUsageMinutes.maxOf { it.second }.coerceAtLeast(1)
                                    report.usageSummary.topAppUsageMinutes.forEach { (appName, mins) ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(appName, style = MaterialTheme.typography.bodyMedium, color = AlabasterText)
                                                Text(LockEngine.formatMinutes(mins), style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                                            }
                                            LinearProgressIndicator(
                                                progress = { (mins.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = MutedSteelBlue,
                                                trackColor = WarmSlateElevated
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        QuestionEditorDialog(
            initial = editingItem,
            onDismiss = { showEditor = false },
            onSave = { id, cat, q, a, note, starred ->
                viewModel.saveImportantQuestion(id, cat, q, a, note, starred)
                showEditor = false
            }
        )
    }
}

@Composable
private fun InsightMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(text = value, style = TabularMetricStyle, color = accent)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
        }
    }
}

@Composable
private fun WeeklyStackedChart(stats: List<DailyStatEntity>) {
    val today = LocalDate.now()
    val byDay = stats.associateBy { it.dayEpochKey }
    val days = (6 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val stat = byDay[date.toEpochDay()]
        Triple(
            date.dayOfWeek.name.take(2),
            stat?.focusMinutes ?: 0,
            stat?.doomscrollMinutes ?: 0
        )
    }
    val maxTotal = days.maxOf { it.second + it.third }.coerceAtLeast(30)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
        ) {
            val colWidth = size.width / 7f
            val barWidth = (colWidth * 0.48f).coerceAtMost(28.dp.toPx())
            days.forEachIndexed { idx, (_, studyMin, scrollMin) ->
                val x = idx * colWidth + (colWidth - barWidth) / 2f
                val studyH = (studyMin.toFloat() / maxTotal.toFloat()) * (size.height - 6.dp.toPx())
                val scrollH = (scrollMin.toFloat() / maxTotal.toFloat()) * (size.height - 6.dp.toPx())

                // Subtle background slot
                drawRoundRect(
                    color = MatteObsidian,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                // Bottom segment: Calm Sage Study Time
                if (studyH > 0f) {
                    drawRoundRect(
                        color = CalmSageGreen,
                        topLeft = Offset(x, size.height - studyH),
                        size = Size(barWidth, studyH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                // Top segment: Warm Sand Scroll Time
                if (scrollH > 0f) {
                    drawRoundRect(
                        color = WarmSandAmber,
                        topLeft = Offset(x, (size.height - studyH - scrollH).coerceAtLeast(0f)),
                        size = Size(barWidth, scrollH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            days.forEach { (dayLabel, _, _) ->
                Text(dayLabel, style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
            }
        }
    }
}

@Composable
private fun HourlyUrgeHeatmap(hourlyCounts: List<Int>) {
    val maxCount = hourlyCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            val cellGap = 3.dp.toPx()
            val cellWidth = (size.width - cellGap * 23f) / 24f
            for (h in 0 until 24) {
                val count = hourlyCounts.getOrElse(h) { 0 }
                val ratio = if (count == 0) 0f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.25f, 1f)
                val color = if (count == 0) WarmSlateElevated else WarmSandAmber.copy(alpha = 0.30f + 0.70f * ratio)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(h * (cellWidth + cellGap), 0f),
                    size = Size(cellWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00h", "06h", "12h", "18h", "23h").forEach { label ->
                Text(label, style = MaterialTheme.typography.labelMedium, color = SubtleMutedText)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(9.dp)) {
            drawCircle(color = color)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
    }
}

@Composable
private fun ImportantQuestionCard(
    item: ImportantQuestionEntity,
    onToggleStar: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, if (item.isStarred) CalmSageDim else SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.category} • Reviewed ${item.timesReviewed}x • Mastered ${item.masteredCount}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = categoryColor(item.category)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            imageVector = FocusShieldIcons.StarOutline,
                            contentDescription = "Star",
                            tint = if (item.isStarred) CalmSageGreen else SubtleMutedText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = MutedCoolGray, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MutedCoolGray, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(text = item.question, style = MaterialTheme.typography.titleMedium, color = AlabasterText)
            Text(text = item.answer, style = MaterialTheme.typography.bodyMedium, color = CalmSageGreen)
            if (item.revisionNote.isNotBlank()) {
                Text(text = "Note: ${item.revisionNote}", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditorDialog(
    initial: ImportantQuestionEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, Boolean) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: StudyTaskEntity.CATEGORY_STUDY) }
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var answer by remember { mutableStateOf(initial?.answer ?: "") }
    var note by remember { mutableStateOf(initial?.revisionNote ?: "") }
    var starred by remember { mutableStateOf(initial?.isStarred ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlateSurface,
        title = { Text(if (initial == null) "Save Important Question" else "Edit Question", color = AlabasterText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(StudyTaskEntity.CATEGORY_STUDY, StudyTaskEntity.CATEGORY_CODING).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                    FilterChip(
                        selected = starred,
                        onClick = { starred = !starred },
                        label = { Text(if (starred) "Starred" else "Normal") }
                    )
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Question") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("Key Answer") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Quick Revision Note (optional)") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initial?.id ?: 0L, category, question, answer, note, starred) },
                enabled = question.isNotBlank() && answer.isNotBlank(),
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
