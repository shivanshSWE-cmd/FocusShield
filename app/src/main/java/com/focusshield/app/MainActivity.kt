package com.focusshield.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.focusshield.app.service.ScrollGuardAccessibilityService
import com.focusshield.app.ui.navigation.FocusShieldNavGraph
import com.focusshield.app.ui.theme.FocusShieldTheme
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FocusShieldApp
        val initialOnboardingNeeded = runBlocking {
            val prefs = app.container.focusLockRepository.getSnapshot()
            !prefs.onboardingDismissed && !ScrollGuardAccessibilityService.isServiceEnabled(this@MainActivity)
        }

        setContent {
            FocusShieldTheme {
                val startOnOnboarding by remember { mutableStateOf(initialOnboardingNeeded) }
                FocusShieldNavGraph(startOnOnboarding = startOnOnboarding)
            }
        }
    }
}
