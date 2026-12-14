package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "important_questions")
data class ImportantQuestionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val category: String = StudyTaskEntity.CATEGORY_STUDY, // Study | Coding
    val question: String,
    val answer: String,
    val revisionNote: String = "",
    val isStarred: Boolean = false,
    val timesReviewed: Int = 0,
    val lastReviewedEpochMillis: Long? = null,
    val masteredCount: Int = 0,
    val nextReviewEpochMillis: Long = 0L
)
