package com.shivansh.focusshield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.MutedSkyDim
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmSlate
import com.shivansh.focusshield.ui.theme.categoryColor
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecallScreen(viewModel: FocusShieldViewModel) {
    val state by viewModel.recallState.collectAsState()
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ImportantQuestionEntity?>(null) }
    var flipMode by remember { mutableStateOf(false) }
    var cardIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = DeepCharcoal,
        floatingActionButton = {
            if (!flipMode) {
                FloatingActionButton(
                    onClick = {
                        editingItem = null
                        showEditor = true
                    },
                    containerColor = SoftSageGreen,
                    contentColor = Color(0xFF0E1710)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Important Question")
                }
            }
        }
    ) { innerPadding ->
        if (flipMode && state.questions.isNotEmpty()) {
            val item = state.questions[cardIndex % state.questions.size]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepCharcoal)
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECALL PRACTICE • ${(cardIndex % state.questions.size) + 1} / ${state.questions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSkyBlue
                    )
                    TextButton(onClick = { flipMode = false }) {
                        Text("Back to Vault", color = TextSecondary)
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable { revealed = !revealed },
                    shape = RoundedCornerShape(20.dp),
                    color = WarmSlate,
                    border = BorderStroke(1.dp, if (revealed) SoftSageGreen else SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (revealed) "ANSWER" else item.category.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (revealed) SoftSageGreen else categoryColor(item.category)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (revealed) item.answer else item.question,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (revealed && item.revisionNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Note: ${item.revisionNote}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSkyBlue,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = if (revealed) "Tap card to see question" else "Tap card to flip answer",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            revealed = false
                            cardIndex = (cardIndex + 1) % state.questions.size
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Review Again", color = TextPrimary)
                    }
                    Button(
                        onClick = {
                            viewModel.markQuestionReviewed(item)
                            revealed = false
                            cardIndex = (cardIndex + 1) % state.questions.size
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SoftSageGreen, contentColor = DeepCharcoal)
                    ) {
                        Text("Got It", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepCharcoal)
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Important Questions Vault",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Save exam & interview questions for calm recall and optional lock challenges.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", StudyTaskEntity.CATEGORY_STUDY, StudyTaskEntity.CATEGORY_CODING).forEach { cat ->
                            FilterChip(
                                selected = state.categoryFilter == cat,
                                onClick = { viewModel.setRecallFilter(cat) },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftSageDim,
                                    selectedLabelColor = SoftSageGreen
                                )
                            )
                        }
                        FilterChip(
                            selected = state.starredOnly,
                            onClick = { viewModel.toggleStarredOnly() },
                            label = { Text("Starred") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MutedSkyDim,
                                selectedLabelColor = MutedSkyBlue
                            )
                        )
                    }
                }

                item {
                    Button(
                        onClick = {
                            cardIndex = 0
                            revealed = false
                            flipMode = true
                        },
                        enabled = state.questions.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MutedSkyBlue, contentColor = DeepCharcoal)
                    ) {
                        Text("Start Flashcard Flip Practice (${state.questions.size})", fontWeight = FontWeight.SemiBold)
                    }
                }

                items(items = state.questions, key = { it.id }) { item ->
                    ImportantQuestionCard(
                        item = item,
                        onToggleStar = { viewModel.toggleQuestionStar(item) },
                        onEdit = {
                            editingItem = item
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteQuestion(item) }
                    )
                }
            }
        }
    }

    if (showEditor) {
        QuestionEditorDialog(
            initial = editingItem,
            onDismiss = { showEditor = false },
            onSave = { id, cat, q, a, note, starred ->
                viewModel.saveImportantQuestion(id, cat, q, a, note, starred)
                showEditor = false
            }
        )
    }
}

@Composable
private fun ImportantQuestionCard(
    item: ImportantQuestionEntity,
    onToggleStar: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarmSlate,
        border = BorderStroke(1.dp, if (item.isStarred) SoftSageDim else SubtleBorder)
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
                    text = "${item.category} • Reviewed ${item.timesReviewed}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = categoryColor(item.category)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            imageVector = FocusShieldIcons.StarOutline,
                            contentDescription = "Star",
                            tint = if (item.isStarred) SoftSageGreen else TextMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(text = item.question, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = item.answer, style = MaterialTheme.typography.bodyMedium, color = SoftSageGreen)
            if (item.revisionNote.isNotBlank()) {
                Text(text = "Note: ${item.revisionNote}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditorDialog(
    initial: ImportantQuestionEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, Boolean) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: StudyTaskEntity.CATEGORY_STUDY) }
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var answer by remember { mutableStateOf(initial?.answer ?: "") }
    var note by remember { mutableStateOf(initial?.revisionNote ?: "") }
    var starred by remember { mutableStateOf(initial?.isStarred ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlate,
        title = { Text(if (initial == null) "Save Important Question" else "Edit Question", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(StudyTaskEntity.CATEGORY_STUDY, StudyTaskEntity.CATEGORY_CODING).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                    FilterChip(
                        selected = starred,
                        onClick = { starred = !starred },
                        label = { Text(if (starred) "Starred" else "Normal") }
                    )
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Question") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("Key Answer") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Quick Revision Note (optional)") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initial?.id ?: 0L, category, question, answer, note, starred) },
                enabled = question.isNotBlank() && answer.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SoftSageGreen, contentColor = DeepCharcoal)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
