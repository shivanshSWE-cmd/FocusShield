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
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmSlate

/**
 * BrainPill-style subtle, non-touchable live Reels/Shorts counter pill displayed via
 * TYPE_ACCESSIBILITY_OVERLAY only while actively viewing Reels or Shorts.
 * Never blocks swiping or taps, and disappears immediately on exit.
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

    fun updateAndShow(sessionSwipes: Int, sessionSeconds: Int, dailyReels: Int) {
        sessionSwipesState = sessionSwipes
        sessionSecondsState = sessionSeconds
        dailyReelsState = dailyReels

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
                    val accent = when {
                        sessionSwipesState >= 7 || sessionSecondsState >= 70 -> WarmCoral
                        sessionSwipesState >= 5 || sessionSecondsState >= 45 -> MutedSkyBlue
                        else -> SoftSageGreen
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = WarmSlate.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FocusShieldIcons.SproutLeaf,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${sessionSwipesState}/8 Reels • ${sessionSecondsState}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                            Text(
                                text = "(${dailyReelsState} today)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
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
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 116
        }

        runCatching {
            windowManager.addView(root, params)
            container = root
        }
    }

    fun hide() {
        val view = container ?: return
        container = null
        runCatching {
            if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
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
