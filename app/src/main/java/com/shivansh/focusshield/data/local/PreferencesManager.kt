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
    val plannedDurationSec: Int = 720,
    val allowedSingleAppPackage: String = "",
    val allowedSingleAppName: String = "",
    val requireQuestionsToUnlockEarly: Boolean = true,
    val lastSessionBrokenEarly: Boolean = false,
    val doomscrollWarningUntilMillis: Long = 0L,
    val dailyReelsCount: Int = 0,
    val dailyReelsDayKey: Long = 0L,
    val nightlyReportHour: Int = 21,
    val nightlyReportMinute: Int = 30,
    val onboardingDismissed: Boolean = false,
    val seededV3Defaults: Boolean = false
) {
    fun isLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockEndTimeEpochMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockEndTimeEpochMillis - nowMillis).coerceAtLeast(0L)

    fun effectiveReelsToday(todayKey: Long = LocalDate.now().toEpochDay()): Int =
        if (dailyReelsDayKey == todayKey) dailyReelsCount else 0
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
        val PLANNED_DURATION_SEC = intPreferencesKey("planned_duration_sec")
        val ALLOWED_APP_PKG = stringPreferencesKey("allowed_single_app_pkg")
        val ALLOWED_APP_NAME = stringPreferencesKey("allowed_single_app_name")
        val REQUIRE_QUESTIONS_UNLOCK = booleanPreferencesKey("require_questions_unlock")
        val LAST_SESSION_BROKEN_EARLY = booleanPreferencesKey("last_session_broken_early")
        val DOOMSCROLL_WARNING_UNTIL = longPreferencesKey("doomscroll_warning_until")
        val DAILY_REELS_COUNT = intPreferencesKey("daily_reels_count")
        val DAILY_REELS_DAY_KEY = longPreferencesKey("daily_reels_day_key")
        val NIGHTLY_HOUR = intPreferencesKey("nightly_hour")
        val NIGHTLY_MINUTE = intPreferencesKey("nightly_minute")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val SEEDED_V3 = booleanPreferencesKey("seeded_v3")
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
                plannedDurationSec = p[Keys.PLANNED_DURATION_SEC] ?: 720,
                allowedSingleAppPackage = p[Keys.ALLOWED_APP_PKG] ?: "",
                allowedSingleAppName = p[Keys.ALLOWED_APP_NAME] ?: "",
                requireQuestionsToUnlockEarly = p[Keys.REQUIRE_QUESTIONS_UNLOCK] ?: true,
                lastSessionBrokenEarly = p[Keys.LAST_SESSION_BROKEN_EARLY] ?: false,
                doomscrollWarningUntilMillis = p[Keys.DOOMSCROLL_WARNING_UNTIL] ?: 0L,
                dailyReelsCount = p[Keys.DAILY_REELS_COUNT] ?: 0,
                dailyReelsDayKey = p[Keys.DAILY_REELS_DAY_KEY] ?: 0L,
                nightlyReportHour = p[Keys.NIGHTLY_HOUR] ?: 21,
                nightlyReportMinute = p[Keys.NIGHTLY_MINUTE] ?: 30,
                onboardingDismissed = p[Keys.ONBOARDING_DISMISSED] ?: false,
                seededV3Defaults = p[Keys.SEEDED_V3] ?: false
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

    suspend fun setActiveLock(
        lockEndTimeEpochMillis: Long,
        sessionId: Long,
        taskTitle: String,
        triggerSource: String,
        plannedDurationSec: Int,
        doomscrollWarningUntilMillis: Long = 0L
    ) {
        directBootPrefs?.edit()?.putLong(KEY_DIRECT_BOOT_LOCK_END, lockEndTimeEpochMillis)?.apply()
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.LOCK_END_TIME] = lockEndTimeEpochMillis
            p[Keys.ACTIVE_SESSION_ID] = sessionId
            p[Keys.ACTIVE_TASK_TITLE] = taskTitle
            p[Keys.ACTIVE_TRIGGER_SOURCE] = triggerSource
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

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.ONBOARDING_DISMISSED] = dismissed
        }
    }

    suspend fun markSeededV3Defaults() {
        context.focusShieldPrefsV3.edit { p ->
            p[Keys.SEEDED_V3] = true
        }
    }

    companion object {
        private const val DIRECT_BOOT_PREFS = "focus_shield_direct_boot_v3"
        private const val KEY_DIRECT_BOOT_LOCK_END = "lock_end_millis"
        const val LOCK_DURATION_SEC = 12 * 60
        const val LOCK_DURATION_MILLIS = LOCK_DURATION_SEC * 1000L
    }
}
