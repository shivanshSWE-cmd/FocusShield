package com.shivansh.focusshield.ui.screens

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocusShieldApp

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Blocked while lock / Present Session is active
                }
            }
        )

        setContent {
            FocusShieldTheme {
                val prefs by app.container.lockEngine.preferencesFlow.collectAsState(initial = null)
                var challengeQuestions by remember { mutableStateOf<List<ImportantQuestionEntity>>(emptyList()) }
                var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    challengeQuestions = app.container.database.importantQuestionDao().getChallengeQuestions(6)
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                val current = prefs
                val remaining = current?.remainingMillis(nowMillis) ?: 0L

                LaunchedEffect(current, remaining) {
                    if (current != null && remaining <= 0L) {
                        app.container.lockEngine.completeActiveLockIfExpired()
                        finish()
                    }
                }

                if (current != null && remaining > 0L) {
                    val stage = when {
                        current.focusXpTotal >= 1400 -> 4
                        current.focusXpTotal >= 700 -> 3
                        current.focusXpTotal >= 300 -> 2
                        current.focusXpTotal >= 100 || current.streakDays >= 1 -> 1
                        else -> 0
                    }

                    LockOverlayContent(
                        remainingMillis = remaining,
                        plannedDurationSec = current.plannedDurationSec,
                        activeTaskTitle = current.activeTaskTitle,
                        triggerSource = current.activeTriggerSource,
                        beastMode = current.activeBeastMode,
                        treeHealth = current.treeHealth,
                        streakDays = current.streakDays,
                        focusXpTotal = current.focusXpTotal,
                        growthStage = stage,
                        allowedAppName = current.allowedSingleAppName,
                        requireQuestionsUnlock = current.requireQuestionsToUnlockEarly,
                        challengeQuestions = challengeQuestions,
                        onReturnToFocusShield = {
                            FocusLockForegroundService.hideOverlay(this@LockOverlayActivity)
                            startActivity(
                                Intent(this@LockOverlayActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                            )
                            finish()
                        },
                        onOpenAllowedApp = {
                            val pkg = current.allowedSingleAppPackage
                            val launch = if (pkg.isNotBlank()) packageManager.getLaunchIntentForPackage(pkg) else null
                            if (launch != null) {
                                FocusLockForegroundService.collapseToPill(this@LockOverlayActivity)
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(launch)
                                finish()
                            } else {
                                Toast.makeText(this@LockOverlayActivity, "Utility app unavailable", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onEmergencyUnlock = {
                            FocusLockForegroundService.emergencyUnlock(this@LockOverlayActivity)
                            finish()
                        },
                        onRecallMastered = {
                            scope.launch {
                                app.container.preferencesManager.addFocusXpAndStreak(
                                    xpDelta = 5,
                                    healthDelta = 2,
                                    countsForStreak = false
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
