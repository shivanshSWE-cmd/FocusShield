package com.focusshield.app.alarm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.focusshield.app.FocusShieldApp
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager job acting as a safety net to reset daily recurring tasks
 * and reconcile AlarmManager schedules across One UI deep-sleep cycles.
 */
class DailyTaskReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FocusShieldApp ?: return Result.failure()
        app.container.studyTaskRepository.rescheduleAllPendingTasks()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "focus_shield_daily_task_reconcile"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyTaskReconcileWorker>(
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
