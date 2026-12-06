package com.shivansh.focusshield.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmCoralDim

@Composable
fun CountdownRing(
    isLockActive: Boolean,
    remainingMillis: Long,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLockActive) progress.coerceIn(0f, 1f) else 1f,
        animationSpec = tween(durationMillis = 400),
        label = "ring_progress"
    )

    val trackColor = if (isLockActive) WarmCoralDim else SoftSageDim
    val arcColor = if (isLockActive) WarmCoral else SoftSageGreen

    Box(
        modifier = modifier.size(188.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(188.dp)) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = SubtleBorder,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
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
                text = if (isLockActive) "LOCK ACTIVE" else "READY",
                style = MaterialTheme.typography.labelMedium,
                color = if (isLockActive) WarmCoral else MutedSkyBlue
            )
            Text(
                text = if (isLockActive) FocusLockForegroundService.formatMillis(remainingMillis) else "12:00",
                style = MaterialTheme.typography.displayLarge,
                color = if (isLockActive) WarmCoral else TextPrimary
            )
            Text(
                text = if (isLockActive) "Calls + 1 app allowed" else "Calm shield armed",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}
