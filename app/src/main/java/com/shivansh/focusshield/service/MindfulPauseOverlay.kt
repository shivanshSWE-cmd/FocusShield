package com.shivansh.focusshield.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Deliberate Cognitive Friction ("Mindful Pause Gate"):
 * Intercepts short-form feed entry with a translucent glassmorphic breathing gate
 * (4s inhale / 4s exhale circle).
 * - "Return to Focus (+15 XP)" rewards instant dismissal.
 * - "I still want to scroll" requires a continuous 4-second press-and-hold with haptic ticks.
 */
class MindfulPauseOverlay(
    private val context: Context,
    private val onReturnToFocus: () -> Unit,
    private val onProceedAfterHold: (String) -> Unit
) : LifecycleOwner, SavedStateRegistryOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var container: FrameLayout? = null
    private var lifecycleInit = false

    private var reelsTodayState by mutableIntStateOf(1)
    private var appLabelState by mutableStateOf("Reels")
    private var packageNameState by mutableStateOf("")

    val isShowing: Boolean get() = container?.isAttachedToWindow == true

    fun show(packageName: String, appLabel: String, reelsToday: Int) {
        packageNameState = packageName
        appLabelState = appLabel
        reelsTodayState = reelsToday

        if (container?.isAttachedToWindow == true) return

        if (!lifecycleInit) {
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleInit = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val root = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    hide()
                    onReturnToFocus()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@MindfulPauseOverlay)
            setViewTreeSavedStateRegistryOwner(this@MindfulPauseOverlay)
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    MindfulPauseContent(
                        appLabel = appLabelState,
                        reelsOpenedToday = reelsTodayState,
                        onReturnToFocus = {
                            hide()
                            onReturnToFocus()
                        },
                        onProceedAfterHold = {
                            val pkg = packageNameState
                            hide()
                            onProceedAfterHold(pkg)
                        }
                    )
                }
            }
        }
        root.addView(composeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            windowManager.addView(root, params)
            container = root
        }
    }

    fun hide() {
        val v = container
        container = null
        if (v != null) {
            runCatching {
                if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
            }
        }
        if (lifecycleInit) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    fun release() {
        hide()
        if (lifecycleInit) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }
}

@Composable
private fun MindfulPauseContent(
    appLabel: String,
    reelsOpenedToday: Int,
    onReturnToFocus: () -> Unit,
    onProceedAfterHold: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // 4-second inhale, 4-second exhale breathing cycle
    val transition = rememberInfiniteTransition(label = "mindful_breath")
    val breathRatio by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_circle"
    )

    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<Job?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MatteObsidian.copy(alpha = 0.94f),
                        Color(0xFF14181B).copy(alpha = 0.96f),
                        MatteObsidian.copy(alpha = 0.96f)
                    )
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = WarmSlateSurface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CalmSageDim,
                    border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "MINDFUL PAUSE GATE",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                // 4s Inhale / 4s Exhale Expanding Circle
                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = size.minDimension * (0.28f + 0.19f * breathRatio)
                        drawCircle(
                            color = CalmSageDim.copy(alpha = 0.7f),
                            radius = radius * 1.15f
                        )
                        drawCircle(
                            color = CalmSageGreen.copy(alpha = 0.28f),
                            radius = radius
                        )
                        drawCircle(
                            color = CalmSageGreen,
                            radius = radius,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = if (breathRatio > 0.5f) "Inhale…" else "Exhale…",
                        style = MaterialTheme.typography.labelMedium,
                        color = AlabasterText
                    )
                }

                Text(
                    text = "You've opened $appLabel $reelsOpenedToday ${if (reelsOpenedToday == 1) "time" else "times"} today.",
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Is this intentional, or just muscle memory?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedCoolGray,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onReturnToFocus()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CalmSageGreen,
                        contentColor = MatteObsidian
                    )
                ) {
                    Text(
                        text = "Return to Focus (+15 XP)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 4-Second Continuous Hold Gate with Haptic Ticks
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    holdProgress = 0f
                                    holdJob?.cancel()
                                    holdJob = scope.launch {
                                        val start = System.currentTimeMillis()
                                        var nextTick = 0L
                                        while (isActive && isHolding) {
                                            val elapsed = System.currentTimeMillis() - start
                                            holdProgress = (elapsed / 4000f).coerceIn(0f, 1f)
                                            if (elapsed >= nextTick) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                nextTick += 380L
                                            }
                                            if (elapsed >= 4000L) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                isHolding = false
                                                onProceedAfterHold()
                                                break
                                            }
                                            delay(40L)
                                        }
                                    }
                                    tryAwaitRelease()
                                    isHolding = false
                                    holdJob?.cancel()
                                    holdProgress = 0f
                                }
                            )
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MatteObsidian,
                    border = BorderStroke(
                        1.dp,
                        if (isHolding) WarmSandAmber else SubtleBorder
                    )
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (holdProgress > 0f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(
                                    color = WarmSandAmber.copy(alpha = 0.24f),
                                    size = size.copy(width = size.width * holdProgress)
                                )
                            }
                        }
                        val remainingHold = ((1f - holdProgress) * 4f).coerceIn(0f, 4f)
                        Text(
                            text = if (isHolding) {
                                String.format("Hold steady… %.1fs", remainingHold)
                            } else {
                                "Hold 4s: I still want to scroll"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isHolding) WarmSandAmber else MutedCoolGray,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}
