package com.shivansh.focusshield.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.focusShieldPrefsV3: DataStore<Preferences> by preferencesDataStore(
    name = "focus_shield_prefs_v3"
)

data class FocusShieldPreferences(
    val lockEndTimeEpochMillis: Long = 0L,
    val activeSessionId: Long = 0L,
    val activeTaskTitle: String = "",
    val activeTriggerSource: String = "MANUAL",
    val activeSessionMode: String = FocusSessionEntity.MODE_LOCK_12M,
    val activeBeastMode: Boolean = false,
    val plannedDurationSec: Int = 720,
    val allowedSingleAppPackage: String = "",
    val allowedSingleAppName: String = "",
    val requireQuestionsToUnlockEarly: Boolean = true,
    val lastSessionBrokenEarly: Boolean = false,
    val doomscrollWarningUntilMillis: Long = 0L,
    val dailyReelsCount: Int = 0,
    val dailyReelsDayKey: Long = 0L,
    val urgesResistedCount: Int = 0,
    val urgesResistedDayKey: Long = 0L,
    val focusXpTotal: Int = 0,
    val streakDays: Int = 0,
    val lastStreakDayKey: Long = 0L,
    val treeHealth: Int = 85,
    val shortFormDetectorEnabled: Boolean = true,
    val mindfulPauseEnabled: Boolean = true,
    val continuousScrollThresholdSec: Int = 90,
    val beastModeDefaultToggle: Boolean = false,
    val accountabilityEnabled: Boolean = false,
    val accountabilityUserName: String = "User",
    val accountabilityPartnerName: String = "",
    val accountabilityPartnerPhone: String = "",
    val accountabilityDailyScrollLimitMin: Int = 45,
    val accountabilityLastAlertDayKey: Long = 0L,
    val nightlyReportHour: Int = 21,
    val nightlyReportMinute: Int = 30,
    val lastMorningRecapDayKey: Long = 0L,
    val onboardingDismissed: Boolean = false,
    val seededV3Defaults: Boolean = false,
    val seededV4Defaults: Boolean = false,
    val nBackLevel: Int = 2,
    val cognitiveGateEnabled: Boolean = false,
    val mensaSessionUntilMillis: Long = 0L
) {
    fun isLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockEndTimeEpochMillis > nowMillis

    fun isMensaSessionActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        mensaSessionUntilMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockEndTimeEpochMillis - nowMillis).coerceAtLeast(0L)

    fun effectiveReelsToday(todayKey: Long = LocalDate.now().toEpochDay()): Int =
        if (dailyReelsDayKey == todayKey) dailyReelsCount else 0

    fun effectiveUrgesResistedToday(todayKey: Long = LocalDate.now().toEpochDay()): Int =
        if (urgesResistedDayKey == todayKey) urgesResistedCount else 0

    fun xpTierName(): String = when {
        focusXpTotal >= 1200 -> "Flow Master"
        focusXpTotal >= 500 -> "Monk Mode"
        focusXpTotal >= 150 -> "Deep Worker"
        else -> "Novice"
    }
}

class PreferencesManager(private val context: Context) {

    private val directBootPrefs by lazy {
        runCatching {
            context.createDeviceProtectedStorageContext()
                .getSharedPreferences(DIRECT_BOOT_PREFS, Context.MODE_PRIVATE)
        }.getOrNull()
    }

