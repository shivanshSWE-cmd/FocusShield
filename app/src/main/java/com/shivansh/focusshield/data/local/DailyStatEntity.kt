package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_stats")
data class DailyStatEntity(
    @PrimaryKey
    val dayEpochKey: Long,
    val focusMinutes: Int = 0,
    val doomscrollMinutes: Int = 0,
    val reelsOpened: Int = 0,
    val urgesResisted: Int = 0,
    val xpEarned: Int = 0,
    val treeHealth: Int = 80,
    val hourlyUrgesCsv: String = "",
    val morningRecapShown: Boolean = false
) {
    fun hourlyUrgesList(): List<Int> {
        val parsed = hourlyUrgesCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
        return List(24) { idx -> parsed.getOrElse(idx) { 0 } }
    }

    companion object {
        fun encodeHourlyUrges(list: List<Int>): String =
            (0 until 24).joinToString(",") { idx -> list.getOrElse(idx) { 0 }.coerceAtLeast(0).toString() }
    }
}
