package com.shivansh.focusshield.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.Brush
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
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.WarmSandAmber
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
 * Evolving 5-Stage Living Tree Companion ("Sprout"):
 * - Stages 0..4 driven by Focus XP & daily streaks:
 *   0: Seed & Sprout | 1: Young Sapling | 2: Rooted Tree |
 *   3: Flourishing Canopy | 4: Blossom & Firefly Elder Tree
 * - Reacts to Tree Health (0..100): continuous doomscrolling wilts foliage toward
 *   Warm Sand Amber; Present Sessions, Mindful Pause resists, and Recall boost health
 *   and unlock blossoms + glowing fireflies.
 */
@Composable
fun SproutMascot(
    mood: SproutMood,
    growthStatus: PlantGrowthStatus = PlantGrowthStatus(0, "Seed & Sprout", 0, 0, 0, "Novice", 85),
    growthProgress: Float = 0f,
    captionOverride: String? = null,
    mascotSize: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sprout_tree")
    val swayAngle by transition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )
    val breathScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val fireflyPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fireflies"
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

    val healthRatio by animateFloatAsState(
        targetValue = (growthStatus.treeHealth / 100f).coerceIn(0.15f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "health_spring"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(mood) {
        while (true) {
            delay(3800L)
            if (mood != SproutMood.SLEEPY) {
                isBlinking = true
                delay(140L)
                isBlinking = false
            }
        }
    }

    val effectiveStage = if (mood == SproutMood.FOCUSING && growthProgress > 0.55f && growthStatus.stage < 4) {
        (growthStatus.stage + 1).coerceAtMost(4)
    } else {
        growthStatus.stage.coerceIn(0, 4)
    }

    val isWilted = mood == SproutMood.WARNING || mood == SproutMood.SLEEPY || growthStatus.treeHealth < 45

    val caption = captionOverride ?: when {
        mood == SproutMood.FOCUSING -> "Deep Sanctuary active. Your tree absorbs calm focus."
        mood == SproutMood.WARNING -> "Foliage wilting from short-form scroll. Take a breath."
        mood == SproutMood.SLEEPY -> "A branch drooped after an early exit. One calm session restores it."
        growthStatus.treeHealth < 50 -> "Tree needs calm focus or Mindful Pauses to bounce back."
        else -> "Every urge resisted and Present Session grows your sanctuary."
    }

    val captionColor = when {
        mood == SproutMood.FOCUSING -> CalmSageGreen
        isWilted -> WarmSandAmber
        else -> MutedCoolGray
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(mascotSize)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val soilY = h * 0.72f

            // Calm Breathing Radial Aura
            val auraRadius = w * 0.44f * breathScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isWilted) WarmSandAmber else CalmSageGreen).copy(
                            alpha = if (mood == SproutMood.FOCUSING) 0.24f else 0.14f
                        ),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.44f),
                    radius = auraRadius
                ),
                radius = auraRadius,
                center = Offset(cx, h * 0.44f)
            )

            val droopDeg = when {
                mood == SproutMood.WARNING -> 13f
                growthStatus.treeHealth < 45 -> 9f
                else -> 0f
            }

            val sagePrimary = if (isWilted) Color(0xFF969A64) else CalmSageGreen
            val sageBright = if (isWilted) WarmSandAmber.copy(alpha = 0.85f) else Color(0xFF9ED186)
            val trunkBrown = Color(0xFF6B5344)

            val stemHeight = when (effectiveStage) {
                0 -> h * 0.15f
                1 -> h * 0.25f
                2 -> h * 0.34f
                3 -> h * 0.40f
                else -> h * 0.44f
            }
            val topY = soilY - stemHeight

            rotate(degrees = swayAngle * (0.45f + healthRatio * 0.4f), pivot = Offset(cx, soilY)) {
                // Trunk / Curved Stem scaling thickness cleanly across 5 stages
                val trunkWidth = when (effectiveStage) {
                    0 -> 4.dp.toPx()
                    1 -> 5.5.dp.toPx()
                    2 -> 8.dp.toPx()
                    3 -> 10.dp.toPx()
                    else -> 11.5.dp.toPx()
                }
                val trunkPath = Path().apply {
                    moveTo(cx, soilY)
                    quadraticTo(cx - w * 0.025f, (soilY + topY) * 0.52f, cx, topY + 6.dp.toPx())
                }
                drawPath(
                    path = trunkPath,
                    color = if (effectiveStage >= 2) trunkBrown else Color(0xFF5D9251),
                    style = Stroke(width = trunkWidth, cap = StrokeCap.Round)
                )

                // Stage 0+: Lower cotyledon leaves / basal shoots
                val babySize = w * 0.11f * breathScale
                drawTreeLeaf(
                    anchor = Offset(cx, soilY - stemHeight * 0.45f),
                    angleDeg = -46f + droopDeg,
                    length = babySize,
                    width = babySize * 0.60f,
                    color = sagePrimary
                )
                drawTreeLeaf(
                    anchor = Offset(cx, soilY - stemHeight * 0.45f),
                    angleDeg = 46f - droopDeg,
                    length = babySize,
                    width = babySize * 0.60f,
                    color = sageBright
                )

                // Stage 1+: Upper Sapling Leaves
                if (effectiveStage >= 1 && effectiveStage < 2) {
                    val midLen = w * 0.16f * breathScale
                    drawTreeLeaf(
                        anchor = Offset(cx, topY + 6.dp.toPx()),
                        angleDeg = -54f + droopDeg,
                        length = midLen,
                        width = midLen * 0.56f,
                        color = sageBright
                    )
                    drawTreeLeaf(
                        anchor = Offset(cx, topY + 6.dp.toPx()),
                        angleDeg = 54f - droopDeg,
                        length = midLen,
                        width = midLen * 0.56f,
                        color = sagePrimary
                    )
                }

                // Stage 2+: Side Branches + Lush Layered Canopy Clusters
                if (effectiveStage >= 2) {
                    val branchY = soilY - stemHeight * 0.62f
                    drawLine(
                        color = trunkBrown,
                        start = Offset(cx, branchY),
                        end = Offset(cx - w * 0.14f, branchY - h * 0.08f),
                        strokeWidth = 4.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = trunkBrown,
                        start = Offset(cx, branchY - h * 0.03f),
                        end = Offset(cx + w * 0.15f, branchY - h * 0.10f),
                        strokeWidth = 4.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    val canopyScale = when (effectiveStage) {
                        2 -> 0.84f
                        3 -> 1.0f
                        else -> 1.12f
                    } * breathScale

                    // Layered organic foliage puffs
                    drawCircle(
                        color = sagePrimary.copy(alpha = 0.88f),
                        radius = w * 0.15f * canopyScale,
                        center = Offset(cx - w * 0.15f, topY + h * 0.08f)
                    )
                    drawCircle(
                        color = sagePrimary.copy(alpha = 0.90f),
                        radius = w * 0.16f * canopyScale,
                        center = Offset(cx + w * 0.15f, topY + h * 0.07f)
                    )
                    drawCircle(
                        color = sageBright,
                        radius = w * 0.19f * canopyScale,
                        center = Offset(cx, topY - h * 0.02f)
                    )
                }

                // Stage 3+: Upper Crown Leaf Cluster
                if (effectiveStage >= 3) {
                    drawCircle(
                        color = Color(0xFFB3DF9D).copy(alpha = if (isWilted) 0.45f else 0.90f),
                        radius = w * 0.12f * breathScale,
                        center = Offset(cx - w * 0.06f, topY - h * 0.10f)
                    )
                    drawCircle(
                        color = sagePrimary,
                        radius = w * 0.11f * breathScale,
                        center = Offset(cx + w * 0.09f, topY - h * 0.08f)
                    )
                }

                // Stage 4: Blossoms & Floating Calm Fireflies
                if (effectiveStage >= 4 && !isWilted) {
                    val blossomCenters = listOf(
                        Offset(cx - w * 0.13f, topY + h * 0.04f),
                        Offset(cx + w * 0.03f, topY - h * 0.09f),
                        Offset(cx + w * 0.16f, topY + h * 0.06f)
                    )
                    blossomCenters.forEach { center ->
                        for (i in 0 until 5) {
                            val rad = Math.toRadians((i * 72.0) - 90.0)
                            val px = center.x + (cos(rad) * 4.2.dp.toPx()).toFloat()
                            val py = center.y + (sin(rad) * 4.2.dp.toPx()).toFloat()
                            drawCircle(
                                color = Color(0xFFECE8E1),
                                radius = 2.6.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                        drawCircle(color = WarmSandAmber, radius = 2.2.dp.toPx(), center = center)
                    }
                }
            }

            // Orbiting Calm Fireflies when healthy & Stage >= 2 or Focusing
            if (!isWilted && (effectiveStage >= 2 || mood == SproutMood.FOCUSING)) {
                val fx1 = cx - w * 0.29f + cos(fireflyPhase) * 8.dp.toPx()
                val fy1 = h * 0.30f + sin(fireflyPhase * 1.3f) * 6.dp.toPx()
                val fx2 = cx + w * 0.28f + sin(fireflyPhase) * 7.dp.toPx()
                val fy2 = h * 0.36f + cos(fireflyPhase * 1.1f) * 7.dp.toPx()
                drawCircle(color = WarmSandAmber.copy(alpha = 0.78f), radius = 2.5.dp.toPx(), center = Offset(fx1, fy1))
                drawCircle(color = CalmSageGreen.copy(alpha = 0.85f), radius = 2.3.dp.toPx(), center = Offset(fx2, fy2))
            }

            // Matte Terracotta Sanctuary Pot with Subtle Face
            val potTopW = w * 0.38f
            val potBotW = w * 0.28f
            val potTopY = soilY
            val potBotY = h * 0.94f

            drawOval(
                color = Color(0xFF2B2420),
                topLeft = Offset(cx - potTopW * 0.45f, potTopY - 4.dp.toPx()),
                size = Size(potTopW * 0.90f, 8.dp.toPx())
            )

            val potPath = Path().apply {
                moveTo(cx - potTopW * 0.5f, potTopY)
                lineTo(cx + potTopW * 0.5f, potTopY)
                lineTo(cx + potBotW * 0.5f, potBotY - 4.dp.toPx())
                quadraticTo(cx, potBotY + 3.dp.toPx(), cx - potBotW * 0.5f, potBotY - 4.dp.toPx())
                close()
            }
            drawPath(path = potPath, color = Color(0xFF8C624A))

            drawRoundRect(
                color = Color(0xFFA07257),
                topLeft = Offset(cx - potTopW * 0.54f, potTopY - 2.dp.toPx()),
                size = Size(potTopW * 1.08f, 8.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Calm Kawaii Expression on Pot
            val faceY = (potTopY + potBotY) * 0.54f
            val leftEyeX = cx - w * 0.062f
            val rightEyeX = cx + w * 0.062f

            if (mood == SproutMood.SLEEPY || isBlinking) {
                drawArc(
                    color = MatteObsidian,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(leftEyeX - 3.5.dp.toPx(), faceY - 1.5.dp.toPx()),
                    size = Size(7.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = MatteObsidian,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(rightEyeX - 3.5.dp.toPx(), faceY - 1.5.dp.toPx()),
                    size = Size(7.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                drawCircle(color = MatteObsidian, radius = 2.9.dp.toPx(), center = Offset(leftEyeX, faceY))
                drawCircle(color = MatteObsidian, radius = 2.9.dp.toPx(), center = Offset(rightEyeX, faceY))
                drawCircle(color = Color.White, radius = 1.dp.toPx(), center = Offset(leftEyeX - 0.8.dp.toPx(), faceY - 0.8.dp.toPx()))
                drawCircle(color = Color.White, radius = 1.dp.toPx(), center = Offset(rightEyeX - 0.8.dp.toPx(), faceY - 0.8.dp.toPx()))
            }

            // Mouth reaction
            val mouthY = faceY + 3.5.dp.toPx()
            if (isWilted) {
                drawArc(
                    color = MatteObsidian,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - 4.dp.toPx(), mouthY),
                    size = Size(8.dp.toPx(), 4.5.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                drawArc(
                    color = MatteObsidian,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - 4.dp.toPx(), mouthY - 1.dp.toPx()),
                    size = Size(8.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Falling leaf when broken early / wilted
            if (mood == SproutMood.SLEEPY || mood == SproutMood.WARNING) {
                val leafX = cx + w * 0.22f + sin(fallProgress * 6.28f) * 6.dp.toPx()
                val leafY = h * 0.40f + fallProgress * (h * 0.44f)
                val leafPath = Path().apply {
                    moveTo(leafX, leafY)
                    lineTo(leafX + 6.dp.toPx(), leafY + 3.5.dp.toPx())
                    lineTo(leafX + 2.dp.toPx(), leafY + 7.dp.toPx())
                    close()
                }
                drawPath(path = leafPath, color = WarmSandAmber, alpha = 1f - fallProgress * 0.7f)
            }
        }

        // Growth Stage & Tree Vitality Pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = WarmSlateElevated,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Text(
                text = "Stage ${effectiveStage + 1}/5 • ${growthStatus.stageName} • Health ${growthStatus.treeHealth}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (isWilted) WarmSandAmber else CalmSageGreen,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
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

private fun DrawScope.drawTreeLeaf(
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
