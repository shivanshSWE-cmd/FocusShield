package com.shivansh.focusshield.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSandDim

/**
 * Dual-purpose Hero Ring:
 * - Idle: Focus vs Scroll Daily Balance Ring (Calm Sage vs Warm Sand).
 * - Active Session: Tabular MM:SS countdown arc for Present Session / Beast Mode / Lock.
 */
@Composable
fun CountdownRing(
    isLockActive: Boolean,
    remainingMillis: Long,
    progress: Float,
    idleDurationLabel: String = "25:00",
    focusVsScrollRatio: Float = 1f,
    beastModeActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animatedSweep by animateFloatAsState(
        targetValue = if (isLockActive) progress.coerceIn(0f, 1f) else focusVsScrollRatio.coerceIn(0.12f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "ring_progress"
    )

    val trackColor = if (isLockActive) WarmSandDim else CalmSageDim
    val arcColor = when {
        isLockActive && beastModeActive -> WarmSandAmber
        isLockActive -> CalmSageGreen
        else -> CalmSageGreen
    }

    Box(
        modifier = modifier.size(188.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(188.dp)) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)

            // Base border track
            drawArc(
                color = SubtleBorder,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            // Secondary scroll portion when idle or warm track when locked
            drawArc(
                color = if (!isLockActive && focusVsScrollRatio < 0.99f) WarmSandAmber.copy(alpha = 0.55f) else trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            // Primary focus progress / focus balance share
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = when {
                    isLockActive && beastModeActive -> "BEAST LOCK ACTIVE"
                    isLockActive -> "SANCTUARY LOCKED"
                    else -> "FOCUS BALANCE"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isLockActive) WarmSandAmber else CalmSageGreen
            )
            Text(
                text = if (isLockActive) FocusLockForegroundService.formatMillis(remainingMillis) else idleDurationLabel,
                style = MaterialTheme.typography.displayLarge,
                color = if (isLockActive) WarmSandAmber else AlabasterText
            )
            Text(
                text = if (isLockActive) "Phone calls stay unlocked" else "Calls + 1 study tool ready",
                style = MaterialTheme.typography.labelMedium,
                color = MutedCoolGray
            )
        }
    }
}
