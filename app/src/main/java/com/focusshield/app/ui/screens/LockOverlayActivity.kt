package com.focusshield.app.ui.screens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.MainActivity
import com.focusshield.app.service.FocusLockForegroundService
import com.focusshield.app.ui.components.LockOverlayContent
import com.focusshield.app.ui.theme.FocusShieldTheme
import kotlinx.coroutines.delay

/**
 * Fallback & dedicated full-screen Pitch-Black Lock Activity when the user opens
 * the lock notification or when SYSTEM_ALERT_WINDOW is not yet granted.
 */
class LockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FocusShieldApp

        // Block hardware Back gesture/button while lock countdown is active.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Intentionally ignored while lock is active.
                }
            }
        )

        setContent {
            FocusShieldTheme {
                val prefs by app.container.focusLockRepository.preferencesFlow
                    .collectAsState(initial = null)
                var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

                LaunchedEffect(Unit) {
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                val current = prefs
                val remaining = current?.remainingMillis(nowMillis) ?: 0L

                LaunchedEffect(current, remaining) {
                    if (current != null && remaining <= 0L) {
                        app.container.focusLockRepository.completeActiveLockIfExpired()
                        finish()
                    }
                }

                if (current != null && remaining > 0L) {
                    LockOverlayContent(
                        remainingMillis = remaining,
                        activeTaskTitle = current.activeTaskTitle,
                        triggerSource = current.activeTriggerSource,
                        emergencyAbortEnabled = current.emergencyAbortEnabled,
                        onReturnToStudy = {
                            FocusLockForegroundService.hideOverlay(this@LockOverlayActivity)
                            startActivity(
                                Intent(this@LockOverlayActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                            )
                            finish()
                        },
                        onEmergencyAbort = {
                            FocusLockForegroundService.emergencyAbort(this@LockOverlayActivity)
                            finish()
                        }
                    )
                }
            }
        }
    }
}
