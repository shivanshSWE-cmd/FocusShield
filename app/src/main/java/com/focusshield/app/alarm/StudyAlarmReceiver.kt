package com.focusshield.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.local.LockLogEntity
import com.focusshield.app.service.FocusLockForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles exact study task alarm triggers and the notification's direct action buttons:
 * - "Mark Done"
 * - "Start 12-Min Focus Lock"
 */
class StudyAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FocusShieldApp ?: return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L && intent.action != ACTION_START_FOCUS_LOCK) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_STUDY_REMINDER -> {
                        val task = app.container.studyTaskRepository.getTaskById(taskId)
                        if (task != null) {
                            if (!task.isCompleted) {
                                NotificationHelper.showStudyReminderNotification(context, task)
                            }
                            if (task.isDailyRecurring) {
                                app.container.alarmScheduler.scheduleNextDayReminder(task)
                            }
                        }
                    }

                    ACTION_MARK_DONE -> {
                        val notifId = intent.getIntExtra(
                            EXTRA_NOTIFICATION_ID,
                            NotificationHelper.taskNotificationId(taskId)
                        )
                        app.container.studyTaskRepository.setTaskCompleted(taskId, true)
                        NotificationHelper.cancelTaskNotification(context, notifId)
                    }

                    ACTION_START_FOCUS_LOCK -> {
                        val notifId = intent.getIntExtra(
                            EXTRA_NOTIFICATION_ID,
                            NotificationHelper.taskNotificationId(taskId)
                        )
                        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                            ?: app.container.studyTaskRepository.getTaskById(taskId)
                                ?.let { "${it.subjectTag}: ${it.title}" }
                        NotificationHelper.cancelTaskNotification(context, notifId)
                        FocusLockForegroundService.startLock(
                            context = context,
                            triggerSource = LockLogEntity.SOURCE_NOTIFICATION,
                            explicitTaskTitle = taskTitle
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_STUDY_REMINDER = "com.focusshield.app.ACTION_STUDY_REMINDER"
        const val ACTION_MARK_DONE = "com.focusshield.app.ACTION_MARK_DONE"
        const val ACTION_START_FOCUS_LOCK = "com.focusshield.app.ACTION_START_FOCUS_LOCK"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
