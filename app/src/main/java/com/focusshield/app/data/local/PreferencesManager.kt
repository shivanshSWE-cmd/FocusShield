package com.focusshield.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.focusShieldDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_shield_prefs"
)

data class FocusLockPreferences(
    val lockEndTimeEpochMillis: Long = 0L,
    val activeLockId: Long = 0L,
    val activeTaskTitle: String = "",
    val activeTriggerSource: String = "",
    val targetPackages: Set<String> = PreferencesManager.DEFAULT_TARGET_PACKAGES,
    val scrollThresholdSeconds: Int = PreferencesManager.DEFAULT_SCROLL_THRESHOLD_SECONDS,
    val emergencyAbortEnabled: Boolean = true,
    val onboardingDismissed: Boolean = false,
    val seededDefaultTasks: Boolean = false
) {
    fun isLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockEndTimeEpochMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockEndTimeEpochMillis - nowMillis).coerceAtLeast(0L)
}

/**
 * Jetpack DataStore Preferences manager ensuring lock expiration timestamps and
 * user protection settings survive process death, force-stops, and device reboots.
 */
class PreferencesManager(private val context: Context) {

    private object Keys {
        val LOCK_END_TIME_EPOCH_MILLIS = longPreferencesKey("lock_end_time_epoch_millis")
        val ACTIVE_LOCK_ID = longPreferencesKey("active_lock_id")
        val ACTIVE_TASK_TITLE = stringPreferencesKey("active_task_title")
        val ACTIVE_TRIGGER_SOURCE = stringPreferencesKey("active_trigger_source")
        val TARGET_PACKAGES = stringSetPreferencesKey("target_packages")
        val SCROLL_THRESHOLD_SECONDS = intPreferencesKey("scroll_threshold_seconds")
        val EMERGENCY_ABORT_ENABLED = booleanPreferencesKey("emergency_abort_enabled")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val SEEDED_DEFAULT_TASKS = booleanPreferencesKey("seeded_default_tasks")
    }

    val preferencesFlow: Flow<FocusLockPreferences> = context.focusShieldDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            FocusLockPreferences(
                lockEndTimeEpochMillis = prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] ?: 0L,
                activeLockId = prefs[Keys.ACTIVE_LOCK_ID] ?: 0L,
                activeTaskTitle = prefs[Keys.ACTIVE_TASK_TITLE] ?: "",
                activeTriggerSource = prefs[Keys.ACTIVE_TRIGGER_SOURCE] ?: "",
                targetPackages = prefs[Keys.TARGET_PACKAGES] ?: DEFAULT_TARGET_PACKAGES,
                scrollThresholdSeconds = (prefs[Keys.SCROLL_THRESHOLD_SECONDS]
                    ?: DEFAULT_SCROLL_THRESHOLD_SECONDS).coerceIn(MIN_SCROLL_THRESHOLD_SECONDS, MAX_SCROLL_THRESHOLD_SECONDS),
                emergencyAbortEnabled = prefs[Keys.EMERGENCY_ABORT_ENABLED] ?: true,
                onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
                seededDefaultTasks = prefs[Keys.SEEDED_DEFAULT_TASKS] ?: false
            )
        }

    suspend fun getSnapshot(): FocusLockPreferences = preferencesFlow.first()

    suspend fun setActiveLock(
        lockEndTimeEpochMillis: Long,
        activeLockId: Long,
        activeTaskTitle: String,
        triggerSource: String
    ) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] = lockEndTimeEpochMillis
            prefs[Keys.ACTIVE_LOCK_ID] = activeLockId
            prefs[Keys.ACTIVE_TASK_TITLE] = activeTaskTitle
            prefs[Keys.ACTIVE_TRIGGER_SOURCE] = triggerSource
        }
    }

    suspend fun clearActiveLock() {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.LOCK_END_TIME_EPOCH_MILLIS] = 0L
            prefs[Keys.ACTIVE_LOCK_ID] = 0L
            prefs[Keys.ACTIVE_TASK_TITLE] = ""
            prefs[Keys.ACTIVE_TRIGGER_SOURCE] = ""
        }
    }

    suspend fun setTargetPackages(packages: Set<String>) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.TARGET_PACKAGES] = packages
        }
    }

    suspend fun toggleTargetPackage(packageName: String, enabled: Boolean) {
        context.focusShieldDataStore.edit { prefs ->
            val current = (prefs[Keys.TARGET_PACKAGES] ?: DEFAULT_TARGET_PACKAGES).toMutableSet()
            if (enabled) current.add(packageName) else current.remove(packageName)
            prefs[Keys.TARGET_PACKAGES] = current
        }
    }

    suspend fun setScrollThresholdSeconds(seconds: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.SCROLL_THRESHOLD_SECONDS] =
                seconds.coerceIn(MIN_SCROLL_THRESHOLD_SECONDS, MAX_SCROLL_THRESHOLD_SECONDS)
        }
    }

    suspend fun setEmergencyAbortEnabled(enabled: Boolean) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_ABORT_ENABLED] = enabled
        }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DISMISSED] = dismissed
        }
    }

    suspend fun markDefaultTasksSeeded() {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.SEEDED_DEFAULT_TASKS] = true
        }
    }

    companion object {
        const val LOCK_DURATION_MILLIS = 12L * 60L * 1000L // 12 minutes
        const val MIN_SCROLL_THRESHOLD_SECONDS = 30
        const val MAX_SCROLL_THRESHOLD_SECONDS = 120
        const val DEFAULT_SCROLL_THRESHOLD_SECONDS = 45

        // Exact 60-character anti-impulse friction phrase
        const val EMERGENCY_FRICTION_PHRASE =
            "I choose deep study right now instead of mindless scrolling."

        val DEFAULT_TARGET_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.android.chrome"
        )
    }
}
