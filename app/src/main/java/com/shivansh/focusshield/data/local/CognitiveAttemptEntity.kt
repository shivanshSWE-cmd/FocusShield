package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cognitive_attempts",
    indices = [Index(value = ["timestampEpochMillis"])]
)
data class CognitiveAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val domain: String, // MATRIX_REASONING | DUAL_N_BACK | REVERSE_OP_SPAN | SPATIAL_ROTATION
    val difficultyTier: Int,
    val isCorrect: Boolean,
    val reactionLatencyMs: Long,
    val xpAwarded: Int,
    val timestampEpochMillis: Long = System.currentTimeMillis()
)
