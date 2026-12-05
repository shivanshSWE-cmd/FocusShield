package com.focusshield.app.data.local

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
        ORDER BY isCompleted ASC, reminderHour ASC, reminderMinute ASC, id ASC
        """
    )
    fun observeAllTasks(): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks ORDER BY reminderHour ASC, reminderMinute ASC")
    suspend fun getAllTasks(): List<StudyTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): StudyTaskEntity?

    @Query(
        """
        SELECT * FROM study_tasks
        WHERE isCompleted = 0
        ORDER BY reminderHour ASC, reminderMinute ASC
        LIMIT 1
        """
    )
    suspend fun getNextPendingTask(): StudyTaskEntity?

    @Query(
        """
        SELECT * FROM study_tasks
        WHERE isCompleted = 0
        ORDER BY reminderHour ASC, reminderMinute ASC
        LIMIT 1
        """
    )
    fun observeNextPendingTask(): Flow<StudyTaskEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<StudyTaskEntity>)

    @Update
    suspend fun updateTask(task: StudyTaskEntity)

    @Delete
    suspend fun deleteTask(task: StudyTaskEntity)

    @Query("DELETE FROM study_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query(
        """
        UPDATE study_tasks
        SET isCompleted = :completed, lastCompletedEpochDay = :epochDay
        WHERE id = :taskId
        """
    )
    suspend fun setTaskCompleted(taskId: Long, completed: Boolean, epochDay: Long?)

    @Query(
        """
        UPDATE study_tasks
        SET isCompleted = 0
        WHERE isDailyRecurring = 1
          AND isCompleted = 1
          AND (lastCompletedEpochDay IS NULL OR lastCompletedEpochDay < :todayEpochDay)
        """
    )
    suspend fun resetExpiredRecurringTasks(todayEpochDay: Long)
}
