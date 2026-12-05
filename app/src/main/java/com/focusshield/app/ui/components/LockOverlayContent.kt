package com.focusshield.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.focusshield.app.ui.theme.FocusShieldIcons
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusshield.app.data.local.LockLogEntity
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.service.FocusLockForegroundService
import com.focusshield.app.ui.theme.CrimsonDim
import com.focusshield.app.ui.theme.CrimsonWarning
import com.focusshield.app.ui.theme.DarkSlate
import com.focusshield.app.ui.theme.ElectricCyan
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.PitchBlack
import com.focusshield.app.ui.theme.SlateBorder
import com.focusshield.app.ui.theme.TextMuted
import com.focusshield.app.ui.theme.TextPrimary
import com.focusshield.app.ui.theme.TextSecondary

/**
 * Shared Pitch-Black (#000000) Lock Overlay UI rendered by both the SYSTEM_ALERT_WINDOW
 * WindowManager overlay and LockOverlayActivity.
 */
@Composable
fun LockOverlayContent(
    remainingMillis: Long,
    activeTaskTitle: String,
    triggerSource: String,
    emergencyAbortEnabled: Boolean,
    onReturnToStudy: () -> Unit,
    onEmergencyAbort: () -> Unit
) {
    var showEmergencyAbort by remember { mutableStateOf(false) }
    var frictionInput by remember { mutableStateOf("") }

    val requiredPhrase = PreferencesManager.EMERGENCY_FRICTION_PHRASE
    val phraseMatched = frictionInput == requiredPhrase
    val triggerLabel = when (triggerSource) {
        LockLogEntity.SOURCE_AUTO_DOOMSCROLL -> "DOOMSCROLL GUARD TRIGGERED"
        LockLogEntity.SOURCE_NOTIFICATION -> "STUDY REMINDER LOCK"
        else -> "FOCUS LOCK ACTIVE"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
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
                        text = triggerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonWarning
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = FocusLockForegroundService.formatMillis(remainingMillis),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 64.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = CrimsonWarning
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Put down the feed. Reclaim your attention.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            text = "CURRENT STUDY OBJECTIVE",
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

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onReturnToStudy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = "Return to Study Checklist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (emergencyAbortEnabled) {
                Spacer(modifier = Modifier.height(16.dp))

                TextButton(onClick = { showEmergencyAbort = !showEmergencyAbort }) {
                    Text(
                        text = if (showEmergencyAbort) "Hide Emergency Unlock" else "Emergency Unlock (60-char friction)",
                        color = TextMuted
                    )
                }

                if (showEmergencyAbort) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkSlate,
                        border = BorderStroke(1.dp, CrimsonDim)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Type this exact 60-character phrase manually (no paste):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = requiredPhrase,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonWarning
                            )

                            OutlinedTextField(
                                value = frictionInput,
                                onValueChange = { next ->
                                    // Reject bulk paste (>2 chars added in a single edit) to preserve friction.
                                    if (next.length - frictionInput.length <= 2) {
                                        frictionInput = next
                                    }
                                },
                                label = { Text("Enter 60-character phrase") },
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CrimsonWarning,
                                    unfocusedBorderColor = SlateBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )

                            LinearProgressIndicator(
                                progress = {
                                    (frictionInput.length.toFloat() / requiredPhrase.length.toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (phraseMatched) NeonGreen else CrimsonWarning,
                                trackColor = SlateBorder
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${frictionInput.length} / ${requiredPhrase.length} chars",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (phraseMatched) NeonGreen else TextSecondary
                                )
                                OutlinedButton(
                                    onClick = onEmergencyAbort,
                                    enabled = phraseMatched,
                                    border = BorderStroke(
                                        1.dp,
                                        if (phraseMatched) CrimsonWarning else SlateBorder
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = CrimsonWarning
                                    )
                                ) {
                                    Text("Abort Lock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
