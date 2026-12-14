package com.shivansh.focusshield.ui.screens

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.data.local.IqReportEntity
import com.shivansh.focusshield.domain.AssessmentItemResponse
import com.shivansh.focusshield.domain.CognitiveDomain
import com.shivansh.focusshield.domain.CognitiveGenerator
import com.shivansh.focusshield.domain.PdfReportExporter
import com.shivansh.focusshield.domain.PsychometricScorer
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.components.DualNBackExercise
import com.shivansh.focusshield.ui.components.PolyominoRotationExercise
import com.shivansh.focusshield.ui.components.ProgressiveMatrixExercise
import com.shivansh.focusshield.ui.components.ReverseOpSpanExercise
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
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
import com.shivansh.focusshield.ui.viewmodel.CognitiveUiState
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class CognitiveScreenMode {
    HUB,
    DRILL_MATRIX,
    DRILL_NBACK,
    DRILL_OP_SPAN,
    DRILL_ROTATION,
    FULL_IQ_TEST
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CognitiveAssessmentScreen(
    state: CognitiveUiState,
    viewModel: FocusShieldViewModel
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(CognitiveScreenMode.HUB) }
    var drillSeed by remember { mutableLongStateOf(CognitiveGenerator.nextSeed(state.sharpnessIndex)) }
    var lastFeedback by remember { mutableStateOf<String?>(null) }

    // 35-Item Standardized Assessment State (25-minute countdown)
    var testCandidateName by remember { mutableStateOf(state.defaultCandidateName) }
    var testItemIndex by remember { mutableIntStateOf(0) }
    var testRemainingSec by remember { mutableIntStateOf(25 * 60) }
    var testResponses by remember { mutableStateOf<List<AssessmentItemResponse>>(emptyList()) }
    var testItemSeed by remember { mutableLongStateOf(CognitiveGenerator.nextSeed()) }
    var showMensaScoreDialog by remember { mutableStateOf(false) }

    LaunchedEffect(mode) {
        if (mode == CognitiveScreenMode.FULL_IQ_TEST) {
            while (mode == CognitiveScreenMode.FULL_IQ_TEST && testRemainingSec > 0) {
                delay(1000L)
                testRemainingSec -= 1
                if (testRemainingSec == 0) {
                    viewModel.submitFullIqAssessment(
                        candidateName = testCandidateName,
                        responses = testResponses,
                        durationSec = (25 * 60) - testRemainingSec
                    )
                    lastFeedback = "25:00 timer expired — psychometric report saved!"
                    mode = CognitiveScreenMode.HUB
                }
            }
        }
    }

    when (mode) {
        CognitiveScreenMode.DRILL_MATRIX -> {
            val puzzle = remember(drillSeed) {
                CognitiveGenerator.generateProgressiveMatrix(seed = drillSeed, difficultyTier = 2)
            }
            DrillContainer(
                title = "Progressive Matrix (Fluid Reasoning)",
                onBack = { mode = CognitiveScreenMode.HUB },
                content = {
                    ProgressiveMatrixExercise(
                        puzzle = puzzle,
                        showRuleHint = true,
                        onOptionSelected = { correct, latencyMs ->
                            viewModel.recordCognitivePractice(CognitiveDomain.MATRIX_REASONING, 2, correct, latencyMs)
                            lastFeedback = if (correct) "Matrix solved (+25 XP) in ${latencyMs / 1000}s." else "Incorrect — new procedural matrix ready."
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                        }
                    )
                }
            )
        }

        CognitiveScreenMode.DRILL_NBACK -> {
            val session = remember(drillSeed, state.nBackLevel) {
                CognitiveGenerator.generateDualNBack(seed = drillSeed, nBackLevel = state.nBackLevel)
            }
            DrillContainer(
                title = "Adaptive Dual ${state.nBackLevel}-Back (Working Memory)",
                onBack = { mode = CognitiveScreenMode.HUB },
                content = {
                    DualNBackExercise(
                        session = session,
                        onCompleted = { acc, avgLat ->
                            viewModel.completeDualNBackPractice(acc, avgLat)
                            val pct = (acc * 100).toInt()
                            lastFeedback = "Dual N-Back finished ($pct% accuracy). Level auto-calibrated."
                            mode = CognitiveScreenMode.HUB
                        }
                    )
                }
            )
        }

        CognitiveScreenMode.DRILL_OP_SPAN -> {
            val puzzle = remember(drillSeed) {
                CognitiveGenerator.generateReverseOperationSpan(seed = drillSeed, difficultyTier = 2)
            }
            DrillContainer(
                title = "Reverse Operation Span (Executive Control)",
                onBack = { mode = CognitiveScreenMode.HUB },
                content = {
                    ReverseOpSpanExercise(
                        puzzle = puzzle,
                        onCompleted = { success, latencyMs ->
                            viewModel.recordCognitivePractice(CognitiveDomain.REVERSE_OP_SPAN, 2, success, latencyMs)
                            lastFeedback = if (success) "Reverse recall accurate (+25 XP)!" else "Sequence mismatch — try a fresh sequence."
                            mode = CognitiveScreenMode.HUB
                        }
                    )
                }
            )
        }

        CognitiveScreenMode.DRILL_ROTATION -> {
            val puzzle = remember(drillSeed) {
                CognitiveGenerator.generatePolyominoRotation(seed = drillSeed, difficultyTier = 3)
            }
            DrillContainer(
                title = "Mental Polyomino Rotation (Spatial)",
                onBack = { mode = CognitiveScreenMode.HUB },
                content = {
                    PolyominoRotationExercise(
                        puzzle = puzzle,
                        onOptionSelected = { correct, latencyMs ->
                            viewModel.recordCognitivePractice(CognitiveDomain.SPATIAL_ROTATION, 3, correct, latencyMs)
                            lastFeedback = if (correct) "Spatial rotation accurate (+25 XP)!" else "Mirrored chirality trap — generating fresh block."
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                        }
                    )
                }
            )
        }

        CognitiveScreenMode.FULL_IQ_TEST -> {
            val totalItems = 35
            val tier = ((testItemIndex / 7) + 1).coerceIn(1, 5)
            val isMatrix = (testItemIndex % 2 == 0)
            val mins = testRemainingSec / 60
            val secs = testRemainingSec % 60

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MatteObsidian),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ITEM ${testItemIndex + 1} OF $totalItems (TIER $tier)",
                                style = MaterialTheme.typography.labelMedium,
                                color = CalmSageGreen
                            )
                            Text(
                                text = String.format(Locale.US, "%02d:%02d LEFT", mins, secs),
                                style = TabularMetricStyle,
                                color = WarmSandAmber
                            )
                        }
                        OutlinedButton(onClick = { mode = CognitiveScreenMode.HUB }) {
                            Text("Abort", color = MutedCoolGray)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (testItemIndex + 1).toFloat() / totalItems.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = CalmSageGreen,
                        trackColor = WarmSlateElevated
                    )
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            val onAnswer: (Boolean, Long) -> Unit = { correct, latencyMs ->
                                val dom = if (isMatrix) CognitiveDomain.MATRIX_REASONING else CognitiveDomain.SPATIAL_ROTATION
                                val updated = testResponses + AssessmentItemResponse(dom, tier, correct, latencyMs)
                                testResponses = updated
                                if (testItemIndex + 1 >= totalItems) {
                                    viewModel.submitFullIqAssessment(
                                        candidateName = testCandidateName,
                                        responses = updated,
                                        durationSec = (25 * 60) - testRemainingSec
                                    )
                                    lastFeedback = "35-item Psychometric Report generated!"
                                    mode = CognitiveScreenMode.HUB
                                } else {
                                    testItemIndex += 1
                                    testItemSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex + testItemIndex)
                                }
                            }

                            if (isMatrix) {
                                val p = remember(testItemSeed) {
                                    CognitiveGenerator.generateProgressiveMatrix(seed = testItemSeed, difficultyTier = tier)
                                }
                                ProgressiveMatrixExercise(puzzle = p, showRuleHint = false, onOptionSelected = onAnswer)
                            } else {
                                val p = remember(testItemSeed) {
                                    CognitiveGenerator.generatePolyominoRotation(seed = testItemSeed, difficultyTier = tier)
                                }
                                PolyominoRotationExercise(puzzle = p, onOptionSelected = onAnswer)
                            }
                        }
                    }
                }
            }
        }

        CognitiveScreenMode.HUB -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MatteObsidian),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                lastFeedback?.let { msg ->
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = CalmSageDim,
                            border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlabasterText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Readiness & Sharpness Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("COGNITIVE SHARPNESS INDEX", style = MaterialTheme.typography.labelMedium, color = CalmSageGreen)
                                    Text("${state.sharpnessIndex} / 100", style = TabularMetricStyle, color = AlabasterText)
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = WarmSandDim,
                                    border = BorderStroke(1.dp, WarmSandAmber.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "Dual N-Back Level ${state.nBackLevel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmSandAmber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Infinite procedural non-repeating drills. Solving any exercise grants +25 XP and restores Tree Companion health.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedCoolGray
                            )
                        }
                    }
                }

                // 4 Non-Repeating Brain Exercise Launchers
                item {
                    Text("Procedural Brain Exercises", style = MaterialTheme.typography.titleLarge, color = AlabasterText)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExerciseTileButton("Progressive Matrix\n(Fluid)", CalmSageGreen) {
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                            mode = CognitiveScreenMode.DRILL_MATRIX
                        }
                        ExerciseTileButton("Dual ${state.nBackLevel}-Back\n(Memory)", MutedSteelBlue) {
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                            mode = CognitiveScreenMode.DRILL_NBACK
                        }
                        ExerciseTileButton("Reverse Op Span\n(Executive)", WarmSandAmber) {
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                            mode = CognitiveScreenMode.DRILL_OP_SPAN
                        }
                        ExerciseTileButton("3D Polyomino\n(Spatial)", CalmSageGreen) {
                            drillSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                            mode = CognitiveScreenMode.DRILL_ROTATION
                        }
                    }
                }

                // IQ & Cognitive Benchmark Card (35-Item Timed + Mensa International)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("IQ & COGNITIVE BENCHMARK", style = MaterialTheme.typography.labelMedium, color = CalmSageGreen)
                            Text(
                                text = "35-Item Fluid Intelligence Assessment (25:00)",
                                style = MaterialTheme.typography.titleMedium,
                                color = AlabasterText
                            )
                            Text(
                                text = PsychometricScorer.CLINICAL_DISCLAIMER,
                                style = MaterialTheme.typography.labelMedium,
                                color = SubtleMutedText
                            )
                            OutlinedTextField(
                                value = testCandidateName,
                                onValueChange = { testCandidateName = it },
                                label = { Text("Candidate Name on PDF Report") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                            )
                            Button(
                                onClick = {
                                    testItemIndex = 0
                                    testRemainingSec = 25 * 60
                                    testResponses = emptyList()
                                    testItemSeed = CognitiveGenerator.nextSeed(state.sharpnessIndex)
                                    mode = CognitiveScreenMode.FULL_IQ_TEST
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                            ) {
                                Text("Start 35-Item Assessment (25:00)", fontWeight = FontWeight.SemiBold)
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.launchMensaShieldSession()
                                    launchMensaCustomTab(context)
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, WarmSandAmber)
                            ) {
                                Text("Verify with Mensa International (25m Shield)", color = WarmSandAmber, fontWeight = FontWeight.SemiBold)
                            }

                            TextButton(onClick = { showMensaScoreDialog = true }) {
                                Text("Already finished Mensa Norway Challenge? Log Score", color = MutedSteelBlue)
                            }
                        }
                    }
                }

                // Saved Psychometric Reports + Bell Curve Preview + PDF Download/Share
                if (state.reports.isNotEmpty()) {
                    item {
                        Text("Psychometric Reports", style = MaterialTheme.typography.titleLarge, color = AlabasterText)
                    }
                    items(items = state.reports, key = { it.id }) { report ->
                        IqReportCard(
                            report = report,
                            onExportPdf = {
                                val exported = PdfReportExporter.exportAndSave(context, report)
                                Toast.makeText(context, "Saved PDF: ${exported.displayLocation}", Toast.LENGTH_LONG).show()
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(PdfReportExporter.buildShareIntent(exported.shareUri), "Share IQ Report PDF")
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showMensaScoreDialog) {
        MensaScoreEntryDialog(
            candidateName = testCandidateName,
            onDismiss = { showMensaScoreDialog = false },
            onSave = { iqVal ->
                viewModel.recordMensaOfficialScore(testCandidateName, iqVal)
                showMensaScoreDialog = false
                lastFeedback = "Recorded Mensa result (IQ $iqVal) to your Psychometric History."
            }
        )
    }
}

@Composable
private fun ExerciseTileButton(label: String, accent: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.48f)
            .height(74.dp),
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = AlabasterText,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DrillContainer(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MatteObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = AlabasterText, modifier = Modifier.weight(1f))
                TextButton(onClick = onBack) { Text("Done", color = CalmSageGreen) }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun IqReportCard(
    report: IqReportEntity,
    onExportPdf: () -> Unit
) {
    val dateStr = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(report.createdAtEpochMillis))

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (report.isMensaSelfReport) "MENSA VERIFIED ENTRY" else "ESTIMATED FLUID IQ",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen
                    )
                    Text(
                        text = "${report.estimatedIq}  (${PsychometricScorer.formatPercentOrdinal(report.percentile)})",
                        style = TabularMetricStyle,
                        color = AlabasterText
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Stanine ${report.stanine}/9 • T=${report.tScore}", style = MaterialTheme.typography.labelMedium, color = WarmSandAmber)
                    Text(dateStr, style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                }
            }

            // Bell Curve Visualization
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
            ) {
                val baseY = size.height - 8.dp.toPx()
                val path = Path()
                for (i in 0..60) {
                    val z = -3.0 + (6.0 * i / 60.0)
                    val x = (i / 60f) * size.width
                    val y = baseY - ((PsychometricScorer.normalPdf(z) / 0.40) * (size.height - 18.dp.toPx())).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawLine(color = SubtleBorder, start = Offset(0f, baseY), end = Offset(size.width, baseY), strokeWidth = 1.dp.toPx())
                drawPath(path, color = CalmSageGreen, style = Stroke(width = 2.dp.toPx()))

                val userZ = ((report.estimatedIq - 100f) / 15f).coerceIn(-3f, 3f)
                val ux = ((userZ + 3f) / 6f) * size.width
                val uy = baseY - ((PsychometricScorer.normalPdf(userZ.toDouble()) / 0.40) * (size.height - 18.dp.toPx())).toFloat()
                drawLine(color = WarmSandAmber, start = Offset(ux, baseY), end = Offset(ux, uy), strokeWidth = 2.dp.toPx())
                drawCircle(color = WarmSandAmber, radius = 4.dp.toPx(), center = Offset(ux, uy))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Pat ${report.patternScore}", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                Text("Mem ${report.memoryScore}", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                Text("Spa ${report.spatialScore}", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
                Text("Spd ${report.speedScore}", style = MaterialTheme.typography.labelMedium, color = MutedCoolGray)
            }

            Button(
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = CalmSageDim, contentColor = CalmSageGreen)
            ) {
                Text("Download / Share A4 PDF Report", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MensaScoreEntryDialog(
    candidateName: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var scoreText by remember { mutableStateOf("115") }
    val parsed = scoreText.toIntOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlateSurface,
        title = { Text("Record Official Mensa IQ Score", color = AlabasterText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter your score from the Mensa International Challenge (normalized 85–145) to add it to $candidateName's PDF-exportable history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedCoolGray
                )
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { if (it.length <= 3) scoreText = it.filter(Char::isDigit) },
                    label = { Text("Mensa IQ Score (85 - 145)") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null) onSave(parsed.coerceIn(85, 145)) },
                enabled = parsed != null && parsed in 85..145,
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

private fun launchMensaCustomTab(context: Context) {
    // Request Do Not Disturb priority filter if notification policy permission is already granted,
    // and launch a 25-minute shielded FocusShield timer + CustomTabsIntent
    runCatching {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && nm.isNotificationPolicyAccessGranted) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } else if (nm != null) {
            Toast.makeText(
                context,
                "25m FocusShield Mensa Shield engaged. Enable DND in quick settings if needed.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    FocusLockForegroundService.startLock(
        context = context,
        triggerSource = "MENSA_SHIELD",
        durationSec = 25 * 60,
        sessionMode = "PRESENT_SESSION",
        beastMode = false,
        explicitTaskTitle = "Mensa International IQ Challenge",
        showOverlayImmediately = false
    )

    val params = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(MatteObsidian.toArgb())
        .setNavigationBarColor(MatteObsidian.toArgb())
        .build()

    val customTabsIntent = CustomTabsIntent.Builder()
        .setDefaultColorSchemeParams(params)
        .setShowTitle(true)
        .build()

    runCatching {
        customTabsIntent.launchUrl(context, Uri.parse("https://www.mensa.org/mensa-iq-challenge/"))
    }.onFailure {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.mensa.org/mensa-iq-challenge/")))
    }
}
