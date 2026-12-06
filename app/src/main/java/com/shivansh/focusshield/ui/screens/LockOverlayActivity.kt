package com.shivansh.focusshield.ui.screens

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.domain.PenaltyCalculator
import com.shivansh.focusshield.domain.ScrollingAppClassifier
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import kotlinx.coroutines.delay

class LockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocusShieldApp

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Blocked during active lock
                }
            }
        )

        setContent {
            FocusShieldTheme {
                val prefs by app.container.lockEngine.preferencesFlow.collectAsState(initial = null)
                val allRules by app.container.database.appRuleDao().observeAllRules()
                    .collectAsState(initial = emptyList())
                var gateCards by remember { mutableStateOf<List<FlashcardEntity>>(emptyList()) }
                var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

                LaunchedEffect(Unit) {
                    gateCards = app.container.database.flashcardDao()
                        .getDueFlashcards(System.currentTimeMillis(), 10)
                        .ifEmpty { app.container.database.flashcardDao().getRandomFlashcards(6) }
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                val current = prefs
                val remaining = current?.remainingMillis(nowMillis) ?: 0L

                LaunchedEffect(current, remaining) {
                    if (current != null && remaining <= 0L) {
                        app.container.lockEngine.completeActiveSessionIfExpired()
                        finish()
                    }
                }

                if (current != null && remaining > 0L) {
                    LockOverlayContent(
                        remainingMillis = remaining,
                        plannedDurationSec = current.plannedDurationSec,
                        activeTaskTitle = current.activeTaskTitle,
                        triggerSource = current.activeTriggerSource,
                        penaltyMultiplier = PenaltyCalculator.effectiveMultiplier(
                            current.currentDayPenaltyMultiplier,
                            current.penaltyDayKey
                        ),
                        whitelistedTools = allRules
                            .filter {
                                it.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL &&
                                    !ScrollingAppClassifier.isDisallowedScrollingApp(it.packageName, it.appName) &&
                                    !ScrollingAppClassifier.isPhoneOrCallPackage(it.packageName)
                            }
                            .take(1),
                        gateFlashcards = gateCards,
                        onReturnToStudy = {
                            FocusLockForegroundService.hideOverlay(this@LockOverlayActivity)
                            startActivity(
                                Intent(this@LockOverlayActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                            )
                            finish()
                        },
                        onLaunchStudyTool = {
                            FocusLockForegroundService.collapseToPill(this@LockOverlayActivity)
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
