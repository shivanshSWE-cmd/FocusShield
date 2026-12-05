package com.shivansh.focusshield.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlateElevated
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.subjectColor

@Composable
fun SubjectDistributionChart(
    subjectMinutes: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val total = subjectMinutes.values.sum().coerceAtLeast(1)
    val sorted = subjectMinutes.entries.sortedByDescending { it.value }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val stroke = 16.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)

            if (subjectMinutes.isEmpty()) {
                drawArc(
                    color = SlateBorder,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
            } else {
                var startAngle = -90f
                sorted.forEach { (tag, mins) ->
                    val sweep = (mins.toFloat() / total.toFloat()) * 360f
                    drawArc(
                        color = subjectColor(tag),
                        startAngle = startAngle,
                        sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (sorted.isEmpty()) {
                Text(
                    text = "Complete a focus session to populate subject breakdown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                sorted.take(5).forEach { (tag, mins) ->
                    val color = subjectColor(tag)
                    val pct = (mins * 100f / total).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = color
                            )
                            Text(
                                text = "${mins}m ($pct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (mins.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = color,
                            trackColor = DarkSlateElevated
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DistractionHeatmapChart(
    hourlyCounts: List<Int>,
    modifier: Modifier = Modifier
) {
    val maxCount = (hourlyCounts.maxOrNull() ?: 0).coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val cols = 24
            val gap = 4.dp.toPx()
            val barWidth = (size.width - gap * (cols - 1)) / cols

            for (h in 0 until cols) {
                val count = hourlyCounts.getOrElse(h) { 0 }
                val ratio = count.toFloat() / maxCount.toFloat()
                val barHeight = (size.height * 0.85f * ratio).coerceAtLeast(6.dp.toPx())
                val x = h * (barWidth + gap)
                val y = size.height - barHeight
                val barColor = when {
                    count == 0 -> SlateBorder
                    ratio >= 0.66f -> CrimsonWarning
                    ratio >= 0.33f -> ElectricCyan
                    else -> NeonGreen
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00h", "06h", "12h", "18h", "23h").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
    }
}
