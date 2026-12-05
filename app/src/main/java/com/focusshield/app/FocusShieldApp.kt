package com.focusshield.app

import android.app.Application
import com.focusshield.app.alarm.DailyTaskReconcileWorker
import com.focusshield.app.alarm.NotificationHelper
import com.focusshield.app.alarm.StudyAlarmScheduler
import com.focusshield.app.data.local.FocusShieldDatabase
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.data.repository.FocusLockRepository
import com.focusshield.app.data.repository.StudyTaskRepository
import com.focusshield.app.service.FocusLockForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusShieldApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannels(this)
        DailyTaskReconcileWorker.schedulePeriodic(this)

        appScope.launch {
            container.studyTaskRepository.seedInitialTasksIfNeeded()
            container.studyTaskRepository.rescheduleAllPendingTasks()
            val prefs = container.focusLockRepository.getSnapshot()
            if (prefs.isLockActive()) {
                FocusLockForegroundService.resumeIfActive(this@FocusShieldApp)
            } else if (prefs.lockEndTimeEpochMillis > 0L) {
                container.focusLockRepository.completeActiveLockIfExpired()
            }
        }
    }
}

class AppContainer(app: Application) {
    val database: FocusShieldDatabase = FocusShieldDatabase.getInstance(app)
    val preferencesManager: PreferencesManager = PreferencesManager(app)
    val alarmScheduler: StudyAlarmScheduler = StudyAlarmScheduler(app)

    val studyTaskRepository: StudyTaskRepository = StudyTaskRepository(
        studyTaskDao = database.studyTaskDao(),
        preferencesManager = preferencesManager,
        alarmScheduler = alarmScheduler
    )

    val focusLockRepository: FocusLockRepository = FocusLockRepository(
        preferencesManager = preferencesManager,
        lockLogDao = database.lockLogDao(),
        studyTaskDao = database.studyTaskDao()
    )
}
