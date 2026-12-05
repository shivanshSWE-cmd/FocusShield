package com.shivansh.focusshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.ui.screens.MorningAlarmActivity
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
                            if (task != null) {
                                if (!task.isCompleted) {
                                    NotificationHelper.showStudyReminderNotification(context, task, isRevision = false)
                                }
                                app.container.alarmScheduler.scheduleTaskReminder(task)
                            }
                        }
                    }

                    ACTION_SPACED_REVISION -> {
                        if (taskId > 0L) {
                            val task = app.container.database.studyTaskDao().getTaskById(taskId)
                            if (task != null) {
                                val reopened = app.container.spacedRepetition.resetTaskForRevision(task)
                                app.container.database.studyTaskDao().updateTask(reopened)
                                NotificationHelper.showStudyReminderNotification(context, reopened, isRevision = true)
                            }
                        }
                    }

                    ACTION_MORNING_PROOF_ALARM -> {
                        NotificationHelper.showMorningProofAlarmNotification(context)
                        context.startActivity(
                            Intent(context, MorningAlarmActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        val prefs = app.container.lockEngine.getSnapshot()
                        if (prefs.morningAlarmEnabled) {
                            app.container.alarmScheduler.scheduleMorningProofAlarm(
                                prefs.morningAlarmHour,
                                prefs.morningAlarmMinute
                            )
                        }
                    }

                    ACTION_INTENT_PASS_EXPIRED -> {
                        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                        app.container.preferencesManager.clearTempPass()
                        FocusLockForegroundService.startSession(
                            context = context,
                            mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                            durationMinutes = 12,
                            triggerSource = "INTENT_PASS_EXPIRED",
                            targetAppPackage = pkg,
                            showOverlayImmediately = true
                        )
                    }

                    ACTION_MARK_DONE -> {
                        val notifId = intent.getIntExtra(
                            EXTRA_NOTIFICATION_ID,
                            NotificationHelper.taskNotificationId(taskId)
                        )
                        if (taskId > 0L) {
                            app.container.lockEngine.completeTaskById(taskId)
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
                        FocusLockForegroundService.startSession(
                            context = context,
                            mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                            durationMinutes = 12,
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
        const val ACTION_SPACED_REVISION = "com.shivansh.focusshield.ACTION_SPACED_REVISION"
        const val ACTION_MORNING_PROOF_ALARM = "com.shivansh.focusshield.ACTION_MORNING_PROOF_ALARM"
        const val ACTION_INTENT_PASS_EXPIRED = "com.shivansh.focusshield.ACTION_INTENT_PASS_EXPIRED"
        const val ACTION_MARK_DONE = "com.shivansh.focusshield.ACTION_MARK_DONE"
        const val ACTION_START_FOCUS_LOCK = "com.shivansh.focusshield.ACTION_START_FOCUS_LOCK"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
