package com.shivansh.focusshield.ui.screens

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.ui.theme.AmberAlert
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import kotlin.random.Random

/**
 * Module C3: Wake-Up / Morning Study Proof Alarm Activity.
 * Cannot be dismissed with Back; requires solving 3 consecutive flashcards or 3 math equations.
 */
class MorningAlarmActivity : ComponentActivity() {

    private var ringtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Must complete study proof to dismiss alarm
                }
            }
        )

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(this, alarmUri)?.apply { play() }

        val app = application as FocusShieldApp

        setContent {
            FocusShieldTheme {
                var cards by remember { mutableStateOf<List<FlashcardEntity>>(emptyList()) }
                var useMath by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    val prefs = app.container.lockEngine.getSnapshot()
                    cards = app.container.database.flashcardDao().getRandomFlashcards(6)
                    useMath = prefs.morningAlarmProofMode == FocusShieldPreferences.PROOF_MODE_MATH || cards.size < 3
                }

                MorningProofScreen(
                    cards = cards,
                    useMath = useMath,
                    onSolved = {
                        ringtone?.stop()
                        NotificationHelper.cancelNotification(
                            this@MorningAlarmActivity,
                            NotificationHelper.MORNING_ALARM_NOTIFICATION_ID
                        )
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        ringtone?.stop()
        super.onDestroy()
    }
}

@Composable
private fun MorningProofScreen(
    cards: List<FlashcardEntity>,
    useMath: Boolean,
    onSolved: () -> Unit
) {
    var solvedCount by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var mathA by remember { mutableIntStateOf(Random.nextInt(14, 49)) }
    var mathB by remember { mutableIntStateOf(Random.nextInt(13, 39)) }
    var mathAnswerInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "MORNING STUDY PROOF ($solvedCount / 3)",
            style = MaterialTheme.typography.labelMedium,
            color = AmberAlert
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Wake Up & Engage Focus",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(20.dp))

        if (!useMath && cards.size >= 3) {
            val card = cards[solvedCount % cards.size]
            val options = remember(card.id, solvedCount) {
                listOf(card.answer, card.distractor1, card.distractor2, card.distractor3).shuffled()
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(card.subjectTag, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Text(card.question, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            options.forEach { opt ->
                OutlinedButton(
                    onClick = {
                        if (opt == card.answer) {
                            errorMsg = null
                            solvedCount += 1
                            if (solvedCount >= 3) onSolved()
                        } else {
                            errorMsg = "Wrong answer — streak reset!"
                            solvedCount = 0
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(opt, color = TextPrimary, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Solve to silence alarm:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text(
                        text = "$mathA × 2 + $mathB = ?",
                        style = MaterialTheme.typography.displayLarge,
                        color = ElectricCyan
                    )
                    OutlinedTextField(
                        value = mathAnswerInput,
                        onValueChange = { mathAnswerInput = it.filter(Char::isDigit) },
                        label = { Text("Your answer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val expected = mathA * 2 + mathB
                            if (mathAnswerInput.toIntOrNull() == expected) {
                                errorMsg = null
                                solvedCount += 1
                                if (solvedCount >= 3) {
                                    onSolved()
                                } else {
                                    mathA = Random.nextInt(14, 49)
                                    mathB = Random.nextInt(13, 39)
                                    mathAnswerInput = ""
                                }
                            } else {
                                errorMsg = "Incorrect — try again"
                                mathAnswerInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color.Black)
                    ) {
                        Text("Verify Answer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        errorMsg?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = CrimsonWarning)
        }
    }
}
