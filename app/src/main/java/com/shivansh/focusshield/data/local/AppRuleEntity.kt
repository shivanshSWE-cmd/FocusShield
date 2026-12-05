package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val ruleType: String, // FULL_BLOCK | SHORTS_REELS_ONLY | INTENT_GATE_5S | WHITELIST_STUDY_TOOL | ALLOW
    val dailyQuotaMinutes: Int = 0,
    val usedTodayMinutes: Int = 0,
    val scrollThresholdSeconds: Int = 45
) {
    companion object {
        const val RULE_ALLOW = "ALLOW"
        const val RULE_SHORTS_REELS_ONLY = "SHORTS_REELS_ONLY"
        const val RULE_INTENT_GATE_5S = "INTENT_GATE_5S"
        const val RULE_FULL_BLOCK = "FULL_BLOCK"
        const val RULE_WHITELIST_STUDY_TOOL = "WHITELIST_STUDY_TOOL"
    }
}