    private object Keys {
        val LOCK_END_TIME = longPreferencesKey("lock_end_time")
        val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
        val ACTIVE_TASK_TITLE = stringPreferencesKey("active_task_title")
        val ACTIVE_TRIGGER_SOURCE = stringPreferencesKey("active_trigger_source")
        val ACTIVE_SESSION_MODE = stringPreferencesKey("active_session_mode")
        val ACTIVE_BEAST_MODE = booleanPreferencesKey("active_beast_mode")
        val PLANNED_DURATION_SEC = intPreferencesKey("planned_duration_sec")
        val ALLOWED_APP_PKG = stringPreferencesKey("allowed_single_app_pkg")
        val ALLOWED_APP_NAME = stringPreferencesKey("allowed_single_app_name")
        val REQUIRE_QUESTIONS_UNLOCK = booleanPreferencesKey("require_questions_unlock")
        val LAST_SESSION_BROKEN_EARLY = booleanPreferencesKey("last_session_broken_early")
        val DOOMSCROLL_WARNING_UNTIL = longPreferencesKey("doomscroll_warning_until")
        val DAILY_REELS_COUNT = intPreferencesKey("daily_reels_count")
        val DAILY_REELS_DAY_KEY = longPreferencesKey("daily_reels_day_key")
        val URGES_RESISTED_COUNT = intPreferencesKey("urges_resisted_count")
        val URGES_RESISTED_DAY_KEY = longPreferencesKey("urges_resisted_day_key")
        val FOCUS_XP_TOTAL = intPreferencesKey("focus_xp_total")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_STREAK_DAY_KEY = longPreferencesKey("last_streak_day_key")
        val TREE_HEALTH = intPreferencesKey("tree_health")
        val SHORT_FORM_DETECTOR_ENABLED = booleanPreferencesKey("short_form_detector_enabled")
        val MINDFUL_PAUSE_ENABLED = booleanPreferencesKey("mindful_pause_enabled")
        val CONTINUOUS_SCROLL_THRESHOLD_SEC = intPreferencesKey("continuous_scroll_threshold_sec")
        val BEAST_MODE_DEFAULT = booleanPreferencesKey("beast_mode_default")
        val ACCOUNTABILITY_ENABLED = booleanPreferencesKey("accountability_enabled")
        val ACCOUNTABILITY_USER_NAME = stringPreferencesKey("accountability_user_name")
        val ACCOUNTABILITY_PARTNER_NAME = stringPreferencesKey("accountability_partner_name")
        val ACCOUNTABILITY_PARTNER_PHONE = stringPreferencesKey("accountability_partner_phone")
        val ACCOUNTABILITY_LIMIT_MIN = intPreferencesKey("accountability_limit_min")
        val ACCOUNTABILITY_LAST_ALERT_DAY = longPreferencesKey("accountability_last_alert_day")
        val NIGHTLY_HOUR = intPreferencesKey("nightly_hour")
        val NIGHTLY_MINUTE = intPreferencesKey("nightly_minute")
        val LAST_MORNING_RECAP_DAY = longPreferencesKey("last_morning_recap_day")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val SEEDED_V3 = booleanPreferencesKey("seeded_v3")
        val SEEDED_V4 = booleanPreferencesKey("seeded_v4")
        val N_BACK_LEVEL = intPreferencesKey("n_back_level")
        val COGNITIVE_GATE_ENABLED = booleanPreferencesKey("cognitive_gate_enabled")
        val MENSA_SESSION_UNTIL = longPreferencesKey("mensa_session_until")
    }

