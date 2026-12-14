package com.shivansh.focusshield.alarm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.domain.UsageStatsTracker
import java.util.concurrent.TimeUnit

class DailyReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FocusShieldApp ?: return Result.failure()
        app.container.lockEngine.reconcileAlarms()

        val monitored = app.container.database.monitoredAppDao()
            .getMonitoredApps()
            .map { it.packageName }
            .toSet()
        val usage = UsageStatsTracker.collectTodayUsage(app, monitored)
        if (usage.hasUsagePermission) {
            app.container.lockEngine.syncTodayScrollAndCheckAccountability(usage.totalScrollingMinutes)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "focus_shield_v3_reconcile"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyReconcileWorker>(
                6,
                TimeUnit.HOURS
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
