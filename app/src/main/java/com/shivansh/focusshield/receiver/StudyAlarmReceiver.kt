package com.shivansh.focusshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.domain.UsageStatsTracker
import com.shivansh.focusshield.service.FocusLockForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FocusShieldApp ?: return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_STUDY_REMINDER -> {
                        if (taskId > 0L) {
                            val task = app.container.database.studyTaskDao().getTaskById(taskId)
                            if (task != null && !task.isCompleted) {
                                NotificationHelper.showTaskReminderNotification(context, task)
                            }
                        }
                    }

                    ACTION_NIGHT_SUMMARY -> {
                        val monitored = app.container.database.monitoredAppDao()
                            .getMonitoredApps()
                            .map { it.packageName }
                            .toSet()
                        val usage = UsageStatsTracker.collectTodayUsage(context, monitored)
                        if (usage.hasUsagePermission) {
                            app.container.lockEngine.syncTodayScrollAndCheckAccountability(usage.totalScrollingMinutes)
                        }
                        val verdict = app.container.lockEngine.computeTodayVerdict(usage.totalScrollingMinutes)
                        val body = if (usage.hasUsagePermission) {
                            "${verdict.subtitle} Total screen time: ${
                                com.shivansh.focusshield.domain.LockEngine.formatMinutes(usage.totalPhoneScreenMinutes)
                            }."
                        } else {
                            verdict.subtitle
                        }
                        NotificationHelper.showNightSummaryNotification(
                            context = context,
                            verdictTitle = verdict.title,
                            verdictBody = body
                        )
                        val prefs = app.container.lockEngine.getSnapshot()
                        app.container.alarmScheduler.scheduleNightSummary(
                            prefs.nightlyReportHour,
                            prefs.nightlyReportMinute
                        )
                    }

                    ACTION_MARK_DONE -> {
                        val notifId = intent.getIntExtra(
                            EXTRA_NOTIFICATION_ID,
                            NotificationHelper.taskNotificationId(taskId)
                        )
                        if (taskId > 0L) {
                            app.container.lockEngine.markTaskDoneById(taskId)
                        }
                        NotificationHelper.cancelNotification(context, notifId)
                    }

                    ACTION_START_FOCUS_LOCK -> {
                        val notifId = intent.getIntExtra(
                            EXTRA_NOTIFICATION_ID,
                            NotificationHelper.taskNotificationId(taskId)
                        )
                        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                        NotificationHelper.cancelNotification(context, notifId)
                        FocusLockForegroundService.startLock(
                            context = context,
                            triggerSource = "NOTIFICATION",
                            explicitTaskId = taskId.takeIf { it > 0L },
                            explicitTaskTitle = taskTitle,
                            showOverlayImmediately = true
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_STUDY_REMINDER = "com.shivansh.focusshield.ACTION_STUDY_REMINDER"
        const val ACTION_NIGHT_SUMMARY = "com.shivansh.focusshield.ACTION_NIGHT_SUMMARY"
        const val ACTION_MARK_DONE = "com.shivansh.focusshield.ACTION_MARK_DONE"
        const val ACTION_START_FOCUS_LOCK = "com.shivansh.focusshield.ACTION_START_FOCUS_LOCK"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
