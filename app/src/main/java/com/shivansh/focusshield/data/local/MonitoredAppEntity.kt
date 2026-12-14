package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "monitored_apps")
data class MonitoredAppEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isMonitored: Boolean = true,
    val dailyMinuteCap: Int = 30,
    val dailyOpenCap: Int = 6,
    val opensToday: Int = 0,
    val lastOpenDayKey: Long = 0L
) {
    fun effectiveOpensToday(todayKey: Long): Int =
        if (lastOpenDayKey == todayKey) opensToday else 0
}
