package com.shivansh.focusshield.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.domain.LockEngine
import com.shivansh.focusshield.ui.components.SproutMascot
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmSlate
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DayReportScreen(viewModel: FocusShieldViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val report by viewModel.dayReportState.collectAsState()

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDayReport()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val timeFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "How Was My Day?",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Nightly briefing delivers automatically at 9:30 PM.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Day Verdict & Sprout's Mood
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = WarmSlate,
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
                        mascotSize = 112.dp,
                        captionOverride = "Sprout's Mood: ${report.verdict.sproutMoodLabel}"
                    )
                    Text(
                        text = report.verdict.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftSageGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = report.verdict.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // 3 Core Daily Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricTile(
                    label = "Study & Coding",
                    value = LockEngine.formatMinutes(report.verdict.studyMinutesToday),
                    accent = SoftSageGreen,
                    modifier = Modifier.weight(1f)
                )
                ReportMetricTile(
                    label = "Scroll Time",
                    value = LockEngine.formatMinutes(report.usageSummary.totalScrollingMinutes),
                    accent = WarmCoral,
                    modifier = Modifier.weight(1f)
                )
                ReportMetricTile(
                    label = "Phone Screen",
                    value = if (report.usageSummary.hasUsagePermission) {
                        LockEngine.formatMinutes(report.usageSummary.totalPhoneScreenMinutes)
                    } else "--",
                    accent = MutedSkyBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricTile(
                    label = "Reels / Shorts Today",
                    value = "${report.verdict.reelsToday}",
                    accent = if (report.verdict.reelsToday >= 20) WarmCoral else MutedSkyBlue,
                    modifier = Modifier.weight(1f)
                )
                ReportMetricTile(
                    label = "Doomscroll Locks",
                    value = "${report.verdict.doomscrollLocksToday}",
                    accent = WarmCoral,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!report.usageSummary.hasUsagePermission) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, MutedSkyBlue)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Grant Usage Access for Exact Screen Time",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "UsageStatsManager needs Usage Access permission to measure total phone screen time & scrolling minutes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                            colors = ButtonDefaults.buttonColors(containerColor = MutedSkyBlue, contentColor = DeepCharcoal)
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
                    color = WarmSlate,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "TODAY'S APP SCREEN TIME (${report.verdict.doomscrollLocksToday} doomscroll locks)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSkyBlue
                        )
                        val maxMin = report.usageSummary.topAppUsageMinutes.maxOf { it.second }.coerceAtLeast(1)
                        report.usageSummary.topAppUsageMinutes.forEach { (appName, mins) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(appName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(LockEngine.formatMinutes(mins), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                }
                                LinearProgressIndicator(
                                    progress = { (mins.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MutedSkyBlue,
                                    trackColor = WarmSlateElevated
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Sprout's Daily Growth History",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        if (report.recentSessions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Text(
                        text = "No sessions recorded yet this week. Complete a 12-minute lock to grow Sprout's first root.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(items = report.recentSessions.take(15), key = { it.id }) { session ->
                val dateStr = Instant.ofEpochMilli(session.startTimeEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFormatter)
                val statusColor = when (session.status) {
                    FocusSessionEntity.STATUS_COMPLETED -> SoftSageGreen
                    FocusSessionEntity.STATUS_BROKEN_EARLY -> WarmCoral
                    else -> MutedSkyBlue
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${session.category} • ${session.actualDurationSec / 60}m",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(dateStr, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                        Text(
                            text = session.status.replace('_', ' '),
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = WarmSlate,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}
