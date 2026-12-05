package com.shivansh.focusshield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.subjectColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlashcardsScreen(viewModel: FocusShieldViewModel) {
    val state by viewModel.flashcardsState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var quizMode by remember { mutableStateOf(false) }
    var quizIndex by remember { mutableIntStateOf(0) }
    var quizScore by remember { mutableIntStateOf(0) }
    var lastAnswerStatus by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = PitchBlack,
        floatingActionButton = {
            if (!quizMode) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = NeonGreen,
                    contentColor = Color.Black
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Flashcard")
                }
            }
        }
    ) { innerPadding ->
        if (quizMode && state.cards.isNotEmpty()) {
            val card = state.cards[quizIndex % state.cards.size]
            val options = remember(card.id, quizIndex) {
                listOf(card.answer, card.distractor1, card.distractor2, card.distractor3).shuffled()
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack)
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RAPID QUIZ • ${quizIndex + 1}/${state.cards.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    TextButton(onClick = { quizMode = false }) {
                        Text("Exit Quiz", color = CrimsonWarning)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSlate,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = card.subjectTag.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = subjectColor(card.subjectTag)
                        )
                        Text(
                            text = card.question,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                    }
                }

                options.forEach { opt ->
                    OutlinedButton(
                        onClick = {
                            val correct = opt == card.answer
                            viewModel.reviewFlashcard(card, correct)
                            if (correct) {
                                quizScore += 1
                                lastAnswerStatus = "Correct! Next interval updated."
                            } else {
                                lastAnswerStatus = "Missed — Answer: ${card.answer}"
                            }
                            quizIndex = (quizIndex + 1) % state.cards.size
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text(
                            text = opt,
                            color = TextPrimary,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                lastAnswerStatus?.let { status ->
                    Text(
                        text = "$status (Score: $quizScore)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (status.startsWith("Correct")) NeonGreen else CrimsonWarning
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack)
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Active Recall Flashcards",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${state.cards.size} cards • ${state.dueCardsCount} due for review",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElectricCyan
                    )
                }

                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "DAA", "DBMS", "DA", "COI", "Coding").forEach { tag ->
                            FilterChip(
                                selected = state.selectedSubject == tag,
                                onClick = { viewModel.setCardSubjectFilter(tag) },
                                label = { Text(tag) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonGreenDim,
                                    selectedLabelColor = NeonGreen
                                )
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                quizIndex = 0
                                quizScore = 0
                                lastAnswerStatus = null
                                quizMode = true
                            },
                            enabled = state.cards.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = Color.Black
                            )
                        ) {
                            Text("Rapid Quiz", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showBulkDialog = true },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, ElectricCyan)
                        ) {
                            Text("Bulk Import", color = ElectricCyan)
                        }
                    }
                }

                items(items = state.cards, key = { it.id }) { card ->
                    FlashcardListCard(
                        card = card,
                        onDelete = { viewModel.deleteFlashcard(card) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateFlashcardDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { tag, q, a, d1, d2, d3 ->
                viewModel.createFlashcard(tag, q, a, d1, d2, d3)
                showCreateDialog = false
            }
        )
    }

    if (showBulkDialog) {
        BulkImportDialog(
            onDismiss = { showBulkDialog = false },
            onImport = { tag, text ->
                viewModel.importBulkFlashcards(tag, text)
                showBulkDialog = false
            }
        )
    }
}

@Composable
private fun FlashcardListCard(card: FlashcardEntity, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = DarkSlate,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${card.subjectTag} • Interval ${card.intervalDays}d",
                    style = MaterialTheme.typography.labelMedium,
                    color = subjectColor(card.subjectTag)
                )
                Text(text = card.question, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = "Ans: ${card.answer}", style = MaterialTheme.typography.bodyMedium, color = NeonGreen)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun CreateFlashcardDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, String) -> Unit
) {
    var tag by remember { mutableStateOf("DAA") }
    var q by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    var d1 by remember { mutableStateOf("") }
    var d2 by remember { mutableStateOf("") }
    var d3 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSlate,
        title = { Text("Create Flashcard", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Question") })
                OutlinedTextField(value = a, onValueChange = { a = it }, label = { Text("Correct Answer") })
                OutlinedTextField(value = d1, onValueChange = { d1 = it }, label = { Text("Distractor 1") })
                OutlinedTextField(value = d2, onValueChange = { d2 = it }, label = { Text("Distractor 2") })
                OutlinedTextField(value = d3, onValueChange = { d3 = it }, label = { Text("Distractor 3") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(tag, q, a, d1, d2, d3) },
                enabled = q.isNotBlank() && a.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color.Black)
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun BulkImportDialog(
    onDismiss: () -> Unit,
    onImport: (String, String) -> Unit
) {
    var tag by remember { mutableStateOf("DAA") }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSlate,
        title = { Text("Bulk Q&A Import", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste one card per line:\nQuestion | Answer | Distractor1 | Distractor2 | Distractor3",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Subject Tag") }, singleLine = true)
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Cards (| or :: separated)") },
                    modifier = Modifier.height(140.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(tag, rawText) },
                enabled = rawText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color.Black)
            ) { Text("Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
