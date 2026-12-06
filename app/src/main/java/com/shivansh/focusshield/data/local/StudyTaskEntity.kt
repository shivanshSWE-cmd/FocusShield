package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val category: String = CATEGORY_STUDY, // Study | Coding | Reminder
    val scheduledTimeEpochMillis: Long? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CATEGORY_STUDY = "Study"
        const val CATEGORY_CODING = "Coding"
        const val CATEGORY_REMINDER = "Reminder"
    }
}
