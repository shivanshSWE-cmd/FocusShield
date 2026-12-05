package com.shivansh.focusshield.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.SlateBorder

/**
 * Module B2: Forest-inspired Cyber-Circuit / Neural Tree Canvas.
 * Grows neon-green traces and nodes as session progress advances;
 * severs the active branch in Crimson if the last session was aborted early.
 */
@Composable
fun CyberCircuitCanvas(
    growthProgress: Float,
    hasRecentBrokenBranch: Boolean,
    completedNodesCount: Int,
    modifier: Modifier = Modifier
) {
    val animatedGrowth by animateFloatAsState(
        targetValue = growthProgress.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "circuit_growth"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        val w = size.width
        val h = size.height
        val root = Offset(w * 0.5f, h * 0.92f)
        val trunkTop = Offset(w * 0.5f, h * 0.56f)

        val leftBranch = Offset(w * 0.28f, h * 0.34f)
        val leftLeaf = Offset(w * 0.16f, h * 0.16f)
        val midLeftLeaf = Offset(w * 0.36f, h * 0.14f)

        val rightBranch = Offset(w * 0.72f, h * 0.34f)
        val rightLeaf = Offset(w * 0.84f, h * 0.16f)
        val midRightLeaf = Offset(w * 0.64f, h * 0.14f)

        val apexNode = Offset(w * 0.5f, h * 0.10f)

        val segments = listOf(
            root to trunkTop,
            trunkTop to leftBranch,
            trunkTop to rightBranch,
            trunkTop to apexNode,
            leftBranch to leftLeaf,
            leftBranch to midLeftLeaf,
            rightBranch to rightLeaf,
            rightBranch to midRightLeaf
        )

        // Base dark trace skeleton
        segments.forEach { (start, end) ->
            drawLine(
                color = SlateBorder,
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Active glowing neural traces proportional to session growth
        val activeSegments = (segments.size * animatedGrowth).toInt().coerceAtLeast(1)
        segments.take(activeSegments).forEachIndexed { idx, (start, end) ->
            val isSevered = hasRecentBrokenBranch && idx == activeSegments - 1
            val traceColor = if (isSevered) CrimsonWarning else NeonGreen
            drawLine(
                color = traceColor,
                start = start,
                end = end,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = if (isSevered) CrimsonWarning else ElectricCyan,
                radius = 5.dp.toPx(),
                center = end
            )
            drawCircle(
                color = NeonGreenDim,
                radius = 9.dp.toPx(),
                center = end,
                alpha = 0.35f
            )
        }

        // Root & completion nodes along bottom bus
        drawCircle(color = NeonGreen, radius = 6.dp.toPx(), center = root)
        val badges = completedNodesCount.coerceIn(0, 6)
        for (i in 0 until badges) {
            val offsetX = w * (0.14f + i * 0.055f)
            drawCircle(
                color = NeonGreen,
                radius = 3.5.dp.toPx(),
                center = Offset(offsetX, h * 0.86f)
            )
        }
    }
}
