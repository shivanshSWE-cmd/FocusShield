package com.focusshield.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Audit log for every 12-minute focus lock session (manual, reminder-triggered, or doomscroll-triggered).
 */
@Entity(tableName = "lock_logs")
data class LockLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val triggerSource: String, // MANUAL | NOTIFICATION | AUTO_DOOMSCROLL
    val targetAppPackage: String? = null,
    val linkedTaskTitle: String? = null,
    val startedAtEpochMillis: Long,
    val scheduledEndAtEpochMillis: Long,
    val actualEndedAtEpochMillis: Long? = null,
    val outcome: String = OUTCOME_ACTIVE // ACTIVE | COMPLETED | EMERGENCY_ABORTED
) {
    companion object {
        const val SOURCE_MANUAL = "MANUAL"
        const val SOURCE_NOTIFICATION = "NOTIFICATION"
        const val SOURCE_AUTO_DOOMSCROLL = "AUTO_DOOMSCROLL"

        const val OUTCOME_ACTIVE = "ACTIVE"
        const val OUTCOME_COMPLETED = "COMPLETED"
        const val OUTCOME_EMERGENCY_ABORTED = "EMERGENCY_ABORTED"
    }
}
