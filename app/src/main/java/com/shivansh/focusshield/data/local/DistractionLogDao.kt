package com.shivansh.focusshield.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DistractionLogDao {

    @Query("SELECT * FROM distraction_logs ORDER BY timestampEpochMillis DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<DistractionLogEntity>>

    @Query("SELECT * FROM distraction_logs WHERE timestampEpochMillis >= :sinceMillis ORDER BY timestampEpochMillis DESC")
    fun observeLogsSince(sinceMillis: Long): Flow<List<DistractionLogEntity>>

    @Query("SELECT * FROM distraction_logs ORDER BY timestampEpochMillis DESC")
    suspend fun getAllLogs(): List<DistractionLogEntity>

    @Query(
        """
        SELECT COUNT(*) FROM distraction_logs
        WHERE packageName = :packageName
          AND triggerType = 'SHORTS_NODE_DETECTED'
          AND timestampEpochMillis >= :sinceMillis
        """
    )
    suspend fun countRecentShortsBlocks(packageName: String, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: DistractionLogEntity): Long
}
