package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val subjectTag: String,
    val priority: Int = PRIORITY_MEDIUM, // 1 = Low, 2 = Medium, 3 = Critical/Exam
    val estimatedPomodoros: Int = 2,
    val completedPomodoros: Int = 0,
    val scheduledTimeEpochMillis: Long? = null,
    val recurrenceRule: String = RECURRENCE_DAILY, // NONE | DAILY | WEEKDAYS | CUSTOM_DAYS
    val customDaysMask: Int = 0, // Bitmask: Mon=1..Sun=64
    val isCompleted: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val spacedRepetitionStage: Int = 0, // 0=New, 1=+1d, 2=+3d, 3=+7d, 4=+21d, 5=Mastered
    val nextReviewEpochMillis: Long? = null
) {
    companion object {
        const val PRIORITY_LOW = 1
        const val PRIORITY_MEDIUM = 2
        const val PRIORITY_CRITICAL = 3

        const val RECURRENCE_NONE = "NONE"
        const val RECURRENCE_DAILY = "DAILY"
        const val RECURRENCE_WEEKDAYS = "WEEKDAYS"
        const val RECURRENCE_CUSTOM_DAYS = "CUSTOM_DAYS"
    }
}
