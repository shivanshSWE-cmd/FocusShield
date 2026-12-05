package com.focusshield.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.focusshield.app.data.local.StudyTaskEntity
import com.focusshield.app.ui.theme.DarkSlate
import com.focusshield.app.ui.theme.DarkSlateElevated
import com.focusshield.app.ui.theme.ElectricCyan
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.SlateBorder
import com.focusshield.app.ui.theme.TextPrimary
import com.focusshield.app.ui.theme.TextSecondary
import java.util.Locale

private val SUBJECT_PRESETS = listOf("DAA", "DBMS", "Data Analytics", "Constitution", "Coding")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    initialTask: StudyTaskEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        title: String,
        subjectTag: String,
        reminderHour: Int,
        reminderMinute: Int,
        isDailyRecurring: Boolean
    ) -> Unit
) {
    var title by remember(initialTask) { mutableStateOf(initialTask?.title ?: "") }
    var subjectTag by remember(initialTask) { mutableStateOf(initialTask?.subjectTag ?: "DAA") }
    var hour by remember(initialTask) { mutableIntStateOf(initialTask?.reminderHour ?: 19) }
    var minute by remember(initialTask) { mutableIntStateOf(initialTask?.reminderMinute ?: 0) }
    var isDailyRecurring by remember(initialTask) { mutableStateOf(initialTask?.isDailyRecurring ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSlate,
        title = {
            Text(
                text = if (initialTask == null) "New Study Task" else "Edit Study Task",
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task description") },
                    placeholder = { Text("e.g., Revise B+ Trees & Indexing") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonGreen,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = NeonGreen,
                        unfocusedLabelColor = TextSecondary
                    )
                )

                Text(
                    text = "Subject Tag",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SUBJECT_PRESETS.forEach { preset ->
                        val selected = subjectTag.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { subjectTag = preset },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DarkSlateElevated,
                                selectedLabelColor = ElectricCyan,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = subjectTag,
                    onValueChange = { subjectTag = it },
                    label = { Text("Custom Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Text(
                    text = "Exact Reminder Time (24h)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TimeStepper(
                        label = "Hour",
                        valueText = String.format(Locale.US, "%02d", hour),
                        onDecrement = { hour = (hour + 23) % 24 },
                        onIncrement = { hour = (hour + 1) % 24 }
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ElectricCyan
                    )
                    TimeStepper(
                        label = "Min",
                        valueText = String.format(Locale.US, "%02d", minute),
                        onDecrement = { minute = (minute + 55) % 60 },
                        onIncrement = { minute = (minute + 5) % 60 }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Repeat Daily",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Resets every day & reschedules exact alarm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isDailyRecurring,
                        onCheckedChange = { isDailyRecurring = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = NeonGreen
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialTask?.id ?: 0L,
                        title,
                        subjectTag,
                        hour,
                        minute,
                        isDailyRecurring
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun TimeStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onDecrement,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("-", color = TextPrimary)
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            OutlinedButton(
                onClick = onIncrement,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("+", color = TextPrimary)
            }
        }
    }
}
