package com.shivansh.focusshield.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.ui.screens.FloatingCountdownPillContent
import com.shivansh.focusshield.ui.screens.IntentGateOverlayContent
import com.shivansh.focusshield.ui.screens.LockOverlayContent
import com.shivansh.focusshield.ui.theme.FocusShieldTheme

/**
 * Manages WindowManager SYSTEM_ALERT_WINDOW overlays for:
 * 1. Full-Screen Lock Overlay (with Study Utility Dock & 3-Flashcard Gate)
 * 2. Draggable Floating Countdown Pill (while using a whitelisted study tool)
 * 3. 5-Second Pre-Launch Intent & Breathing Gate
 */
class OverlayWindowManager(
    private val context: Context,
    private val onReturnToStudy: () -> Unit,
    private val onLaunchStudyTool: (String) -> Unit,
    private val onEmergencyAbort: () -> Unit,
    private val onGrantIntentPass: (packageName: String, purpose: String) -> Unit,
    private val onCancelIntentGate: () -> Unit
) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    enum class OverlayMode { NONE, FULL_LOCK, PILL, INTENT_GATE }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private var activeView: FrameLayout? = null
    private var activeMode: OverlayMode = OverlayMode.NONE
    private var isLifecycleInit = false

    private var remainingMillisState by mutableLongStateOf(0L)
    private var plannedDurationSecState by mutableIntStateOf(720)
    private var activeTaskTitleState by mutableStateOf("")
    private var triggerSourceState by mutableStateOf("")
    private var penaltyMultiplierState by mutableIntStateOf(1)
    private var whitelistedToolsState by mutableStateOf<List<AppRuleEntity>>(emptyList())
    private var gateFlashcardsState by mutableStateOf<List<FlashcardEntity>>(emptyList())

    private var intentGatePackageState by mutableStateOf("")
    private var intentGateAppNameState by mutableStateOf("")

    val currentMode: OverlayMode get() = activeMode

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun updateLockData(
        remainingMillis: Long,
        plannedDurationSec: Int,
        activeTaskTitle: String,
        triggerSource: String,
        penaltyMultiplier: Int,
        whitelistedTools: List<AppRuleEntity>,
        gateFlashcards: List<FlashcardEntity>
    ) {
        remainingMillisState = remainingMillis
        plannedDurationSecState = plannedDurationSec
        activeTaskTitleState = activeTaskTitle
        triggerSourceState = triggerSource
        penaltyMultiplierState = penaltyMultiplier
        whitelistedToolsState = whitelistedTools
        gateFlashcardsState = gateFlashcards
    }

    fun showFullLock(): Boolean {
        if (!canDrawOverlays()) return false
        if (activeMode == OverlayMode.FULL_LOCK && activeView?.isAttachedToWindow == true) return true
        hide()

        ensureLifecycleResumed()
        val container = createBackBlockingContainer()
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    LockOverlayContent(
                        remainingMillis = remainingMillisState,
                        plannedDurationSec = plannedDurationSecState,
                        activeTaskTitle = activeTaskTitleState,
                        triggerSource = triggerSourceState,
                        penaltyMultiplier = penaltyMultiplierState,
                        whitelistedTools = whitelistedToolsState,
                        gateFlashcards = gateFlashcardsState,
                        onReturnToStudy = onReturnToStudy,
                        onLaunchStudyTool = onLaunchStudyTool,
                        onEmergencyAbort = onEmergencyAbort
                    )
                }
            }
        }
        container.addView(composeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        return attachView(container, params, OverlayMode.FULL_LOCK)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showFloatingPill(): Boolean {
        if (!canDrawOverlays()) return false
        if (activeMode == OverlayMode.PILL && activeView?.isAttachedToWindow == true) return true
        hide()

        ensureLifecycleResumed()
        val container = FrameLayout(context).apply {
            setViewTreeLifecycleOwner(this@OverlayWindowManager)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindowManager)
            setViewTreeViewModelStoreOwner(this@OverlayWindowManager)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 110
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    FloatingCountdownPillContent(
                        remainingMillis = remainingMillisState,
                        onExpandOverlay = { showFullLock() }
                    )
                }
            }
        }
        container.addView(composeView)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (initialTouchX - event.rawX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    moved
                }
                else -> false
            }
        }

        return attachView(container, params, OverlayMode.PILL)
    }

    fun showIntentGate(packageName: String, appName: String): Boolean {
        if (!canDrawOverlays()) return false
        hide()
        intentGatePackageState = packageName
        intentGateAppNameState = appName

        ensureLifecycleResumed()
        val container = createBackBlockingContainer()
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    IntentGateOverlayContent(
                        appName = intentGateAppNameState,
                        onGrantFiveMinPass = { purpose ->
                            hide()
                            onGrantIntentPass(intentGatePackageState, purpose)
                        },
                        onCancelAndGoHome = {
                            hide()
                            onCancelIntentGate()
                        }
                    )
                }
            }
        }
        container.addView(composeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        return attachView(container, params, OverlayMode.INTENT_GATE)
    }

    fun hide() {
        val view = activeView
        activeView = null
        activeMode = OverlayMode.NONE
        if (view != null) {
            runCatching {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            }
        }
        if (isLifecycleInit) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    fun release() {
        hide()
        if (isLifecycleInit) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        viewModelStore.clear()
    }

    private fun ensureLifecycleResumed() {
        if (!isLifecycleInit) {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            isLifecycleInit = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    private fun createBackBlockingContainer(): FrameLayout =
        object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK ||
                    event.keyCode == KeyEvent.KEYCODE_APP_SWITCH
                ) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@OverlayWindowManager)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindowManager)
            setViewTreeViewModelStoreOwner(this@OverlayWindowManager)
        }

    private fun attachView(
        view: FrameLayout,
        params: WindowManager.LayoutParams,
        mode: OverlayMode
    ): Boolean {
        return try {
            windowManager.addView(view, params)
            activeView = view
            activeMode = mode
            true
        } catch (_: Throwable) {
            false
        }
    }
}
