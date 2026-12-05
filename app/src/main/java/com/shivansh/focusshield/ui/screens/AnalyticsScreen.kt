package com.shivansh.focusshield.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.ui.components.DistractionHeatmapChart
import com.shivansh.focusshield.ui.components.SubjectDistributionChart
import com.shivansh.focusshield.ui.theme.AmberAlert
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    viewModel: FocusShieldViewModel,
    onOpenHealthCheck: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.analyticsState.collectAsState()

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                }
                Toast.makeText(context, "JSON backup saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = viewModel.exportSessionsCsv()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray())
                }
                Toast.makeText(context, "CSV report saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val count = runCatching { viewModel.importBackupJson(raw) }.getOrDefault(0)
                Toast.makeText(context, "Restored $count items", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Analytics & System",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1 to "Today", 7 to "7 Days", 30 to "30 Days").forEach { (days, label) ->
                    FilterChip(
                        selected = state.rangeDays == days,
                        onClick = { viewModel.setAnalyticsRangeDays(days) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonGreenDim,
                            selectedLabelColor = NeonGreen
                        )
                    )
                }
            }
        }

        // Focus Score & Discipline Ratio
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FOCUS DISCIPLINE RATIO",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        Text(
                            text = "${state.focusScorePercent}%",
                            style = MaterialTheme.typography.displayLarge,
                            color = if (state.focusScorePercent >= 70) NeonGreen else AmberAlert
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${state.totalFocusMinutes}m focused",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeonGreen
                        )
                        Text(
                            text = "${state.totalBlockedAttempts} blocks logged",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonWarning
                        )
                    }
                }
            }
        }

        // Subject Distribution Ring & Bars
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SUBJECT DISTRIBUTION",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    SubjectDistributionChart(subjectMinutes = state.subjectMinutes)
                }
            }
        }

        // 24-Hour Distraction Heatmap
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "24-HOUR DISTRACTION HEATMAP",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonWarning
                    )
                    DistractionHeatmapChart(hourlyCounts = state.hourlyDistractions)
                }
            }
        }

        // Morning Study Proof Alarm
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Morning Study Proof Alarm",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%02d:%02d • Requires 3-card or math proof",
                                    state.morningAlarmHour,
                                    state.morningAlarmMinute
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = state.morningAlarmEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateMorningAlarm(
                                    enabled = enabled,
                                    hour = state.morningAlarmHour,
                                    minute = state.morningAlarmMinute,
                                    proofMode = state.morningAlarmProofMode
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = NeonGreen
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.updateMorningAlarm(
                                    enabled = state.morningAlarmEnabled,
                                    hour = (state.morningAlarmHour + 1) % 24,
                                    minute = state.morningAlarmMinute,
                                    proofMode = state.morningAlarmProofMode
                                )
                            }
                        ) { Text("+1 Hr", color = TextPrimary) }
                        OutlinedButton(
                            onClick = {
                                viewModel.updateMorningAlarm(
                                    enabled = state.morningAlarmEnabled,
                                    hour = state.morningAlarmHour,
                                    minute = (state.morningAlarmMinute + 15) % 60,
                                    proofMode = state.morningAlarmProofMode
                                )
                            }
                        ) { Text("+15 Min", color = TextPrimary) }
                        OutlinedButton(
                            onClick = {
                                val nextMode = if (state.morningAlarmProofMode == FocusShieldPreferences.PROOF_MODE_FLASHCARDS) {
                                    FocusShieldPreferences.PROOF_MODE_MATH
                                } else {
                                    FocusShieldPreferences.PROOF_MODE_FLASHCARDS
                                }
                                viewModel.updateMorningAlarm(
                                    enabled = state.morningAlarmEnabled,
                                    hour = state.morningAlarmHour,
                                    minute = state.morningAlarmMinute,
                                    proofMode = nextMode
                                )
                            }
                        ) {
                            Text(state.morningAlarmProofMode, color = ElectricCyan)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(context, MorningAlarmActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Morning Proof Alarm Now", color = AmberAlert)
                    }
                }
            }
        }

        // Offline Backup & Health Check
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "OFFLINE BACKUP & ONE UI HEALTH",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportJsonLauncher.launch("focusshield-backup.json") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export JSON", color = NeonGreen) }

                        OutlinedButton(
                            onClick = { exportCsvLauncher.launch("focusshield-sessions.csv") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export CSV", color = ElectricCyan) }
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Restore from JSON Backup", color = TextPrimary) }

                    Spacer(modifier = Modifier)

                    Button(
                        onClick = onOpenHealthCheck,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Open One UI 9.0 Permission Health Check", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