    val preferencesFlow: Flow<FocusShieldPreferences> = context.focusShieldPrefsV3.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { p ->
            FocusShieldPreferences(
                lockEndTimeEpochMillis = p[Keys.LOCK_END_TIME] ?: 0L,
                activeSessionId = p[Keys.ACTIVE_SESSION_ID] ?: 0L,
                activeTaskTitle = p[Keys.ACTIVE_TASK_TITLE] ?: "",
                activeTriggerSource = p[Keys.ACTIVE_TRIGGER_SOURCE] ?: "MANUAL",
                activeSessionMode = p[Keys.ACTIVE_SESSION_MODE] ?: FocusSessionEntity.MODE_LOCK_12M,
                activeBeastMode = p[Keys.ACTIVE_BEAST_MODE] ?: false,
                plannedDurationSec = p[Keys.PLANNED_DURATION_SEC] ?: LOCK_DURATION_SEC,
                allowedSingleAppPackage = p[Keys.ALLOWED_APP_PKG] ?: "",
                allowedSingleAppName = p[Keys.ALLOWED_APP_NAME] ?: "",
                requireQuestionsToUnlockEarly = p[Keys.REQUIRE_QUESTIONS_UNLOCK] ?: true,
                lastSessionBrokenEarly = p[Keys.LAST_SESSION_BROKEN_EARLY] ?: false,
                doomscrollWarningUntilMillis = p[Keys.DOOMSCROLL_WARNING_UNTIL] ?: 0L,
                dailyReelsCount = p[Keys.DAILY_REELS_COUNT] ?: 0,
                dailyReelsDayKey = p[Keys.DAILY_REELS_DAY_KEY] ?: 0L,
                urgesResistedCount = p[Keys.URGES_RESISTED_COUNT] ?: 0,
                urgesResistedDayKey = p[Keys.URGES_RESISTED_DAY_KEY] ?: 0L,
                focusXpTotal = p[Keys.FOCUS_XP_TOTAL] ?: 0,
                streakDays = p[Keys.STREAK_DAYS] ?: 0,
                lastStreakDayKey = p[Keys.LAST_STREAK_DAY_KEY] ?: 0L,
                treeHealth = p[Keys.TREE_HEALTH] ?: 85,
                shortFormDetectorEnabled = p[Keys.SHORT_FORM_DETECTOR_ENABLED] ?: true,
                mindfulPauseEnabled = p[Keys.MINDFUL_PAUSE_ENABLED] ?: true,
                continuousScrollThresholdSec = p[Keys.CONTINUOUS_SCROLL_THRESHOLD_SEC] ?: 90,
                beastModeDefaultToggle = p[Keys.BEAST_MODE_DEFAULT] ?: false,
                accountabilityEnabled = p[Keys.ACCOUNTABILITY_ENABLED] ?: false,
                accountabilityUserName = p[Keys.ACCOUNTABILITY_USER_NAME] ?: "User",
                accountabilityPartnerName = p[Keys.ACCOUNTABILITY_PARTNER_NAME] ?: "",
                accountabilityPartnerPhone = p[Keys.ACCOUNTABILITY_PARTNER_PHONE] ?: "",
                accountabilityDailyScrollLimitMin = p[Keys.ACCOUNTABILITY_LIMIT_MIN] ?: 45,
                accountabilityLastAlertDayKey = p[Keys.ACCOUNTABILITY_LAST_ALERT_DAY] ?: 0L,
                nightlyReportHour = p[Keys.NIGHTLY_HOUR] ?: 21,
                nightlyReportMinute = p[Keys.NIGHTLY_MINUTE] ?: 30,
                lastMorningRecapDayKey = p[Keys.LAST_MORNING_RECAP_DAY] ?: 0L,
                onboardingDismissed = p[Keys.ONBOARDING_DISMISSED] ?: false,
                seededV3Defaults = p[Keys.SEEDED_V3] ?: false,
                seededV4Defaults = p[Keys.SEEDED_V4] ?: false,
                nBackLevel = (p[Keys.N_BACK_LEVEL] ?: 2).coerceIn(2, 6),
                cognitiveGateEnabled = p[Keys.COGNITIVE_GATE_ENABLED] ?: false,
                mensaSessionUntilMillis = p[Keys.MENSA_SESSION_UNTIL] ?: 0L
            )
        }

    suspend fun getSnapshot(): FocusShieldPreferences = preferencesFlow.first()

    fun getDirectBootLockEndTime(): Long =
        directBootPrefs?.getLong(KEY_DIRECT_BOOT_LOCK_END, 0L) ?: 0L

