package com.shivansh.focusshield.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.domain.PlantGrowthStatus
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

enum class SproutMood {
    IDLE,
    FOCUSING,
    WARNING,
    SLEEPY
}

/**
 * Companion Character: "Sprout" — A cute kawaii potted small plant that visibly
 * grows through daily study stages (0: Tiny Seedling -> 1: Young Sprout ->
 * 2: Leafy Plant -> 3: Blooming Plant) as the user completes focus sessions.
 */
@Composable
fun SproutMascot(
    mood: SproutMood,
    growthStatus: PlantGrowthStatus = PlantGrowthStatus(0, "Tiny Seedling", 0, 0),
    growthProgress: Float = 0f,
    captionOverride: String? = null,
    mascotSize: Dp = 142.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sprout_plant")
    val swayAngle by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )
    val breathScale by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val fallProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "falling_leaf"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(mood) {
        while (true) {
            delay(3600L)
            if (mood != SproutMood.SLEEPY) {
                isBlinking = true
                delay(140L)
                isBlinking = false
            }
        }
    }

    val effectiveStage = if (mood == SproutMood.FOCUSING && growthProgress > 0.5f && growthStatus.stage < 3) {
        (growthStatus.stage + 1).coerceAtMost(3)
    } else {
        growthStatus.stage.coerceIn(0, 3)
    }

    val caption = captionOverride ?: when (mood) {
        SproutMood.IDLE -> "Study today to water and grow Sprout."
        SproutMood.FOCUSING -> "Sprout is soaking up calm focus."
        SproutMood.WARNING -> "Whoa, you've been scrolling Reels for a while—time to take a breather."
        SproutMood.SLEEPY -> "Sprout is resting. Finish one calm session to wake him up."
    }

    val captionColor = when (mood) {
        SproutMood.FOCUSING -> SoftSageGreen
        SproutMood.WARNING -> WarmCoral
        SproutMood.SLEEPY -> MutedSkyBlue
        SproutMood.IDLE -> TextSecondary
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(mascotSize)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val soilY = h * 0.62f

            // Soft Sage Halo when Focusing or Blooming
            if (mood == SproutMood.FOCUSING || effectiveStage == 3) {
                drawCircle(
                    color = SoftSageDim,
                    radius = w * 0.40f * breathScale,
                    center = Offset(cx, h * 0.44f),
                    alpha = if (mood == SproutMood.FOCUSING) 0.7f else 0.35f
                )
            }

            // Cute Plant Stem & Leaves growing above the pot
            val droop = if (mood == SproutMood.WARNING) 10f else 0f
            val leafBaseColor = when (mood) {
                SproutMood.WARNING -> Color(0xFF98B475)
                SproutMood.SLEEPY -> Color(0xFF569462)
                else -> SoftSageGreen
            }
            val leafLightColor = Color(0xFF8BE096)

            val stemHeight = when (effectiveStage) {
                0 -> h * 0.14f
                1 -> h * 0.22f
                2 -> h * 0.28f
                else -> h * 0.31f
            }
            val stemTopY = soilY - stemHeight

            rotate(degrees = swayAngle * 0.8f, pivot = Offset(cx, soilY)) {
                // Curved Stem
                val stemPath = Path().apply {
                    moveTo(cx, soilY)
                    quadraticTo(cx - w * 0.03f, (soilY + stemTopY) * 0.5f, cx, stemTopY)
                }
                drawPath(
                    path = stemPath,
                    color = Color(0xFF58B064),
                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                )

                // Stage 0+: Baby cotyledon leaves
                val babyLeafSize = w * 0.11f * breathScale
                drawCuteLeaf(
                    anchor = Offset(cx, soilY - stemHeight * 0.55f),
                    angleDeg = -42f + droop,
                    length = babyLeafSize * if (effectiveStage == 0) 1.05f else 0.9f,
                    width = babyLeafSize * 0.62f,
                    color = leafBaseColor
                )
                drawCuteLeaf(
                    anchor = Offset(cx, soilY - stemHeight * 0.55f),
                    angleDeg = 42f - droop,
                    length = babyLeafSize * if (effectiveStage == 0) 1.05f else 0.9f,
                    width = babyLeafSize * 0.62f,
                    color = leafLightColor
                )

                // Stage 1+: Upper lush pair of leaves
                if (effectiveStage >= 1) {
                    val midLeafLen = w * 0.15f * breathScale
                    drawCuteLeaf(
                        anchor = Offset(cx, stemTopY + 4.dp.toPx()),
                        angleDeg = -55f + droop,
                        length = midLeafLen,
                        width = midLeafLen * 0.58f,
                        color = leafLightColor
                    )
                    drawCuteLeaf(
                        anchor = Offset(cx, stemTopY + 4.dp.toPx()),
                        angleDeg = 55f - droop,
                        length = midLeafLen,
                        width = midLeafLen * 0.58f,
                        color = leafBaseColor
                    )
                }

                // Stage 2+: Extra crown leaf & side shoots
                if (effectiveStage >= 2) {
                    val crownLen = w * 0.14f * breathScale
                    drawCuteLeaf(
                        anchor = Offset(cx, stemTopY),
                        angleDeg = 0f,
                        length = crownLen,
                        width = crownLen * 0.55f,
                        color = leafBaseColor
                    )
                    drawCuteLeaf(
                        anchor = Offset(cx, soilY - stemHeight * 0.25f),
                        angleDeg = -75f + droop,
                        length = crownLen * 0.85f,
                        width = crownLen * 0.50f,
                        color = leafLightColor
                    )
                    drawCuteLeaf(
                        anchor = Offset(cx, soilY - stemHeight * 0.25f),
                        angleDeg = 75f - droop,
                        length = crownLen * 0.85f,
                        width = crownLen * 0.50f,
                        color = leafBaseColor
                    )
                }

                // Stage 3: Cute Blossom Flower on top + sparkles
                if (effectiveStage >= 3) {
                    val flowerCenter = Offset(cx, stemTopY - 4.dp.toPx())
                    val petalColor = Color(0xFFF6C677)
                    for (i in 0 until 5) {
                        val rad = Math.toRadians((i * 72.0) - 90.0)
                        val px = flowerCenter.x + (cos(rad) * 7.dp.toPx()).toFloat()
                        val py = flowerCenter.y + (sin(rad) * 7.dp.toPx()).toFloat()
                        drawCircle(color = petalColor, radius = 4.6.dp.toPx(), center = Offset(px, py))
                    }
                    drawCircle(color = Color(0xFFE57373), radius = 3.5.dp.toPx(), center = flowerCenter)

                    // Tiny sparkle dots
                    drawCircle(color = MutedSkyBlue, radius = 2.dp.toPx(), center = Offset(cx - w * 0.25f, h * 0.24f), alpha = 0.85f)
                    drawCircle(color = SoftSageGreen, radius = 2.2.dp.toPx(), center = Offset(cx + w * 0.26f, h * 0.28f), alpha = 0.85f)
                }
            }

            // Cute Rounded Terracotta Pot
            val potTopW = w * 0.44f
            val potBotW = w * 0.32f
            val potTopY = soilY
            val potBotY = h * 0.90f

            // Soil mound peeking above rim
            drawOval(
                color = Color(0xFF3A2D28),
                topLeft = Offset(cx - potTopW * 0.44f, potTopY - 5.dp.toPx()),
                size = Size(potTopW * 0.88f, 10.dp.toPx())
            )

            // Pot Body Trapezoid with rounded bottom feel
            val potPath = Path().apply {
                moveTo(cx - potTopW * 0.5f, potTopY)
                lineTo(cx + potTopW * 0.5f, potTopY)
                lineTo(cx + potBotW * 0.5f, potBotY - 5.dp.toPx())
                quadraticTo(cx, potBotY + 3.dp.toPx(), cx - potBotW * 0.5f, potBotY - 5.dp.toPx())
                close()
            }
            drawPath(path = potPath, color = Color(0xFFA86A54))

            // Pot Rim
            drawRoundRect(
                color = Color(0xFFBC7B63),
                topLeft = Offset(cx - potTopW * 0.55f, potTopY - 2.dp.toPx()),
                size = Size(potTopW * 1.10f, 10.dp.toPx()),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )

            // Kawaii Face on the Pot
            val faceY = (potTopY + potBotY) * 0.53f
            val leftEyeX = cx - w * 0.075f
            val rightEyeX = cx + w * 0.075f

            // Rosy Blush Cheeks
            drawOval(
                color = WarmCoral,
                topLeft = Offset(leftEyeX - 8.dp.toPx(), faceY + 3.dp.toPx()),
                size = Size(8.dp.toPx(), 4.5.dp.toPx()),
                alpha = 0.42f
            )
            drawOval(
                color = WarmCoral,
                topLeft = Offset(rightEyeX, faceY + 3.dp.toPx()),
                size = Size(8.dp.toPx(), 4.5.dp.toPx()),
                alpha = 0.42f
            )

            if (mood == SproutMood.SLEEPY || isBlinking) {
                drawArc(
                    color = DeepCharcoal,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(leftEyeX - 4.5.dp.toPx(), faceY - 2.dp.toPx()),
                    size = Size(9.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = DeepCharcoal,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(rightEyeX - 4.5.dp.toPx(), faceY - 2.dp.toPx()),
                    size = Size(9.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                drawCircle(color = DeepCharcoal, radius = 3.6.dp.toPx(), center = Offset(leftEyeX, faceY))
                drawCircle(color = DeepCharcoal, radius = 3.6.dp.toPx(), center = Offset(rightEyeX, faceY))
                // Cute eye catchlights
                drawCircle(color = Color.White, radius = 1.3.dp.toPx(), center = Offset(leftEyeX - 1.dp.toPx(), faceY - 1.dp.toPx()))
                drawCircle(color = Color.White, radius = 1.3.dp.toPx(), center = Offset(rightEyeX - 1.dp.toPx(), faceY - 1.dp.toPx()))
            }

            // Cute Mouth
            val mouthY = faceY + 4.dp.toPx()
            if (mood == SproutMood.WARNING) {
                drawCircle(
                    color = DeepCharcoal,
                    radius = 2.6.dp.toPx(),
                    center = Offset(cx, mouthY + 2.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            } else {
                drawArc(
                    color = DeepCharcoal,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - 5.dp.toPx(), mouthY - 1.dp.toPx()),
                    size = Size(10.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Gently falling leaf when session was broken early
            if (mood == SproutMood.SLEEPY) {
                val leafX = cx + w * 0.22f + sin(fallProgress * 6.28f) * 7.dp.toPx()
                val leafY = h * 0.42f + fallProgress * (h * 0.42f)
                val leafPath = Path().apply {
                    moveTo(leafX, leafY)
                    lineTo(leafX + 7.dp.toPx(), leafY + 4.dp.toPx())
                    lineTo(leafX + 2.dp.toPx(), leafY + 8.dp.toPx())
                    close()
                }
                drawPath(path = leafPath, color = WarmCoral, alpha = 1f - fallProgress * 0.7f)
            }
        }

        // Daily Growth Stage Badge
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = WarmSlateElevated,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Text(
                text = "Stage ${effectiveStage + 1}/4 • ${growthStatus.stageName} • ${growthStatus.streakDays}d streak",
                style = MaterialTheme.typography.labelMedium,
                color = SoftSageGreen,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = captionColor,
            textAlign = TextAlign.Center
        )
    }
}

private fun DrawScope.drawCuteLeaf(
    anchor: Offset,
    angleDeg: Float,
    length: Float,
    width: Float,
    color: Color
) {
    rotate(degrees = angleDeg, pivot = anchor) {
        val path = Path().apply {
            moveTo(anchor.x, anchor.y)
            cubicTo(
                anchor.x - width, anchor.y - length * 0.35f,
                anchor.x - width * 0.75f, anchor.y - length * 0.90f,
                anchor.x, anchor.y - length
            )
            cubicTo(
                anchor.x + width * 0.75f, anchor.y - length * 0.90f,
                anchor.x + width, anchor.y - length * 0.35f,
                anchor.x, anchor.y
            )
            close()
        }
        drawPath(path = path, color = color)
    }
}
