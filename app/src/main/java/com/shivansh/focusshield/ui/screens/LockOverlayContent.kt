package com.shivansh.focusshield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.components.SproutMascot
import com.shivansh.focusshield.ui.components.SproutMood
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmCoralDim
import com.shivansh.focusshield.ui.theme.WarmSlate

@Composable
fun LockOverlayContent(
    remainingMillis: Long,
    plannedDurationSec: Int,
    activeTaskTitle: String,
    triggerSource: String,
    allowedAppName: String,
    requireQuestionsUnlock: Boolean,
    challengeQuestions: List<ImportantQuestionEntity>,
    onReturnToFocusShield: () -> Unit,
    onOpenAllowedApp: () -> Unit,
    onEmergencyUnlock: () -> Unit
) {
    var showEarlyExit by remember { mutableStateOf(false) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var wrongAttempt by remember { mutableStateOf(false) }

    val progress = if (plannedDurationSec > 0) {
        1f - (remainingMillis.toFloat() / (plannedDurationSec * 1000f)).coerceIn(0f, 1f)
    } else 0f

    val sproutMood = if (triggerSource == "AUTO_DOOMSCROLL") SproutMood.WARNING else SproutMood.FOCUSING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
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
                color = WarmCoralDim,
                border = BorderStroke(1.dp, WarmCoral)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarmCoral, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (triggerSource == "AUTO_DOOMSCROLL") "REELS/SHORTS BREATHER" else "12-MIN FOCUS LOCK",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmCoral
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SproutMascot(
                mood = sproutMood,
                growthProgress = progress,
                mascotSize = 112.dp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 58.sp),
                color = WarmCoral
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlate,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "CURRENT FOCUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSkyBlue
                    )
                    Text(
                        text = activeTaskTitle.ifBlank { "Calm Study Focus" },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Phone calls are always allowed.",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onReturnToFocusShield,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftSageGreen,
                    contentColor = Color(0xFF0E1710)
                )
            ) {
                Text("Return to FocusShield", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            if (allowedAppName.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenAllowedApp,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MutedSkyBlue)
                ) {
                    Text("Open $allowedAppName", color = MutedSkyBlue, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(onClick = { showEarlyExit = !showEarlyExit }) {
                Text(
                    text = if (showEarlyExit) "Keep Focusing" else "Need to Unlock Early?",
                    color = TextMuted
                )
            }

            if (showEarlyExit) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (requireQuestionsUnlock && challengeQuestions.size >= 3 && solvedCount < 3) {
                            val current = challengeQuestions[solvedCount % challengeQuestions.size]
                            val otherAnswers = challengeQuestions
                                .filter { it.id != current.id }
                                .map { it.answer }
                                .distinct()
                                .take(2)
                            val options = remember(current.id, solvedCount) {
                                (listOf(current.answer) + otherAnswers).distinct().shuffled()
                            }

                            Text(
                                text = "ANSWER 3 IMPORTANT QUESTIONS (${solvedCount + 1}/3)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSkyBlue
                            )
                            Text(
                                text = current.question,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            if (wrongAttempt) {
                                Text("Not quite — streak reset to 0/3.", style = MaterialTheme.typography.labelMedium, color = WarmCoral)
                            }
                            options.forEach { option ->
                                OutlinedButton(
                                    onClick = {
                                        if (option == current.answer) {
                                            wrongAttempt = false
                                            solvedCount += 1
                                        } else {
                                            wrongAttempt = true
                                            solvedCount = 0
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = option,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (requireQuestionsUnlock && challengeQuestions.size >= 3) {
                                    "3/3 Important Questions answered. Ending early will make Sprout sleepy."
                                } else {
                                    "Ending this lock early will drop a leaf and make Sprout sleepy."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Button(
                                onClick = onEmergencyUnlock,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = WarmCoral, contentColor = Color(0xFF220A0A))
                            ) {
                                Text("End Lock Early", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CornerCountdownPillContent(
    remainingMillis: Long,
    onTap: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = WarmSlate,
        border = BorderStroke(1.dp, SoftSageGreen),
        modifier = Modifier.clickable { onTap() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = FocusShieldIcons.SproutLeaf,
                contentDescription = null,
                tint = SoftSageGreen,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.labelMedium,
                color = SoftSageGreen
            )
        }
    }
}