    suspend fun incrementDailyReelsCount(): Int {
        val todayKey = LocalDate.now().toEpochDay()
        var updated = 1
        context.focusShieldPrefsV3.edit { p ->
            val currentDay = p[Keys.DAILY_REELS_DAY_KEY] ?: 0L
            val currentCount = if (currentDay == todayKey) (p[Keys.DAILY_REELS_COUNT] ?: 0) else 0
            updated = currentCount + 1
            p[Keys.DAILY_REELS_DAY_KEY] = todayKey
            p[Keys.DAILY_REELS_COUNT] = updated
        }
        return updated
    }

    suspend fun recordUrgeResisted(xpBonus: Int = 15, healthGain: Int = 4): Int {
        val todayKey = LocalDate.now().toEpochDay()
        var updated = 1
        context.focusShieldPrefsV3.edit { p ->
            val currentDay = p[Keys.URGES_RESISTED_DAY_KEY] ?: 0L
            val currentCount = if (currentDay == todayKey) (p[Keys.URGES_RESISTED_COUNT] ?: 0) else 0
            updated = currentCount + 1
            p[Keys.URGES_RESISTED_DAY_KEY] = todayKey
            p[Keys.URGES_RESISTED_COUNT] = updated
            p[Keys.FOCUS_XP_TOTAL] = (p[Keys.FOCUS_XP_TOTAL] ?: 0) + xpBonus
            p[Keys.TREE_HEALTH] = ((p[Keys.TREE_HEALTH] ?: 85) + healthGain).coerceIn(10, 100)
        }
        return updated
    }

