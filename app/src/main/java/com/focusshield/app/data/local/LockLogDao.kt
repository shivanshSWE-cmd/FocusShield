package com.focusshield.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LockLogDao {

    @Query("SELECT * FROM lock_logs ORDER BY startedAtEpochMillis DESC LIMIT 30")
    fun observeRecentLogs(): Flow<List<LockLogEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM lock_logs
        WHERE startedAtEpochMillis >= :dayStartMillis
          AND outcome = 'COMPLETED'
        """
    )
    fun observeCompletedLocksSince(dayStartMillis: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM lock_logs
        WHERE startedAtEpochMillis >= :dayStartMillis
          AND triggerSource = 'AUTO_DOOMSCROLL'
        """
    )
    fun observeDoomscrollInterventionsSince(dayStartMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LockLogEntity): Long

    @Query(
        """
        UPDATE lock_logs
        SET outcome = :outcome, actualEndedAtEpochMillis = :endedAtEpochMillis
        WHERE id = :logId
        """
    )
    suspend fun finishLog(logId: Long, outcome: String, endedAtEpochMillis: Long)
}
