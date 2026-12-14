package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scheduled_windows")
data class ScheduledWindowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val startMinutesOfDay: Int, // 0..1439 (e.g. 23*60 = 1380 for 11:00 PM)
    val endMinutesOfDay: Int,   // 0..1439 (e.g. 6*60+30 = 390 for 6:30 AM)
    val isEnabled: Boolean = true,
    val strictBeastMode: Boolean = false
) {
    fun isActiveNow(minuteOfDay: Int): Boolean {
        if (!isEnabled) return false
        return if (startMinutesOfDay <= endMinutesOfDay) {
            minuteOfDay in startMinutesOfDay until endMinutesOfDay
        } else {
            // Wraps across midnight
            minuteOfDay >= startMinutesOfDay || minuteOfDay < endMinutesOfDay
        }
    }

    fun formattedRange(): String =
        "${formatMin(startMinutesOfDay)} – ${formatMin(endMinutesOfDay)}"

    companion object {
        fun formatMin(totalMinutes: Int): String {
            val clamped = ((totalMinutes % 1440) + 1440) % 1440
            val h = clamped / 60
            val m = clamped % 60
            val amPm = if (h < 12) "AM" else "PM"
            val h12 = when (h % 12) {
                0 -> 12
                else -> h % 12
            }
            return String.format("%d:%02d %s", h12, m, amPm)
        }
    }
}
