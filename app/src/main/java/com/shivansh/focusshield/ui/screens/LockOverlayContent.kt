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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.domain.PlantGrowthStatus
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.components.SproutMascot
import com.shivansh.focusshield.ui.components.SproutMood
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.SubtleMutedText
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSandDim
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.WarmSlateSurface

@Composable
fun LockOverlayContent(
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
    challengeQuestions: List<ImportantQuestionEntity>,
    onReturnToFocusShield: () -> Unit,
    onOpenAllowedApp: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    onRecallMastered: () -> Unit = {}
) {
    var showEarlyExit by remember { mutableStateOf(false) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var wrongAttempt by remember { mutableStateOf(false) }

    // Lightweight Active Recall Mini-Card drawer state
    var miniCardIdx by remember { mutableIntStateOf(0) }
    var miniCardFlipped by remember { mutableStateOf(false) }

    val progress = if (plannedDurationSec > 0) {
        1f - (remainingMillis.toFloat() / (plannedDurationSec * 1000f)).coerceIn(0f, 1f)
    } else 0f

    val sproutMood = if (triggerSource == "AUTO_DOOMSCROLL") SproutMood.WARNING else SproutMood.FOCUSING
    val stageName = when (growthStage) {
        4 -> "Blossom Elder Tree"
        3 -> "Flourishing Canopy"
        2 -> "Rooted Tree"
        1 -> "Young Sapling"
        else -> "Seed & Sprout"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MatteObsidian)
            .systemBarsPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp)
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
                color = WarmSandDim,
                border = BorderStroke(1.dp, WarmSandAmber)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarmSandAmber, modifier = Modifier.size(15.dp))
                    Text(
                        text = when {
                            beastMode -> "BEAST MODE • NO EARLY EXIT"
                            triggerSource == "AUTO_DOOMSCROLL" -> "DOOMSCROLL INTERVENTION"
                            triggerSource == "SCHEDULED_WINDOW" -> "SCHEDULED SANCTUARY"
                            else -> "PRESENT FOCUS LOCK"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSandAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SproutMascot(
                mood = sproutMood,
                growthStatus = PlantGrowthStatus(
                    stage = growthStage,
                    stageName = stageName,
                    todayStudyMinutes = 0,
                    streakDays = streakDays,
                    focusXpTotal = focusXpTotal,
                    tierName = "",
                    treeHealth = treeHealth
                ),
                growthProgress = progress,
                mascotSize = 110.dp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 56.sp),
                color = WarmSandAmber
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "PRESENT SESSION",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen
                    )
                    Text(
                        text = activeTaskTitle.ifBlank { "Deep Focus Sanctuary" },
                        style = MaterialTheme.typography.titleLarge,
                        color = AlabasterText
                    )
                    Text(
                        text = "Phone calls remain 100% accessible.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedCoolGray
                    )
                }
            }

            // Active Recall Mini-Card Drawer right on Lock Screen
            if (challengeQuestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val qItem = challengeQuestions[miniCardIdx % challengeQuestions.size]
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { miniCardFlipped = !miniCardFlipped },
                    shape = RoundedCornerShape(16.dp),
                    color = WarmSlateElevated,
                    border = BorderStroke(1.dp, if (miniCardFlipped) CalmSageGreen else SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "QUICK ACTIVE RECALL • ${qItem.category.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSteelBlue
                            )
                            Text(
                                text = if (miniCardFlipped) "Answer" else "Tap to flip",
                                style = MaterialTheme.typography.labelMedium,
                                color = SubtleMutedText
                            )
                        }
                        Text(
                            text = if (miniCardFlipped) qItem.answer else qItem.question,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlabasterText
                        )
                        if (miniCardFlipped) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        onRecallMastered()
                                        miniCardFlipped = false
                                        miniCardIdx = (miniCardIdx + 1) % challengeQuestions.size
                                    }
                                ) {
                                    Text("Got It (+5 XP) -> Next", color = CalmSageGreen, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick-Launch Dock: Return to Sanctuary + 1 Whitelisted Study Utility App
            Button(
                onClick = onReturnToFocusShield,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CalmSageGreen,
                    contentColor = MatteObsidian
                )
            ) {
                Text("Return to FocusShield", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            if (allowedAppName.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenAllowedApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MutedSteelBlue)
                ) {
                    Text("Open Utility Dock: $allowedAppName", color = MutedSteelBlue, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (beastMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CalmSageDim,
                    border = BorderStroke(1.dp, CalmSageGreen.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Beast Mode Locked — Early exit & Settings disabled until 00:00",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
                TextButton(onClick = { showEarlyExit = !showEarlyExit }) {
                    Text(
                        text = if (showEarlyExit) "Keep Focusing" else "Need to Unlock Early?",
                        color = SubtleMutedText
                    )
                }

                if (showEarlyExit) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = WarmSlateSurface,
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
                                    color = MutedSteelBlue
                                )
                                Text(
                                    text = current.question,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterText
                                )
                                if (wrongAttempt) {
                                    Text("Not quite — streak reset to 0/3.", style = MaterialTheme.typography.labelMedium, color = WarmSandAmber)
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
                                            color = AlabasterText,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (requireQuestionsUnlock && challengeQuestions.size >= 3) {
                                        "3/3 Questions answered. Ending early drops tree health (-12%) and may alert your accountability partner."
                                    } else {
                                        "Ending this session early drops tree health (-12%) and alerts your accountability partner if enabled."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedCoolGray
                                )
                                Button(
                                    onClick = onEmergencyUnlock,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = WarmSandAmber, contentColor = MatteObsidian)
                                ) {
                                    Text("End Session Early", fontWeight = FontWeight.SemiBold)
                                }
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
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, CalmSageGreen),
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
                tint = CalmSageGreen,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.labelMedium,
                color = CalmSageGreen
            )
        }
    }
}
