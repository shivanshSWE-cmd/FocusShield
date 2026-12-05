package com.focusshield.app.data.repository

import com.focusshield.app.data.local.FocusLockPreferences
import com.focusshield.app.data.local.LockLogDao
import com.focusshield.app.data.local.LockLogEntity
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.data.local.StudyTaskDao
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

class FocusLockRepository(
    private val preferencesManager: PreferencesManager,
    private val lockLogDao: LockLogDao,
    private val studyTaskDao: StudyTaskDao
) {

    val preferencesFlow: Flow<FocusLockPreferences> = preferencesManager.preferencesFlow

    fun observeRecentLogs(): Flow<List<LockLogEntity>> = lockLogDao.observeRecentLogs()

    fun observeTodayCompletedLocks(): Flow<Int> =
        lockLogDao.observeCompletedLocksSince(todayStartMillis())

    fun observeTodayDoomscrollInterventions(): Flow<Int> =
        lockLogDao.observeDoomscrollInterventionsSince(todayStartMillis())

    suspend fun getSnapshot(): FocusLockPreferences = preferencesManager.getSnapshot()

    /**
     * Persists a new 12-minute focus lock session if one is not already active.
     * Returns the lock end timestamp in epoch millis.
     */
    suspend fun startFocusLock(
        triggerSource: String,
        targetAppPackage: String? = null,
        explicitTaskTitle: String? = null,
        durationMillis: Long = PreferencesManager.LOCK_DURATION_MILLIS
    ): Long {
        val now = System.currentTimeMillis()
        val current = preferencesManager.getSnapshot()
        if (current.isLockActive(now)) {
            return current.lockEndTimeEpochMillis
        }

        val pendingTaskTitle = explicitTaskTitle?.takeIf { it.isNotBlank() }
            ?: studyTaskDao.getNextPendingTask()?.let { "${it.subjectTag}: ${it.title}" }
            ?: "Deep Study Session"

        val endTime = now + durationMillis
        val logId = lockLogDao.insertLog(
            LockLogEntity(
                triggerSource = triggerSource,
                targetAppPackage = targetAppPackage,
                linkedTaskTitle = pendingTaskTitle,
                startedAtEpochMillis = now,
                scheduledEndAtEpochMillis = endTime,
                outcome = LockLogEntity.OUTCOME_ACTIVE
            )
        )

        preferencesManager.setActiveLock(
            lockEndTimeEpochMillis = endTime,
            activeLockId = logId,
            activeTaskTitle = pendingTaskTitle,
            triggerSource = triggerSource
        )
        return endTime
    }

    suspend fun completeActiveLockIfExpired() {
        val current = preferencesManager.getSnapshot()
        val now = System.currentTimeMillis()
        if (current.lockEndTimeEpochMillis > 0L && now >= current.lockEndTimeEpochMillis) {
            if (current.activeLockId > 0L) {
                lockLogDao.finishLog(
                    logId = current.activeLockId,
                    outcome = LockLogEntity.OUTCOME_COMPLETED,
                    endedAtEpochMillis = current.lockEndTimeEpochMillis
                )
            }
            preferencesManager.clearActiveLock()
        }
    }

    suspend fun emergencyAbortActiveLock() {
        val current = preferencesManager.getSnapshot()
        val now = System.currentTimeMillis()
        if (current.activeLockId > 0L) {
            lockLogDao.finishLog(
                logId = current.activeLockId,
                outcome = LockLogEntity.OUTCOME_EMERGENCY_ABORTED,
                endedAtEpochMillis = now
            )
        }
        preferencesManager.clearActiveLock()
    }

    suspend fun toggleTargetPackage(packageName: String, enabled: Boolean) {
        preferencesManager.toggleTargetPackage(packageName, enabled)
    }

    suspend fun setScrollThresholdSeconds(seconds: Int) {
        preferencesManager.setScrollThresholdSeconds(seconds)
    }

    suspend fun setEmergencyAbortEnabled(enabled: Boolean) {
        preferencesManager.setEmergencyAbortEnabled(enabled)
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        preferencesManager.setOnboardingDismissed(dismissed)
    }

    private fun todayStartMillis(): Long =
        LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
}
