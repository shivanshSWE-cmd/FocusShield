package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = StudyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["taskId"]), Index(value = ["startTimeEpochMillis"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val taskId: Long? = null,
    val category: String,
    val plannedDurationSec: Int,
    val actualDurationSec: Int,
    val startTimeEpochMillis: Long,
    val endTimeEpochMillis: Long,
    val status: String, // ACTIVE | COMPLETED | BROKEN_EARLY | AUTO_TRIGGERED_LOCK
    val blockedAttemptsCount: Int = 0
) {
    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_BROKEN_EARLY = "BROKEN_EARLY"
        const val STATUS_AUTO_TRIGGERED_LOCK = "AUTO_TRIGGERED_LOCK"
    }
}
