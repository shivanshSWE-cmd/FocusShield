package com.focusshield.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.focusshield.app.MainActivity
import com.focusshield.app.R
import com.focusshield.app.data.local.StudyTaskEntity
import com.focusshield.app.ui.screens.LockOverlayActivity

object NotificationHelper {

    const val CHANNEL_STUDY_REMINDERS = "study_reminders_channel"
    const val CHANNEL_FOCUS_LOCK = "focus_lock_channel"
    const val LOCK_NOTIFICATION_ID = 4096

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val reminderChannel = NotificationChannel(
            CHANNEL_STUDY_REMINDERS,
            "Study Task Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Exact daily study task alerts with Mark Done and 12-Min Focus Lock actions."
            enableVibration(true)
            setShowBadge(true)
        }

        val lockChannel = NotificationChannel(
            CHANNEL_FOCUS_LOCK,
            "Focus Lock Countdown",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent live countdown keeping FocusShield active on One UI."
            setShowBadge(false)
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(lockChannel)
    }

    fun showStudyReminderNotification(context: Context, task: StudyTaskEntity) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notificationId = taskNotificationId(task.id)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markDoneIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_MARK_DONE
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
            putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val markDonePendingIntent = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 1).toInt(),
            markDoneIntent,
            PENDING_INTENT_FLAGS
        )

        val startLockIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_START_FOCUS_LOCK
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
            putExtra(StudyAlarmReceiver.EXTRA_TASK_TITLE, "${task.subjectTag}: ${task.title}")
            putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val startLockPendingIntent = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 2).toInt(),
            startLockIntent,
            PENDING_INTENT_FLAGS
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_STUDY_REMINDERS)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("[${task.subjectTag}] Study Session Due")
            .setContentText(task.title)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${task.title}\nTap 'Start 12-Min Focus Lock' to block distraction apps right now.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .addAction(
                R.drawable.ic_shield_notification,
                "Mark Done",
                markDonePendingIntent
            )
            .addAction(
                R.drawable.ic_shield_notification,
                "Start 12-Min Focus Lock",
                startLockPendingIntent
            )
            .build()

        manager.notify(notificationId, notification)
    }

    fun buildLockCountdownNotification(
        context: Context,
        remainingText: String,
        activeTaskTitle: String
    ): Notification {
        ensureChannels(context)
        val lockScreenIntent = Intent(context, LockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            LOCK_NOTIFICATION_ID,
            lockScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_FOCUS_LOCK)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("FocusShield Lock Active — $remainingText")
            .setContentText(activeTaskTitle.ifBlank { "Distraction scrolling blocked" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun cancelTaskNotification(context: Context, notificationId: Int) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(notificationId)
    }

    fun taskNotificationId(taskId: Long): Int = (10_000 + (taskId % 50_000)).toInt()

    private const val PENDING_INTENT_FLAGS =
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}
