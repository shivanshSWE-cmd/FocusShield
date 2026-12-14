package com.shivansh.focusshield.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import java.util.Locale

/**
 * Hard Stopping Cue HUD: Sleek non-intrusive top-edge floating pill shown during active
 * short-form feed scrolling. Gently shifts from Calm Sage Green (#7FB069) to Warm Sand
 * Amber (#D4A373) — never harsh red — displaying elapsed scroll duration + daily total.
 */
class ReelsCounterOverlay(private val context: Context) : LifecycleOwner, SavedStateRegistryOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var container: FrameLayout? = null
    private var lifecycleInit = false

    private var sessionSwipesState by mutableIntStateOf(0)
    private var sessionSecondsState by mutableIntStateOf(0)
    private var dailyReelsState by mutableIntStateOf(0)
    private var thresholdSecondsState by mutableIntStateOf(90)

    fun updateAndShow(
        sessionSwipes: Int,
        sessionSeconds: Int,
        dailyReels: Int,
        thresholdSeconds: Int = 90
    ) {
        sessionSwipesState = sessionSwipes
        sessionSecondsState = sessionSeconds
        dailyReelsState = dailyReels
        thresholdSecondsState = thresholdSeconds

        if (container?.isAttachedToWindow == true) return

        if (!lifecycleInit) {
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleInit = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val root = FrameLayout(context).apply {
            setViewTreeLifecycleOwner(this@ReelsCounterOverlay)
            setViewTreeSavedStateRegistryOwner(this@ReelsCounterOverlay)
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    val shiftWarning = sessionSwipesState >= 5 ||
                        sessionSecondsState >= (thresholdSecondsState / 2) ||
                        sessionSecondsState >= 300
                    val accent = if (shiftWarning) WarmSandAmber else CalmSageGreen
                    val mins = sessionSecondsState / 60
                    val secs = sessionSecondsState % 60
                    val durationFormatted = String.format(Locale.US, "%02dm %02ds", mins, secs)

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = WarmSlateSurface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = FocusShieldIcons.SproutLeaf,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Scrolling: $durationFormatted • ${sessionSwipesState}/8",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                            Text(
                                text = "(${dailyReelsState} today)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedCoolGray
                            )
                        }
                    }
                }
            }
        }
        root.addView(composeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 104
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
