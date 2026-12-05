package com.focusshield.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents a daily study task with an optional exact reminder time and daily recurrence.
 */
@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val subjectTag: String,
    val reminderHour: Int,
    val reminderMinute: Int,
    val isDailyRecurring: Boolean = true,
    val isCompleted: Boolean = false,
    val lastCompletedEpochDay: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)
