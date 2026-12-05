package com.shivansh.focusshield.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.components.CyberCircuitCanvas
import com.shivansh.focusshield.ui.theme.AmberAlert
import com.shivansh.focusshield.ui.theme.AmberDim
import com.shivansh.focusshield.ui.theme.CrimsonDim
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * Full-screen Pitch-Black Lock Overlay featuring:
 * - Tabular Monospace MM:SS countdown
 * - Growing Cyber-Circuit visual
 * - Collapsible Study Utility Dock (Zero-Unlock whitelisted apps)
 * - 3-Question Flashcard Unlock Gate (or 60-char fallback if empty)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LockOverlayContent(
    remainingMillis: Long,
    plannedDurationSec: Int,
    activeTaskTitle: String,
    triggerSource: String,
    penaltyMultiplier: Int,
    whitelistedTools: List<AppRuleEntity>,
    gateFlashcards: List<FlashcardEntity>,
    onReturnToStudy: () -> Unit,
    onLaunchStudyTool: (String) -> Unit,
    onEmergencyAbort: () -> Unit
) {
    val context = LocalContext.current
    var showDock by remember { mutableStateOf(false) }
    var showGate by remember { mutableStateOf(false) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var wrongFeedback by remember { mutableStateOf(false) }
    var fallbackText by remember { mutableStateOf("") }

    val progress = if (plannedDurationSec > 0) {
        1f - (remainingMillis.toFloat() / (plannedDurationSec * 1000f)).coerceIn(0f, 1f)
    } else {
        0.2f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .systemBarsPadding()
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CrimsonDim,
                border = BorderStroke(1.dp, CrimsonWarning)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = CrimsonWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$triggerSource • ${penaltyMultiplier}x PENALTY",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonWarning
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 62.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = CrimsonWarning
            )

            Spacer(modifier = Modifier.height(10.dp))

            CyberCircuitCanvas(
                growthProgress = progress,
                hasRecentBrokenBranch = false,
                completedNodesCount = 0
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = FocusShieldIcons.Book,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ACTIVE STUDY OBJECTIVE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Text(
                        text = activeTaskTitle.ifBlank { "Deep Study Session" },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onReturnToStudy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = "Return to FocusShield Workspace",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (whitelistedTools.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showDock = !showDock },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan)
                ) {
                    Text(
                        text = if (showDock) "Hide Study Utility Dock" else "Open Whitelisted Study Tools (${whitelistedTools.size})",
                        color = ElectricCyan
                    )
                }

                if (showDock) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkSlate,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            whitelistedTools.forEach { tool ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NeonGreenDim,
                                    border = BorderStroke(1.dp, NeonGreen),
                                    modifier = Modifier.clickable {
                                        launchWhitelistedPackage(context, tool.packageName)
                                        onLaunchStudyTool(tool.packageName)
                                    }
                                ) {
                                    Text(
                                        text = tool.appName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonGreen,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(onClick = { showGate = !showGate }) {
                Text(
                    text = if (showGate) "Cancel Early Exit" else "Emergency Early Exit (3-Card Gate + 2x Penalty)",
                    color = TextMuted
                )
            }

            if (showGate) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = DarkSlate,
                    border = BorderStroke(1.dp, AmberAlert)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (gateFlashcards.size >= 3 && solvedCount < 3) {
                            val currentCard = gateFlashcards[solvedCount % gateFlashcards.size]
                            val options = remember(currentCard.id, solvedCount) {
                                listOf(
                                    currentCard.answer,
                                    currentCard.distractor1,
                                    currentCard.distractor2,
                                    currentCard.distractor3
                                ).shuffled()
                            }

                            Text(
                                text = "ACTIVE RECALL GATE (${solvedCount + 1} / 3)",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberAlert
                            )
                            Text(
                                text = currentCard.question,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            if (wrongFeedback) {
                                Text(
                                    text = "Incorrect — streak reset to 0/3.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonWarning
                                )
                            }

                            options.forEach { option ->
                                OutlinedButton(
                                    onClick = {
                                        if (option == currentCard.answer) {
                                            wrongFeedback = false
                                            solvedCount += 1
                                        } else {
                                            wrongFeedback = true
                                            solvedCount = 0
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Text(
                                        text = option,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else if (gateFlashcards.size >= 3 && solvedCount >= 3) {
                            Text(
                                text = "3/3 Recall Verified. Aborting escalates today's auto-lock to ${
                                    (penaltyMultiplier * 2).coerceAtMost(4)
                                }x penalty.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonWarning
                            )
                            Button(
                                onClick = onEmergencyAbort,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonWarning,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Confirm Early Abort")
                            }
                        } else {
                            // Fallback if user deleted all flashcards
                            val phrase = PreferencesManager.EMERGENCY_FRICTION_PHRASE
                            Text(
                                text = "Type exact 60-char phrase: $phrase",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberAlert
                            )
                            OutlinedTextField(
                                value = fallbackText,
                                onValueChange = { next ->
                                    if (next.length - fallbackText.length <= 2) fallbackText = next
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CrimsonWarning,
                                    unfocusedBorderColor = SlateBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                            LinearProgressIndicator(
                                progress = { (fallbackText.length.toFloat() / phrase.length).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = CrimsonWarning
                            )
                            Button(
                                onClick = onEmergencyAbort,
                                enabled = fallbackText == phrase,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonWarning)
                            ) {
                                Text("Confirm Early Abort")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Module A3: 5-Second Pre-Launch Intent & Breathing Gate ("One Sec" Pattern).
 */
@Composable
fun IntentGateOverlayContent(
    appName: String,
    onGrantFiveMinPass: (purpose: String) -> Unit,
    onCancelAndGoHome: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(5) }
    var purposeInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breath")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )

    val isPurposeValid = purposeInput.trim().length >= 12
    val canProceed = secondsLeft == 0 && isPurposeValid

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier
                .size(136.dp)
                .scale(pulse),
            shape = CircleShape,
            color = AmberDim,
            border = BorderStroke(2.dp, AmberAlert)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (secondsLeft > 0) "${secondsLeft}s" else "READY",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp),
                    color = AmberAlert
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Pause before opening $appName",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "State your study purpose (min 12 chars) or wait 5 seconds. Grants a 5-min pass, then auto-locks.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = purposeInput,
            onValueChange = { purposeInput = it },
            label = { Text("Study purpose (e.g., Check DBMS lecture)") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = SlateBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${purposeInput.trim().length} / 12 characters",
            style = MaterialTheme.typography.labelMedium,
            color = if (isPurposeValid) NeonGreen else TextSecondary
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = { onGrantFiveMinPass(purposeInput.trim()) },
            enabled = canProceed,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = Color.Black
            )
        ) {
            Text(
                text = if (secondsLeft > 0) "Breathe (${secondsLeft}s)..." else "Enter for 5-Min Study Pass",
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onCancelAndGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, NeonGreen)
        ) {
            Text("Back to Studying", color = NeonGreen, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Module B3: Draggable Floating Countdown Pill shown while using a whitelisted study utility mid-lock.
 */
@Composable
fun FloatingCountdownPillContent(
    remainingMillis: Long,
    onExpandOverlay: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = DarkSlate,
        border = BorderStroke(1.5.dp, NeonGreen),
        modifier = Modifier.clickable { onExpandOverlay() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = FocusShieldIcons.Shield,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.labelMedium,
                color = NeonGreen,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun launchWhitelistedPackage(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    } else {
        Toast.makeText(context, "Unable to launch $packageName", Toast.LENGTH_SHORT).show()
    }
}
