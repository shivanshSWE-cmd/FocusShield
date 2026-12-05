package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val subjectTag: String,
    val question: String,
    val answer: String,
    val distractor1: String,
    val distractor2: String,
    val distractor3: String,
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val dueEpochMillis: Long = System.currentTimeMillis()
)