    suspend fun addFocusXpAndStreak(xpDelta: Int, healthDelta: Int, countsForStreak: Boolean) {
        val todayKey = LocalDate.now().toEpochDay()
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.FOCUS_XP_TOTAL] = ((p[Keys.FOCUS_XP_TOTAL] ?: 0) + xpDelta).coerceAtLeast(0)
            p[Keys.TREE_HEALTH] = ((p[Keys.TREE_HEALTH] ?: 85) + healthDelta).coerceIn(10, 100)
            if (countsForStreak) {
                val lastDay = p[Keys.LAST_STREAK_DAY_KEY] ?: 0L
                val existingStreak = p[Keys.STREAK_DAYS] ?: 0
                val nextStreak = when {
                    lastDay == todayKey -> existingStreak.coerceAtLeast(1)
                    lastDay == todayKey - 1L -> existingStreak + 1
                    else -> 1
                }
                p[Keys.STREAK_DAYS] = nextStreak
                p[Keys.LAST_STREAK_DAY_KEY] = todayKey
            }
        }
    }

    suspend fun adjustTreeHealth(delta: Int) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.TREE_HEALTH] = ((p[Keys.TREE_HEALTH] ?: 85) + delta).coerceIn(10, 100)
        }
    }

    suspend fun setActiveLock(
        lockEndTimeEpochMillis: Long,
        sessionId: Long,
        taskTitle: String,
        triggerSource: String,
        sessionMode: String,
        beastMode: Boolean,
        plannedDurationSec: Int,
        doomscrollWarningUntilMillis: Long = 0L
    ) {
        directBootPrefs?.edit()?.putLong(KEY_DIRECT_BOOT_LOCK_END, lockEndTimeEpochMillis)?.apply()
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.LOCK_END_TIME] = lockEndTimeEpochMillis
            p[Keys.ACTIVE_SESSION_ID] = sessionId
            p[Keys.ACTIVE_TASK_TITLE] = taskTitle
            p[Keys.ACTIVE_TRIGGER_SOURCE] = triggerSource
            p[Keys.ACTIVE_SESSION_MODE] = sessionMode
            p[Keys.ACTIVE_BEAST_MODE] = beastMode
            p[Keys.PLANNED_DURATION_SEC] = plannedDurationSec
            if (doomscrollWarningUntilMillis > 0L) {
                p[Keys.DOOMSCROLL_WARNING_UNTIL] = doomscrollWarningUntilMillis
            }
        }
    }

    suspend fun clearActiveLock(brokenEarly: Boolean) {
        directBootPrefs?.edit()?.putLong(KEY_DIRECT_BOOT_LOCK_END, 0L)?.apply()
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.LOCK_END_TIME] = 0L
            p[Keys.ACTIVE_SESSION_ID] = 0L
            p[Keys.ACTIVE_TASK_TITLE] = ""
            p[Keys.ACTIVE_TRIGGER_SOURCE] = ""
            p[Keys.ACTIVE_BEAST_MODE] = false
            p[Keys.LAST_SESSION_BROKEN_EARLY] = brokenEarly
        }
    }

    suspend fun setAllowedSingleApp(packageName: String, appName: String) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.ALLOWED_APP_PKG] = packageName
            p[Keys.ALLOWED_APP_NAME] = appName
        }
    }

    suspend fun setRequireQuestionsToUnlockEarly(required: Boolean) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.REQUIRE_QUESTIONS_UNLOCK] = required
        }
    }

    suspend fun setShortFormDetectorEnabled(enabled: Boolean) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.SHORT_FORM_DETECTOR_ENABLED] = enabled }
    }

    suspend fun setMindfulPauseEnabled(enabled: Boolean) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.MINDFUL_PAUSE_ENABLED] = enabled }
    }

    suspend fun setContinuousScrollThresholdSec(seconds: Int) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.CONTINUOUS_SCROLL_THRESHOLD_SEC] = seconds.coerceIn(30, 300)
        }
    }

    suspend fun setBeastModeDefaultToggle(enabled: Boolean) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.BEAST_MODE_DEFAULT] = enabled }
    }

    suspend fun setAccountabilityConfig(
        enabled: Boolean,
        userName: String,
        partnerName: String,
        partnerPhone: String,
        dailyScrollLimitMin: Int
    ) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.ACCOUNTABILITY_ENABLED] = enabled
            p[Keys.ACCOUNTABILITY_USER_NAME] = userName.ifBlank { "User" }
            p[Keys.ACCOUNTABILITY_PARTNER_NAME] = partnerName
            p[Keys.ACCOUNTABILITY_PARTNER_PHONE] = partnerPhone
            p[Keys.ACCOUNTABILITY_LIMIT_MIN] = dailyScrollLimitMin.coerceIn(10, 240)
        }
    }

    suspend fun markAccountabilityAlertSentToday() {
        val todayKey = LocalDate.now().toEpochDay()
        context.focusShieldPrefsV3.edit { p -> p[Keys.ACCOUNTABILITY_LAST_ALERT_DAY] = todayKey }
    }

    suspend fun dismissMorningRecapToday() {
        val todayKey = LocalDate.now().toEpochDay()
        context.focusShieldPrefsV3.edit { p -> p[Keys.LAST_MORNING_RECAP_DAY] = todayKey }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.ONBOARDING_DISMISSED] = dismissed }
    }

    suspend fun markSeededV3Defaults() {
        context.focusShieldPrefsV3.edit { p -> p[Keys.SEEDED_V3] = true }
    }

    suspend fun markSeededV4Defaults() {
        context.focusShieldPrefsV3.edit { p -> p[Keys.SEEDED_V4] = true }
    }

    suspend fun setNBackLevel(level: Int) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.N_BACK_LEVEL] = level.coerceIn(2, 6) }
    }

    suspend fun setCognitiveGateEnabled(enabled: Boolean) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.COGNITIVE_GATE_ENABLED] = enabled }
    }

    suspend fun setMensaSessionUntil(untilMillis: Long) {
        context.focusShieldPrefsV3.edit { p -> p[Keys.MENSA_SESSION_UNTIL] = untilMillis }
    }

    companion object {
        private const val DIRECT_BOOT_PREFS = "focus_shield_direct_boot_v3"
        private const val KEY_DIRECT_BOOT_LOCK_END = "lock_end_millis"
        const val LOCK_DURATION_SEC = 12 * 60
        const val LOCK_DURATION_MILLIS = LOCK_DURATION_SEC * 1000L
    }
}
