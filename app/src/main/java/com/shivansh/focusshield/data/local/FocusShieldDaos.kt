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
    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, scheduledTimeEpochMillis ASC, id DESC")
    fun observeAllTasks(): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, id DESC")
    suspend fun getAllTasks(): List<StudyTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): StudyTaskEntity?

    @Query("SELECT * FROM study_tasks WHERE isCompleted = 0 ORDER BY scheduledTimeEpochMillis ASC, id DESC LIMIT 1")
    suspend fun getNextPendingTask(): StudyTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<StudyTaskEntity>)

    @Update
    suspend fun updateTask(task: StudyTaskEntity)

    @Delete
    suspend fun deleteTask(task: StudyTaskEntity)
}

@Dao
interface ImportantQuestionDao {
    @Query("SELECT * FROM important_questions ORDER BY isStarred DESC, nextReviewEpochMillis ASC, id DESC")
    fun observeAllQuestions(): Flow<List<ImportantQuestionEntity>>

    @Query("SELECT * FROM important_questions ORDER BY isStarred DESC, RANDOM() LIMIT :limit")
    suspend fun getChallengeQuestions(limit: Int = 6): List<ImportantQuestionEntity>

    @Query("SELECT * FROM important_questions")
    suspend fun getAllQuestions(): List<ImportantQuestionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: ImportantQuestionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<ImportantQuestionEntity>)

    @Update
    suspend fun updateQuestion(question: ImportantQuestionEntity)

    @Delete
    suspend fun deleteQuestion(question: ImportantQuestionEntity)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startTimeEpochMillis DESC LIMIT 60")
    fun observeRecentSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startTimeEpochMillis >= :sinceMillis ORDER BY startTimeEpochMillis DESC")
    fun observeSessionsSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startTimeEpochMillis >= :sinceMillis ORDER BY startTimeEpochMillis DESC")
    suspend fun getSessionsSince(sinceMillis: Long): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Query(
        """
        UPDATE focus_sessions
        SET actualDurationSec = :actualDurationSec,
            endTimeEpochMillis = :endTimeEpochMillis,
            status = :status,
            xpEarned = :xpEarned
        WHERE id = :sessionId
        """
    )
    suspend fun finishSession(
        sessionId: Long,
        actualDurationSec: Int,
        endTimeEpochMillis: Long,
        status: String,
        xpEarned: Int = 0
    )

    @Query("UPDATE focus_sessions SET blockedAttemptsCount = blockedAttemptsCount + 1 WHERE id = :sessionId")
    suspend fun incrementBlockedAttempts(sessionId: Long)
}

@Dao
interface MonitoredAppDao {
    @Query("SELECT * FROM monitored_apps ORDER BY isMonitored DESC, appName ASC")
    fun observeAllApps(): Flow<List<MonitoredAppEntity>>

    @Query("SELECT * FROM monitored_apps WHERE isMonitored = 1")
    suspend fun getMonitoredApps(): List<MonitoredAppEntity>

    @Query("SELECT * FROM monitored_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppByPackage(packageName: String): MonitoredAppEntity?

    @Query("SELECT * FROM monitored_apps")
    suspend fun getAllApps(): List<MonitoredAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApp(app: MonitoredAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApps(apps: List<MonitoredAppEntity>)
}

@Dao
interface ScheduledWindowDao {
    @Query("SELECT * FROM scheduled_windows ORDER BY startMinutesOfDay ASC, id ASC")
    fun observeAllWindows(): Flow<List<ScheduledWindowEntity>>

    @Query("SELECT * FROM scheduled_windows WHERE isEnabled = 1")
    suspend fun getEnabledWindows(): List<ScheduledWindowEntity>

    @Query("SELECT * FROM scheduled_windows")
    suspend fun getAllWindows(): List<ScheduledWindowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWindow(window: ScheduledWindowEntity): Long

    @Delete
    suspend fun deleteWindow(window: ScheduledWindowEntity)
}

@Dao
interface DailyStatDao {
    @Query("SELECT * FROM daily_stats WHERE dayEpochKey >= :fromDayKey ORDER BY dayEpochKey ASC")
    fun observeStatsSince(fromDayKey: Long): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats WHERE dayEpochKey = :dayKey LIMIT 1")
    suspend fun getStatForDay(dayKey: Long): DailyStatEntity?

    @Query("SELECT * FROM daily_stats WHERE dayEpochKey >= :fromDayKey ORDER BY dayEpochKey ASC")
    suspend fun getStatsSince(fromDayKey: Long): List<DailyStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStat(stat: DailyStatEntity)
}

@Dao
interface CognitiveDao {
    @Query("SELECT * FROM cognitive_attempts ORDER BY timestampEpochMillis DESC LIMIT 60")
    fun observeRecentAttempts(): Flow<List<CognitiveAttemptEntity>>

    @Query("SELECT * FROM cognitive_attempts ORDER BY timestampEpochMillis DESC LIMIT 60")
    suspend fun getRecentAttempts(): List<CognitiveAttemptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: CognitiveAttemptEntity): Long

    @Query("SELECT * FROM iq_reports ORDER BY createdAtEpochMillis DESC")
    fun observeAllReports(): Flow<List<IqReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: IqReportEntity): Long
}
