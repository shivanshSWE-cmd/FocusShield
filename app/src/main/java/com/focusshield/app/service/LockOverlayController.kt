package com.focusshield.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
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
import com.focusshield.app.ui.components.LockOverlayContent
import com.focusshield.app.ui.theme.FocusShieldTheme

/**
 * Layer 2 Enforcement: Renders a non-dismissible, full-screen Compose overlay using
 * WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY (SYSTEM_ALERT_WINDOW).
 *
 * Bridges LifecycleOwner, SavedStateRegistryOwner, and ViewModelStoreOwner directly to
 * the Service-hosted ComposeView and intercepts hardware/gesture Back key presses.
 */
class LockOverlayController(
    private val context: Context,
    private val onReturnToStudy: () -> Unit,
    private val onEmergencyAbort: () -> Unit
) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private var containerView: FrameLayout? = null
    private var isInitialized = false

    private var remainingMillisState by mutableLongStateOf(0L)
    private var activeTaskTitleState by mutableStateOf("")
    private var triggerSourceState by mutableStateOf("")
    private var emergencyAbortEnabledState by mutableStateOf(true)

    val isShowing: Boolean
        get() = containerView?.isAttachedToWindow == true

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun updateState(
        remainingMillis: Long,
        activeTaskTitle: String,
        triggerSource: String,
        emergencyAbortEnabled: Boolean
    ) {
        remainingMillisState = remainingMillis
        activeTaskTitleState = activeTaskTitle
        triggerSourceState = triggerSource
        emergencyAbortEnabledState = emergencyAbortEnabled
    }

    fun show(): Boolean {
        if (!canDrawOverlays()) return false
        if (isShowing) return true

        if (!isInitialized) {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            isInitialized = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val rootContainer = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                // Swallow BACK and APP_SWITCH inside the lock overlay so it cannot be dismissed.
                if (event.keyCode == KeyEvent.KEYCODE_BACK ||
                    event.keyCode == KeyEvent.KEYCODE_APP_SWITCH
                ) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@LockOverlayController)
            setViewTreeSavedStateRegistryOwner(this@LockOverlayController)
            setViewTreeViewModelStoreOwner(this@LockOverlayController)
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FocusShieldTheme {
                    LockOverlayContent(
                        remainingMillis = remainingMillisState,
                        activeTaskTitle = activeTaskTitleState,
                        triggerSource = triggerSourceState,
                        emergencyAbortEnabled = emergencyAbortEnabledState,
                        onReturnToStudy = onReturnToStudy,
                        onEmergencyAbort = onEmergencyAbort
                    )
                }
            }
        }
        rootContainer.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Focusable (omits FLAG_NOT_FOCUSABLE) so user can type the 60-char emergency phrase if needed,
        // while dispatchKeyEvent blocks Back dismissal.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        return try {
            windowManager.addView(rootContainer, params)
            containerView = rootContainer
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun hide() {
        val view = containerView ?: return
        try {
            if (view.isAttachedToWindow) {
                windowManager.removeViewImmediate(view)
            }
        } catch (_: Throwable) {
        } finally {
            containerView = null
            if (isInitialized) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
        }
    }

    fun release() {
        hide()
        if (isInitialized) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        viewModelStore.clear()
    }
}
