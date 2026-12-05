package com.shivansh.focusshield.domain

import com.shivansh.focusshield.data.local.PreferencesManager
import java.time.LocalDateTime

/**
 * Escalating Cooldown Penalty Engine:
 * Base lock = 12 minutes. Early aborts escalate today's multiplier 1x -> 2x -> 4x (12m -> 24m -> 48m),
 * resetting automatically at 04:00 AM local time.
 */
object PenaltyCalculator {

    fun currentPenaltyDayKey(now: LocalDateTime = LocalDateTime.now()): Long {
        // Subtract 4 hours so the penalty cycle rolls over at 04:00 AM.
        return now.minusHours(4).toLocalDate().toEpochDay()
    }

    fun effectiveMultiplier(storedMultiplier: Int, storedDayKey: Long): Int {
        val todayKey = currentPenaltyDayKey()
        return if (storedDayKey == todayKey) storedMultiplier.coerceIn(1, 4) else 1
    }

    fun nextEscalatedMultiplier(currentMultiplier: Int, storedDayKey: Long): Int {
        val active = effectiveMultiplier(currentMultiplier, storedDayKey)
        return when (active) {
            1 -> 2
            2 -> 4
            else -> 4
        }
    }

    fun computeAutoLockMinutes(storedMultiplier: Int, storedDayKey: Long): Int {
        val multiplier = effectiveMultiplier(storedMultiplier, storedDayKey)
        return PreferencesManager.BASE_LOCK_MINUTES * multiplier
    }
}
