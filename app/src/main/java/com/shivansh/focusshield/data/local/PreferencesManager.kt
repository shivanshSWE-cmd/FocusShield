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

private val Context.focusShieldDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_shield_prefs_v2"
)

data class FocusShieldPreferences(
    val lockEndTimeEpochMillis: Long = 0L,
    val activeSessionId: Long = 0L,
    val activeTaskId: Long = 0L,
    val activeTaskTitle: String = "",
    val activeSubjectTag: String = "General",
    val activeMode: String = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
    val activeTriggerSource: String = "MANUAL",
    val plannedDurationSec: Int = 720,
    val currentDayPenaltyMultiplier: Int = 1,
    val penaltyDayKey: Long = 0L,
    val globalScrollThresholdSeconds: Int = DEFAULT_SCROLL_THRESHOLD_SECONDS,
    val examName: String = "End-Sem & Gate Prep",
    val examDateEpochMillis: Long = 0L,
    val dailyTargetMinutes: Int = 240,
    val morningAlarmEnabled: Boolean = false,
    val morningAlarmHour: Int = 6,
    val morningAlarmMinute: Int = 30,
    val morningAlarmProofMode: String = PROOF_MODE_FLASHCARDS,
    val tempPassPackage: String = "",
    val tempPassPurpose: String = "",
    val tempPassExpiresEpochMillis: Long = 0L,
    val onboardingDismissed: Boolean = false,
    val seededV2Defaults: Boolean = false
) {
    fun isLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockEndTimeEpochMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockEndTimeEpochMillis - nowMillis).coerceAtLeast(0L)

    fun hasValidTempPass(packageName: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        tempPassPackage == packageName && tempPassExpiresEpochMillis > nowMillis

    companion object {
        const val DEFAULT_SCROLL_THRESHOLD_SECONDS = 45
        const val MIN_SCROLL_THRESHOLD_SECONDS = 30
        const val MAX_SCROLL_THRESHOLD_SECONDS = 120
        const val PROOF_MODE_FLASHCARDS = "FLASHCARDS"
        const val PROOF_MODE_MATH = "MATH"
    }
}

class PreferencesManager(private val context: Context) {

    private val directBootPrefs by lazy {
        runCatching {
            context.createDeviceProtectedStorageContext()
                .getSharedPreferences(DIRECT_BOOT_PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull()
    }

    private object Keys {
        val LOCK_END_TIME_EPOCH_MILLIS = longPreferencesKey("lock_end_time_epoch_millis")
        val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
        val ACTIVE_TASK_ID = longPreferencesKey("active_task_id")
        val ACTIVE_TASK_TITLE = stringPreferencesKey("active_task_title")
        val ACTIVE_SUBJECT_TAG = stringPreferencesKey("active_subject_tag")
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val ACTIVE_TRIGGER_SOURCE = stringPreferencesKey("active_trigger_source")
        val PLANNED_DURATION_SEC = intPreferencesKey("planned_duration_sec")
        val PENALTY_MULTIPLIER = intPreferencesKey("penalty_multiplier")
        val PENALTY_DAY_KEY = longPreferencesKey("penalty_day_key")
        val GLOBAL_SCROLL_THRESHOLD = intPreferencesKey("global_scroll_threshold")
        val EXAM_NAME = stringPreferencesKey("exam_name")
        val EXAM_DATE_EPOCH_MILLIS = longPreferencesKey("exam_date_epoch_millis")
        val DAILY_TARGET_MINUTES = intPreferencesKey("daily_target_minutes")
        val MORNING_ALARM_ENABLED = booleanPreferencesKey("morning_alarm_enabled")
        val MORNING_ALARM_HOUR = intPreferencesKey("morning_alarm_hour")
        val MORNING_ALARM_MINUTE = intPreferencesKey("morning_alarm_minute")
        val MORNING_ALARM_PROOF_MODE = stringPreferencesKey("morning_alarm_proof_mode")
        val TEMP_PASS_PACKAGE = stringPreferencesKey("temp_pass_package")
        val TEMP_PASS_PURPOSE = stringPreferencesKey("temp_pass_purpose")
        val TEMP_PASS_EXPIRES_MILLIS = longPreferencesKey("temp_pass_expires_millis")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val SEEDED_V2_DEFAULTS = booleanPreferencesKey("seeded_v2_defaults")
    }

    val preferencesFlow: Flow<FocusShieldPreferences> = context.focusShieldDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            FocusShieldPreferences(
                lockEndTimeEpochMillis = prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] ?: 0L,
                activeSessionId = prefs[Keys.ACTIVE_SESSION_ID] ?: 0L,
                activeTaskId = prefs[Keys.ACTIVE_TASK_ID] ?: 0L,
                activeTaskTitle = prefs[Keys.ACTIVE_TASK_TITLE] ?: "",
                activeSubjectTag = prefs[Keys.ACTIVE_SUBJECT_TAG] ?: "General",
                activeMode = prefs[Keys.ACTIVE_MODE] ?: FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                activeTriggerSource = prefs[Keys.ACTIVE_TRIGGER_SOURCE] ?: "MANUAL",
                plannedDurationSec = prefs[Keys.PLANNED_DURATION_SEC] ?: 720,
                currentDayPenaltyMultiplier = (prefs[Keys.PENALTY_MULTIPLIER] ?: 1).coerceIn(1, 4),
                penaltyDayKey = prefs[Keys.PENALTY_DAY_KEY] ?: 0L,
                globalScrollThresholdSeconds = (prefs[Keys.GLOBAL_SCROLL_THRESHOLD]
                    ?: FocusShieldPreferences.DEFAULT_SCROLL_THRESHOLD_SECONDS)
                    .coerceIn(
                        FocusShieldPreferences.MIN_SCROLL_THRESHOLD_SECONDS,
                        FocusShieldPreferences.MAX_SCROLL_THRESHOLD_SECONDS
                    ),
                examName = prefs[Keys.EXAM_NAME] ?: "Semester Exams",
                examDateEpochMillis = prefs[Keys.EXAM_DATE_EPOCH_MILLIS] ?: 0L,
                dailyTargetMinutes = prefs[Keys.DAILY_TARGET_MINUTES] ?: 240,
                morningAlarmEnabled = prefs[Keys.MORNING_ALARM_ENABLED] ?: false,
                morningAlarmHour = prefs[Keys.MORNING_ALARM_HOUR] ?: 6,
                morningAlarmMinute = prefs[Keys.MORNING_ALARM_MINUTE] ?: 30,
                morningAlarmProofMode = prefs[Keys.MORNING_ALARM_PROOF_MODE]
                    ?: FocusShieldPreferences.PROOF_MODE_FLASHCARDS,
                tempPassPackage = prefs[Keys.TEMP_PASS_PACKAGE] ?: "",
                tempPassPurpose = prefs[Keys.TEMP_PASS_PURPOSE] ?: "",
                tempPassExpiresEpochMillis = prefs[Keys.TEMP_PASS_EXPIRES_MILLIS] ?: 0L,
                onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
                seededV2Defaults = prefs[Keys.SEEDED_V2_DEFAULTS] ?: false
            )
        }

