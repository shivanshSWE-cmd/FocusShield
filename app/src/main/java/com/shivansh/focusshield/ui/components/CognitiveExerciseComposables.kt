package com.shivansh.focusshield.ui.components

import android.speech.tts.TextToSpeech
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivansh.focusshield.domain.BlockCoord
import com.shivansh.focusshield.domain.DualNBackSession
import com.shivansh.focusshield.domain.MatrixCell
import com.shivansh.focusshield.domain.MatrixFillStyle
import com.shivansh.focusshield.domain.PolyominoRotationPuzzle
import com.shivansh.focusshield.domain.ProgressiveMatrixPuzzle
import com.shivansh.focusshield.domain.ReverseOperationSpanPuzzle
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TabularMetricStyle
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSandDim
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

// -----------------------------------------------------------------------------
// Gate 1 Renderer: Procedural Progressive Matrix (3x3 + Options A..F)
// -----------------------------------------------------------------------------
@Composable
fun ProgressiveMatrixExercise(
    puzzle: ProgressiveMatrixPuzzle,
    showRuleHint: Boolean = false,
    onOptionSelected: (isCorrect: Boolean, latencyMs: Long) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val startMs = remember(puzzle.seed) { System.currentTimeMillis() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showRuleHint) {
            Text(
                text = "Active rules: ${puzzle.appliedRules.joinToString(" + ") { it.title }}",
                style = MaterialTheme.typography.labelMedium,
                color = MutedSteelBlue
            )
        }

        // 3x3 Matrix Grid
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MatteObsidian,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (r in 0 until 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (c in 0 until 3) {
                            val cell = puzzle.cells[r * 3 + c]
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (cell == null) CalmSageDim.copy(alpha = 0.45f) else WarmSlateSurface,
                                border = BorderStroke(1.dp, if (cell == null) CalmSageGreen else SubtleBorder)
                            ) {
                                if (cell != null) {
                                    MatrixCellCanvas(cell = cell)
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("?", style = TabularMetricStyle, color = CalmSageGreen)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Select the missing pattern (A–F):",
            style = MaterialTheme.typography.labelMedium,
            color = MutedCoolGray
        )

        // 6 Options (2 rows x 3 columns)
        val labels = listOf("A", "B", "C", "D", "E", "F")
        for (rowIdx in 0 until 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIdx in 0 until 3) {
                    val idx = rowIdx * 3 + colIdx
                    val opt = puzzle.options[idx]
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.05f)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(300L)
                                onOptionSelected(idx == puzzle.correctOptionIndex, elapsed)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MatrixCellCanvas(cell = opt, modifier = Modifier.padding(8.dp))
                            Text(
                                text = labels[idx],
                                style = MaterialTheme.typography.labelMedium,
                                color = CalmSageGreen,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatrixCellCanvas(cell: MatrixCell, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = minOf(w, h) * 0.28f

        // Corner orbital XOR pips (up to 4 corners)
        val pipOffset = minOf(w, h) * 0.36f
        val corners = listOf(
            Offset(cx - pipOffset, cy - pipOffset),
            Offset(cx + pipOffset, cy - pipOffset),
            Offset(cx + pipOffset, cy + pipOffset),
            Offset(cx - pipOffset, cy + pipOffset)
        )
        for (bit in 0 until 4) {
            if ((cell.cornerMask and (1 shl bit)) != 0) {
                drawCircle(
                    color = WarmSandAmber,
                    radius = 3.2.dp.toPx(),
                    center = corners[bit]
                )
            }
        }

        // Main Polygon rotated cleanly
        rotate(degrees = cell.rotationDeg, pivot = Offset(cx, cy)) {
            val polyPath = buildRegularPolygon(cx, cy, radius, cell.polygonSides)
            when (cell.fillStyle) {
                MatrixFillStyle.SOLID -> {
                    drawPath(polyPath, color = CalmSageGreen.copy(alpha = 0.88f), style = Fill)
                }
                MatrixFillStyle.HOLLOW -> {
                    drawPath(polyPath, color = AlabasterText, style = Stroke(width = 2.4.dp.toPx()))
                }
                MatrixFillStyle.HATCHED -> {
                    clipPath(polyPath) {
                        var sx = -w
                        while (sx < w * 2f) {
                            drawLine(
                                color = MutedSteelBlue,
                                start = Offset(sx, 0f),
                                end = Offset(sx + h, h),
                                strokeWidth = 2.dp.toPx()
                            )
                            sx += 7.dp.toPx()
                        }
                    }
                    drawPath(polyPath, color = MutedSteelBlue, style = Stroke(width = 2.dp.toPx()))
                }
                MatrixFillStyle.SPLIT_HALF -> {
                    clipPath(polyPath) {
                        drawRect(
                            color = CalmSageGreen.copy(alpha = 0.85f),
                            topLeft = Offset(0f, 0f),
                            size = Size(cx, h)
                        )
                    }
                    drawPath(polyPath, color = AlabasterText, style = Stroke(width = 2.2.dp.toPx()))
                }
            }
        }

        // Internal symmetry dots (dotCount 1..4)
        val dotColor = if (cell.fillStyle == MatrixFillStyle.SOLID) MatteObsidian else AlabasterText
        val dOff = radius * 0.34f
        val dotPositions = when (cell.dotCount) {
            1 -> listOf(Offset(cx, cy))
            2 -> listOf(Offset(cx - dOff, cy), Offset(cx + dOff, cy))
            3 -> listOf(Offset(cx, cy - dOff), Offset(cx - dOff, cy + dOff * 0.7f), Offset(cx + dOff, cy + dOff * 0.7f))
            else -> listOf(
                Offset(cx - dOff, cy - dOff),
                Offset(cx + dOff, cy - dOff),
                Offset(cx - dOff, cy + dOff),
                Offset(cx + dOff, cy + dOff)
            )
        }
        dotPositions.forEach { pt ->
            drawCircle(color = dotColor, radius = 2.4.dp.toPx(), center = pt)
        }
    }
}

private fun buildRegularPolygon(cx: Float, cy: Float, radius: Float, sides: Int): Path {
    val n = sides.coerceIn(3, 8)
    return Path().apply {
        for (i in 0 until n) {
            val angle = Math.toRadians((i * (360.0 / n)) - 90.0)
            val px = cx + (radius * cos(angle)).toFloat()
            val py = cy + (radius * sin(angle)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
}

// -----------------------------------------------------------------------------
// Gate 2 Renderer: Adaptive Dual N-Back Working Memory (2.5s Tick + Spoken TTS)
// -----------------------------------------------------------------------------
@Composable
fun DualNBackExercise(
    session: DualNBackSession,
    onCompleted: (accuracy: Float, avgLatencyMs: Long) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var currentStep by remember(session.seed) { mutableIntStateOf(0) }
    var posPressedThisStep by remember(session.seed) { mutableStateOf(false) }
    var letPressedThisStep by remember(session.seed) { mutableStateOf(false) }
    var stepStartMs by remember(session.seed) { mutableLongStateOf(System.currentTimeMillis()) }

    var correctDecisions by remember(session.seed) { mutableIntStateOf(0) }
    var totalEvaluableDecisions by remember(session.seed) { mutableIntStateOf(0) }
    var latencySumMs by remember(session.seed) { mutableLongStateOf(0L) }
    var latencySamples by remember(session.seed) { mutableIntStateOf(0) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    LaunchedEffect(session.seed, currentStep) {
        if (currentStep >= session.stimuli.size) {
            val acc = if (totalEvaluableDecisions > 0) {
                correctDecisions.toFloat() / totalEvaluableDecisions.toFloat()
            } else 1f
            val avgLat = if (latencySamples > 0) latencySumMs / latencySamples else 1500L
            onCompleted(acc.coerceIn(0f, 1f), avgLat)
            return@LaunchedEffect
        }

        val stim = session.stimuli[currentStep]
        posPressedThisStep = false
        letPressedThisStep = false
        stepStartMs = System.currentTimeMillis()
        if (ttsReady) {
            runCatching { tts.speak(stim.letter.toString(), TextToSpeech.QUEUE_FLUSH, null, "nb_$currentStep") }
        }

        delay(session.stepDurationMs)

        // Score step if N steps have passed
        if (currentStep >= session.nBackLevel) {
            totalEvaluableDecisions += 2
            if (posPressedThisStep == stim.isPositionMatch) correctDecisions += 1
            if (letPressedThisStep == stim.isLetterMatch) correctDecisions += 1
        }
        currentStep += 1
    }

    val stim = session.stimuli.getOrNull(currentStep)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DUAL ${session.nBackLevel}-BACK",
                style = MaterialTheme.typography.labelMedium,
                color = CalmSageGreen
            )
            Text(
                text = "Step ${(currentStep + 1).coerceAtMost(session.stimuli.size)}/${session.stimuli.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MutedCoolGray
            )
        }

        // 3x3 Grid
        Column(
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .aspectRatio(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (r in 0 until 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0 until 3) {
                        val idx = r * 3 + c
                        val active = stim?.gridPosition == idx
                        val cellColor by animateColorAsState(
                            targetValue = if (active) CalmSageGreen else WarmSlateSurface,
                            label = "nback_cell"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            shape = RoundedCornerShape(10.dp),
                            color = cellColor,
                            border = BorderStroke(1.dp, if (active) CalmSageGreen else SubtleBorder)
                        ) {
                            if (active && stim != null) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stim.letter.toString(),
                                        style = TabularMetricStyle.copy(fontSize = 24.sp),
                                        color = MatteObsidian,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val evaluable = currentStep >= session.nBackLevel
        Text(
            text = if (evaluable) {
                "Matches ${session.nBackLevel} steps back?"
            } else {
                "Memorize first ${session.nBackLevel} cues…"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (evaluable) AlabasterText else MutedCoolGray
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (evaluable && !posPressedThisStep) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        posPressedThisStep = true
                        latencySumMs += (System.currentTimeMillis() - stepStartMs)
                        latencySamples += 1
                    }
                },
                enabled = evaluable,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, if (posPressedThisStep) CalmSageGreen else SubtleBorder)
            ) {
                Text("Position", color = if (posPressedThisStep) CalmSageGreen else AlabasterText, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    if (evaluable && !letPressedThisStep) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        letPressedThisStep = true
                        latencySumMs += (System.currentTimeMillis() - stepStartMs)
                        latencySamples += 1
                    }
                },
                enabled = evaluable,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, if (letPressedThisStep) MutedSteelBlue else SubtleBorder)
            ) {
                Text("Letter", color = if (letPressedThisStep) MutedSteelBlue else AlabasterText, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    if (evaluable) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        posPressedThisStep = true
                        letPressedThisStep = true
                        latencySumMs += (System.currentTimeMillis() - stepStartMs)
                        latencySamples += 1
                    }
                },
                enabled = evaluable,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (posPressedThisStep && letPressedThisStep) CalmSageGreen else WarmSlateElevated,
                    contentColor = if (posPressedThisStep && letPressedThisStep) MatteObsidian else AlabasterText
                )
            ) {
                Text("Both", fontSize = 12.sp)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Gate 3 Renderer: Reverse Operation Span (Equation + Token Flash -> Reverse Recall)
// -----------------------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReverseOpSpanExercise(
    puzzle: ReverseOperationSpanPuzzle,
    onCompleted: (isSuccess: Boolean, totalLatencyMs: Long) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var roundIdx by remember(puzzle.seed) { mutableIntStateOf(0) }
    var showingToken by remember(puzzle.seed) { mutableStateOf(false) }
    var inRecallPhase by remember(puzzle.seed) { mutableStateOf(false) }
    var eqCorrectCount by remember(puzzle.seed) { mutableIntStateOf(0) }
    var progressRatio by remember(puzzle.seed) { mutableStateOf(1f) }
    var recalled by remember(puzzle.seed) { mutableStateOf<List<String>>(emptyList()) }
    val startMs = remember(puzzle.seed) { System.currentTimeMillis() }

    LaunchedEffect(puzzle.seed, roundIdx, showingToken, inRecallPhase) {
        if (inRecallPhase) return@LaunchedEffect
        val round = puzzle.rounds.getOrNull(roundIdx)
        if (round == null) {
            inRecallPhase = true
            return@LaunchedEffect
        }
        if (showingToken) {
            delay(950L)
            showingToken = false
            if (roundIdx + 1 >= puzzle.rounds.size) {
                inRecallPhase = true
            } else {
                roundIdx += 1
            }
        } else {
            // 4-second equation countdown bar
            val stepStart = System.currentTimeMillis()
            while (System.currentTimeMillis() - stepStart < 4000L) {
                progressRatio = 1f - ((System.currentTimeMillis() - stepStart) / 4000f).coerceIn(0f, 1f)
                delay(50L)
            }
            showingToken = true
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!inRecallPhase) {
            val round = puzzle.rounds[roundIdx]
            Text(
                text = "OP SPAN • STEP ${roundIdx + 1}/${puzzle.rounds.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MutedSteelBlue
            )

            Surface(
                modifier = Modifier.fillMaxWidth().height(132.dp),
                shape = RoundedCornerShape(16.dp),
                color = MatteObsidian,
                border = BorderStroke(1.dp, if (showingToken) CalmSageGreen else SubtleBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (showingToken) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("REMEMBER", style = MaterialTheme.typography.labelMedium, color = CalmSageGreen)
                            Text(
                                text = round.memoryToken,
                                style = MaterialTheme.typography.displayLarge,
                                color = CalmSageGreen
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = round.equationText,
                                style = TabularMetricStyle.copy(fontSize = 22.sp),
                                color = AlabasterText
                            )
                            LinearProgressIndicator(
                                progress = { progressRatio },
                                modifier = Modifier.fillMaxWidth(),
                                color = WarmSandAmber,
                                trackColor = WarmSlateElevated
                            )
                        }
                    }
                }
            }

            if (!showingToken) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (round.isEquationTrue) eqCorrectCount += 1
                            showingToken = true
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                    ) {
                        Text("TRUE", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!round.isEquationTrue) eqCorrectCount += 1
                            showingToken = true
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        border = BorderStroke(1.dp, WarmSandAmber)
                    ) {
                        Text("FALSE", color = WarmSandAmber, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            Text(
                text = "ENTER TOKENS IN REVERSE ORDER",
                style = MaterialTheme.typography.labelMedium,
                color = CalmSageGreen
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MatteObsidian,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Text(
                    text = if (recalled.isEmpty()) "_ ".repeat(puzzle.expectedReverseTokens.size).trim()
                    else recalled.joinToString(" • "),
                    style = TabularMetricStyle,
                    color = AlabasterText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                puzzle.keypadTokens.forEach { tok ->
                    OutlinedButton(
                        onClick = {
                            if (recalled.size < puzzle.expectedReverseTokens.size) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                recalled = recalled + tok
                            }
                        },
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Text(tok, style = TabularMetricStyle.copy(fontSize = 16.sp), color = AlabasterText)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { recalled = emptyList() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear", color = MutedCoolGray)
                }
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val exactReverse = recalled == puzzle.expectedReverseTokens
                        val minEq = (puzzle.rounds.size / 2).coerceAtLeast(1)
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1000L)
                        onCompleted(exactReverse && eqCorrectCount >= minEq, elapsed)
                    },
                    enabled = recalled.size == puzzle.expectedReverseTokens.size,
                    modifier = Modifier.weight(1.4f),
                    colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
                ) {
                    Text("Verify Sequence", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Gate 4 Renderer: Mental Polyomino Rotation (Isometric 2D/3D Block Shape)
// -----------------------------------------------------------------------------
@Composable
fun PolyominoRotationExercise(
    puzzle: PolyominoRotationPuzzle,
    onOptionSelected: (isCorrect: Boolean, latencyMs: Long) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val startMs = remember(puzzle.seed) { System.currentTimeMillis() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "MENTAL ROTATION • WHICH IS IDENTICAL (NO MIRRORING)?",
            style = MaterialTheme.typography.labelMedium,
            color = MutedSteelBlue
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .aspectRatio(1.1f),
            shape = RoundedCornerShape(16.dp),
            color = MatteObsidian,
            border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.5f))
        ) {
            PolyominoCanvas(blocks = puzzle.promptBlocks, modifier = Modifier.padding(14.dp), blockColor = CalmSageGreen)
        }

        // 2x2 Choice Grid
        for (rowIdx in 0 until 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIdx in 0 until 2) {
                    val idx = rowIdx * 2 + colIdx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.25f)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(300L)
                                onOptionSelected(idx == puzzle.correctOptionIndex, elapsed)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = WarmSlateSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PolyominoCanvas(
                                blocks = puzzle.options[idx],
                                modifier = Modifier.padding(12.dp),
                                blockColor = AlabasterText
                            )
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmSandAmber,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolyominoCanvas(
    blocks: List<BlockCoord>,
    modifier: Modifier = Modifier,
    blockColor: Color
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        if (blocks.isEmpty()) return@Canvas
        val maxX = blocks.maxOf { it.x } + 1
        val maxY = blocks.maxOf { it.y } + 1
        val cols = maxX.coerceAtLeast(3)
        val rows = maxY.coerceAtLeast(3)
        val cellSize = minOf(size.width / (cols + 0.6f), size.height / (rows + 0.6f))
        val totalW = maxX * cellSize
        val totalH = maxY * cellSize
        val originX = (size.width - totalW) / 2f
        val originY = (size.height - totalH) / 2f
        val gap = cellSize * 0.08f
        val depth = cellSize * 0.16f

        blocks.forEach { b ->
            val left = originX + b.x * cellSize + gap
            val top = originY + b.y * cellSize + gap
            val sz = cellSize - gap * 2f

            // Subtle 3D side extrusion shadow
            val sideTint = if (b.zHeight > 1) WarmSandAmber.copy(alpha = 0.45f) else blockColor.copy(alpha = 0.32f)
            drawRoundRect(
                color = sideTint,
                topLeft = Offset(left + depth, top + depth),
                size = Size(sz, sz),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            // Primary front block face
            drawRoundRect(
                color = if (b.zHeight > 1) WarmSandAmber else blockColor,
                topLeft = Offset(left, top),
                size = Size(sz, sz),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = MatteObsidian.copy(alpha = 0.65f),
                topLeft = Offset(left, top),
                size = Size(sz, sz),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}
