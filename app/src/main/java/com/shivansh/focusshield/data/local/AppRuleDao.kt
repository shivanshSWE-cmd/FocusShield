package com.shivansh.focusshield.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppRuleDao {

    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllRules(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<AppRuleEntity>)

    @Query("UPDATE app_rules SET scrollThresholdSeconds = :seconds WHERE ruleType != 'WHITELIST_STUDY_TOOL' AND ruleType != 'ALLOW'")
    suspend fun updateGlobalScrollThreshold(seconds: Int)

    @Query("UPDATE app_rules SET ruleType = 'ALLOW' WHERE ruleType = 'WHITELIST_STUDY_TOOL' AND packageName != :keepPackageName")
    suspend fun clearOtherWhitelistedApps(keepPackageName: String)

    @Query("UPDATE app_rules SET ruleType = 'FULL_BLOCK' WHERE ruleType = 'WHITELIST_STUDY_TOOL' AND packageName = :packageName")
    suspend fun demoteScrollingWhitelistApp(packageName: String)
}
