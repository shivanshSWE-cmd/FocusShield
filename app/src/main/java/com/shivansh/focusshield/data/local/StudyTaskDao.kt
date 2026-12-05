package com.shivansh.focusshield.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyTaskDao {

    @Query(
        """
        SELECT * FROM study_tasks
        ORDER BY isCompleted ASC, priority DESC, scheduledTimeEpochMillis ASC, id ASC
        """
    )
    fun observeAllTasks(): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks ORDER BY priority DESC, scheduledTimeEpochMillis ASC")
    suspend fun getAllTasks(): List<StudyTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): StudyTaskEntity?

    @Query(
        """
        SELECT * FROM study_tasks
        WHERE isCompleted = 0
        ORDER BY priority DESC, scheduledTimeEpochMillis ASC
        LIMIT 1
        """
    )
    suspend fun getNextPendingTask(): StudyTaskEntity?

    @Query(
        """
        SELECT * FROM study_tasks
        WHERE nextReviewEpochMillis IS NOT NULL
          AND nextReviewEpochMillis <= :nowMillis
          AND spacedRepetitionStage < 5
        ORDER BY nextReviewEpochMillis ASC
        """
    )
    fun observeDueRevisions(nowMillis: Long): Flow<List<StudyTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<StudyTaskEntity>)

    @Update
    suspend fun updateTask(task: StudyTaskEntity)

    @Delete
    suspend fun deleteTask(task: StudyTaskEntity)

    @Query(
        """
        UPDATE study_tasks
        SET completedPomodoros = completedPomodoros + 1
        WHERE id = :taskId
        """
    )
    suspend fun incrementCompletedPomodoro(taskId: Long)

    @Query(
        """
        UPDATE study_tasks
        SET isCompleted = 0
        WHERE recurrenceRule != 'NONE'
          AND isCompleted = 1
          AND completedAtEpochMillis IS NOT NULL
          AND completedAtEpochMillis < :todayStartMillis
        """
    )
    suspend fun resetRecurringTasksBefore(todayStartMillis: Long)
}
