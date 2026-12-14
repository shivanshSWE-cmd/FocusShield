package com.shivansh.focusshield

import android.app.Application
import com.shivansh.focusshield.alarm.DailyReconcileWorker
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.alarm.StudyAlarmScheduler
import com.shivansh.focusshield.data.local.FocusShieldDatabase
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.domain.LockEngine
import com.shivansh.focusshield.service.FocusLockForegroundService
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
        DailyReconcileWorker.schedulePeriodic(this)

        appScope.launch {
            container.lockEngine.seedDefaultsIfNeeded()
            container.lockEngine.reconcileAlarms()
            val prefs = container.lockEngine.getSnapshot()
            if (prefs.isLockActive()) {
                FocusLockForegroundService.resumeIfActive(this@FocusShieldApp)
            } else if (prefs.lockEndTimeEpochMillis > 0L) {
                container.lockEngine.completeActiveLockIfExpired()
            }
        }
    }
}

class AppContainer(app: Application) {
    val database: FocusShieldDatabase = FocusShieldDatabase.getInstance(app)
    val preferencesManager: PreferencesManager = PreferencesManager(app)
    val alarmScheduler: StudyAlarmScheduler = StudyAlarmScheduler(app)
    val lockEngine: LockEngine = LockEngine(
        context = app,
        database = database,
        preferencesManager = preferencesManager,
        alarmScheduler = alarmScheduler
    )
}
