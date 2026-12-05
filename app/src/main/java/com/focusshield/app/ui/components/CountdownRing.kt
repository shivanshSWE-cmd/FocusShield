package com.focusshield.app.ui.components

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusshield.app.service.FocusLockForegroundService
import com.focusshield.app.ui.theme.CrimsonDim
import com.focusshield.app.ui.theme.CrimsonWarning
import com.focusshield.app.ui.theme.ElectricCyan
import com.focusshield.app.ui.theme.ElectricCyanDim
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.TextSecondary

@Composable
fun CountdownRing(
    isLockActive: Boolean,
    remainingMillis: Long,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLockActive) progress else 1f,
        animationSpec = tween(durationMillis = 450),
        label = "countdown_ring_progress"
    )

    val trackColor = if (isLockActive) CrimsonDim else ElectricCyanDim
    val arcColor = if (isLockActive) CrimsonWarning else ElectricCyan
    val statusColor = if (isLockActive) CrimsonWarning else NeonGreen

    Box(
        modifier = modifier.size(216.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(216.dp)) {
            val strokeWidth = 14.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isLockActive) "LOCKED" else "READY",
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isLockActive) {
                    FocusLockForegroundService.formatMillis(remainingMillis)
                } else {
                    "12:00"
                },
                style = MaterialTheme.typography.displayLarge,
                color = if (isLockActive) CrimsonWarning else MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (isLockActive) "SCROLLING BLOCKED" else "SHIELD ARMED",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}