    suspend fun getSnapshot(): FocusShieldPreferences = preferencesFlow.first()

    fun getDirectBootLockEndTime(): Long =
        directBootPrefs?.getLong(KEY_DIRECT_BOOT_LOCK_END, 0L) ?: 0L

    suspend fun setActiveSessionLock(
        lockEndTimeEpochMillis: Long,
        sessionId: Long,
        taskId: Long,
        taskTitle: String,
        subjectTag: String,
        mode: String,
        triggerSource: String,
        plannedDurationSec: Int
    ) {
        directBootPrefs?.edit()?.putLong(KEY_DIRECT_BOOT_LOCK_END, lockEndTimeEpochMillis)?.apply()
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] = lockEndTimeEpochMillis
            prefs[Keys.ACTIVE_SESSION_ID] = sessionId
            prefs[Keys.ACTIVE_TASK_ID] = taskId
            prefs[Keys.ACTIVE_TASK_TITLE] = taskTitle
            prefs[Keys.ACTIVE_SUBJECT_TAG] = subjectTag
            prefs[Keys.ACTIVE_MODE] = mode
            prefs[Keys.ACTIVE_TRIGGER_SOURCE] = triggerSource
            prefs[Keys.PLANNED_DURATION_SEC] = plannedDurationSec
        }
    }

    suspend fun clearActiveLock() {
        directBootPrefs?.edit()?.putLong(KEY_DIRECT_BOOT_LOCK_END, 0L)?.apply()
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] = 0L
            prefs[Keys.ACTIVE_SESSION_ID] = 0L
            prefs[Keys.ACTIVE_TASK_ID] = 0L
            prefs[Keys.ACTIVE_TASK_TITLE] = ""
            prefs[Keys.ACTIVE_TRIGGER_SOURCE] = ""
        }
    }

    suspend fun setPenaltyState(multiplier: Int, dayKey: Long) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.PENALTY_MULTIPLIER] = multiplier.coerceIn(1, 4)
            prefs[Keys.PENALTY_DAY_KEY] = dayKey
        }
    }

    suspend fun setGlobalScrollThreshold(seconds: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_SCROLL_THRESHOLD] = seconds.coerceIn(
                FocusShieldPreferences.MIN_SCROLL_THRESHOLD_SECONDS,
                FocusShieldPreferences.MAX_SCROLL_THRESHOLD_SECONDS
            )
        }
    }

    suspend fun setExamSprint(name: String, dateEpochMillis: Long, dailyTargetMinutes: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.EXAM_NAME] = name
            prefs[Keys.EXAM_DATE_EPOCH_MILLIS] = dateEpochMillis
            prefs[Keys.DAILY_TARGET_MINUTES] = dailyTargetMinutes.coerceIn(30, 720)
        }
    }

    suspend fun setMorningAlarm(enabled: Boolean, hour: Int, minute: Int, proofMode: String) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.MORNING_ALARM_ENABLED] = enabled
            prefs[Keys.MORNING_ALARM_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.MORNING_ALARM_MINUTE] = minute.coerceIn(0, 59)
            prefs[Keys.MORNING_ALARM_PROOF_MODE] = proofMode
        }
    }

    suspend fun grantTempPass(packageName: String, purpose: String, expiresAtMillis: Long) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.TEMP_PASS_PACKAGE] = packageName
            prefs[Keys.TEMP_PASS_PURPOSE] = purpose
            prefs[Keys.TEMP_PASS_EXPIRES_MILLIS] = expiresAtMillis
        }
    }

    suspend fun clearTempPass() {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_PURPOSE] = ""
            prefs[Keys.TEMP_PASS_EXPIRES_MILLIS] = 0L
        }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DISMISSED] = dismissed
        }
    }

    suspend fun markSeededV2Defaults() {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.SEEDED_V2_DEFAULTS] = true
        }
    }

    companion object {
        private const val DIRECT_BOOT_PREFS_NAME = "focus_shield_direct_boot"
        private const val KEY_DIRECT_BOOT_LOCK_END = "lock_end_millis"

        const val BASE_LOCK_MINUTES = 12
        const val EMERGENCY_FRICTION_PHRASE =
            "I choose deep study right now instead of mindless scrolling."
    }
}
