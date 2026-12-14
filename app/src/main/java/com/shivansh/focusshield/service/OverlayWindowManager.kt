package com.shivansh.focusshield.service

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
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
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.ui.screens.CornerCountdownPillContent
import com.shivansh.focusshield.ui.screens.LockOverlayContent
import com.shivansh.focusshield.ui.theme.FocusShieldTheme

/**
 * Manages WindowManager overlays in two modes:
 * 1. FULL_LOCK: Matte Obsidian lock screen with Evolving Tree companion, tabular MM:SS timer,
 *    Beast Mode badge, quick Recall mini-card, 1 Allowed Utility dock, and Phone Call exemption.
 * 2. CORNER_PILL: Non-intrusive top-corner MM:SS pill while inside the 1 allowed utility app.
 */
class OverlayWindowManager(
    private val context: Context,
    private val onReturnToFocusShield: () -> Unit,
    private val onOpenAllowedApp: () -> Unit,
    private val onEmergencyUnlock: () -> Unit,
    private val onRecallMastered: () -> Unit
) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    enum class Mode { NONE, FULL_LOCK, CORNER_PILL }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private var activeView: FrameLayout? = null
    private var currentMode: Mode = Mode.NONE
    private var lifecycleInitialized = false

    private var remainingMillisState by mutableLongStateOf(0L)
    private var plannedDurationSecState by mutableIntStateOf(720)
    private var activeTaskTitleState by mutableStateOf("")
    private var triggerSourceState by mutableStateOf("")
    private var beastModeState by mutableStateOf(false)
    private var treeHealthState by mutableIntStateOf(85)
    private var streakDaysState by mutableIntStateOf(0)
    private var focusXpTotalState by mutableIntStateOf(0)
    private var growthStageState by mutableIntStateOf(0)
    private var allowedAppNameState by mutableStateOf("")
    private var requireQuestionsUnlockState by mutableStateOf(true)
    private var challengeQuestionsState by mutableStateOf<List<ImportantQuestionEntity>>(emptyList())

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun updateState(
        remainingMillis: Long,
        plannedDurationSec: Int,
        activeTaskTitle: String,
        triggerSource: String,
        beastMode: Boolean,
        treeHealth: Int,
        streakDays: Int,
        focusXpTotal: Int,
        growthStage: Int,
        allowedAppName: String,
        requireQuestionsUnlock: Boolean,
        challengeQuestions: List<ImportantQuestionEntity>
    ) {
        remainingMillisState = remainingMillis
        plannedDurationSecState = plannedDurationSec
        activeTaskTitleState = activeTaskTitle
        triggerSourceState = triggerSource
        beastModeState = beastMode
        treeHealthState = treeHealth
        streakDaysState = streakDays
        focusXpTotalState = focusXpTotal
        growthStageState = growthStage
        allowedAppNameState = allowedAppName
        requireQuestionsUnlockState = requireQuestionsUnlock
        challengeQuestionsState = challengeQuestions
    }

    fun showFullLock(): Boolean {
        if (!canDrawOverlays()) return false
        if (currentMode == Mode.FULL_LOCK && activeView?.isAttachedToWindow == true) return true
        hide()

        ensureLifecycleResumed()
        val container = object : FrameLayout(context) {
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

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    LockOverlayContent(
                        remainingMillis = remainingMillisState,
                        plannedDurationSec = plannedDurationSecState,
                        activeTaskTitle = activeTaskTitleState,
                        triggerSource = triggerSourceState,
                        beastMode = beastModeState,
                        treeHealth = treeHealthState,
                        streakDays = streakDaysState,
                        focusXpTotal = focusXpTotalState,
                        growthStage = growthStageState,
                        allowedAppName = allowedAppNameState,
                        requireQuestionsUnlock = requireQuestionsUnlockState,
                        challengeQuestions = challengeQuestionsState,
                        onReturnToFocusShield = onReturnToFocusShield,
                        onOpenAllowedApp = onOpenAllowedApp,
                        onEmergencyUnlock = onEmergencyUnlock,
                        onRecallMastered = onRecallMastered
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

        return attach(container, params, Mode.FULL_LOCK)
    }

    fun showCornerPill(): Boolean {
        if (!canDrawOverlays()) return false
        if (currentMode == Mode.CORNER_PILL && activeView?.isAttachedToWindow == true) return true
        hide()

        ensureLifecycleResumed()
        val container = FrameLayout(context).apply {
            setViewTreeLifecycleOwner(this@OverlayWindowManager)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindowManager)
            setViewTreeViewModelStoreOwner(this@OverlayWindowManager)
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    CornerCountdownPillContent(
                        remainingMillis = remainingMillisState,
                        onTap = { showFullLock() }
                    )
                }
            }
        }
        container.addView(composeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 104
        }

        return attach(container, params, Mode.CORNER_PILL)
    }

    fun hide() {
        val view = activeView
        activeView = null
        currentMode = Mode.NONE
        if (view != null) {
            runCatching {
                if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
            }
        }
        if (lifecycleInitialized) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    fun release() {
        hide()
        if (lifecycleInitialized) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        viewModelStore.clear()
    }

    private fun ensureLifecycleResumed() {
        if (!lifecycleInitialized) {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleInitialized = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    private fun attach(view: FrameLayout, params: WindowManager.LayoutParams, mode: Mode): Boolean {
        return try {
            windowManager.addView(view, params)
            activeView = view
            currentMode = mode
            true
        } catch (_: Throwable) {
            false
        }
    }
}
