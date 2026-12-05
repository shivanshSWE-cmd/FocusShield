package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "distraction_logs")
data class DistractionLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val triggerType: String, // DOOMSCROLL_VELOCITY | SHORTS_NODE_DETECTED | LOCKED_APP_LAUNCH | EARLY_ABORT_PENALTY
    val timestampEpochMillis: Long,
    val penaltyAppliedMinutes: Int = 0
) {
    companion object {
        const val TRIGGER_DOOMSCROLL_VELOCITY = "DOOMSCROLL_VELOCITY"
        const val TRIGGER_SHORTS_NODE_DETECTED = "SHORTS_NODE_DETECTED"
        const val TRIGGER_LOCKED_APP_LAUNCH = "LOCKED_APP_LAUNCH"
        const val TRIGGER_EARLY_ABORT_PENALTY = "EARLY_ABORT_PENALTY"
    }
}
