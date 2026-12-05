package com.shivansh.focusshield.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {

    @Query("SELECT * FROM focus_sessions ORDER BY startTimeEpochMillis DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startTimeEpochMillis >= :sinceMillis ORDER BY startTimeEpochMillis DESC")
    fun observeSessionsSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startTimeEpochMillis DESC")
    suspend fun getAllSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<FocusSessionEntity>)

    @Query(
        """
        UPDATE focus_sessions
        SET actualDurationSec = :actualDurationSec,
            endTimeEpochMillis = :endTimeEpochMillis,
            status = :status
        WHERE id = :sessionId
        """
    )
    suspend fun finishSession(
        sessionId: Long,
        actualDurationSec: Int,
        endTimeEpochMillis: Long,
        status: String
    )

    @Query(
        """
        UPDATE focus_sessions
        SET blockedAttemptsCount = blockedAttemptsCount + 1
        WHERE id = :sessionId
        """
    )
    suspend fun incrementBlockedAttempts(sessionId: Long)
}
