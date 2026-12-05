package com.shivansh.focusshield.domain

import com.shivansh.focusshield.alarm.StudyAlarmScheduler
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Automated Ebbinghaus Spaced-Repetition Scheduler for both Study Tasks (+1d, +3d, +7d, +21d)
 * and SM-2 Flashcards.
 */
class SpacedRepetitionScheduler(
    private val alarmScheduler: StudyAlarmScheduler
) {

    fun advanceTaskRevision(task: StudyTaskEntity, nowMillis: Long = System.currentTimeMillis()): StudyTaskEntity {
        val nextStage = (task.spacedRepetitionStage + 1).coerceAtMost(5)
        val intervalDays = when (nextStage) {
            1 -> 1L
            2 -> 3L
            3 -> 7L
            4 -> 21L
            else -> 0L
        }
        val nextReviewMillis = if (intervalDays > 0L) {
            nowMillis + TimeUnit.DAYS.toMillis(intervalDays)
        } else {
            null
        }
        val updated = task.copy(
            isCompleted = true,
            completedAtEpochMillis = nowMillis,
            spacedRepetitionStage = nextStage,
            nextReviewEpochMillis = nextReviewMillis
        )
        if (nextReviewMillis != null) {
            alarmScheduler.scheduleSpacedRevisionAlarm(updated, nextReviewMillis)
        }
        return updated
    }

    fun resetTaskForRevision(task: StudyTaskEntity): StudyTaskEntity =
        task.copy(
            isCompleted = false,
            nextReviewEpochMillis = null
        )

    fun applySm2Review(
        card: FlashcardEntity,
        recalledCorrectly: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): FlashcardEntity {
        val quality = if (recalledCorrectly) 4 else 1
        val newEase = max(
            1.3f,
            card.easeFactor + (0.1f - (5 - quality) * (0.08f + (5 - quality) * 0.02f))
        )
        val newInterval = if (!recalledCorrectly) {
            1
        } else {
            when (card.intervalDays) {
                0 -> 1
                1 -> 3
                else -> (card.intervalDays * newEase).roundToInt().coerceAtLeast(3)
            }
        }
        val nextDue = nowMillis + TimeUnit.DAYS.toMillis(newInterval.toLong())
        return card.copy(
            easeFactor = newEase,
            intervalDays = newInterval,
            dueEpochMillis = nextDue
        )
    }

    companion object {
        fun stageLabel(stage: Int): String = when (stage) {
            0 -> "New"
            1 -> "+1d Review"
            2 -> "+3d Review"
            3 -> "+7d Review"
            4 -> "+21d Review"
            else -> "Mastered"
        }
    }
}
