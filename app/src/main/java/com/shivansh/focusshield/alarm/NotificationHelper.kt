package com.shivansh.focusshield.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.R
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.receiver.StudyAlarmReceiver
import com.shivansh.focusshield.ui.screens.LockOverlayActivity

object NotificationHelper {

    const val CHANNEL_REMINDERS = "focus_shield_reminders"
    const val CHANNEL_FOCUS_LOCK = "focus_shield_lock"
    const val CHANNEL_NIGHT_SUMMARY = "focus_shield_night_summary"

    const val LOCK_NOTIFICATION_ID = 4096
    const val NIGHT_SUMMARY_NOTIFICATION_ID = 4098
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Study & Quick Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Study, Coding, and quick 5-15 minute reminders with Done & 12m Lock actions."
            enableVibration(true)
        }

        val lockChannel = NotificationChannel(
            CHANNEL_FOCUS_LOCK,
            "12-Min Focus Lock",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps FocusShield steady during an active 12-minute focus lock."
            setShowBadge(false)
        }

        val nightChannel = NotificationChannel(
            CHANNEL_NIGHT_SUMMARY,
            "Night Summary Briefing",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Calm 9:30 PM How Was My Day summary report."
        }

        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(lockChannel)
        manager.createNotificationChannel(nightChannel)
    }

    fun showTaskReminderNotification(context: Context, task: StudyTaskEntity) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notifId = taskNotificationId(task.id)

        val openPending = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PENDING_FLAGS
        )

        val donePending = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 1).toInt(),
            Intent(context, StudyAlarmReceiver::class.java).apply {
                action = StudyAlarmReceiver.ACTION_MARK_DONE
                putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
                putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notifId)
            },
            PENDING_FLAGS
        )

        val lockPending = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 2).toInt(),
            Intent(context, StudyAlarmReceiver::class.java).apply {
                action = StudyAlarmReceiver.ACTION_START_FOCUS_LOCK
                putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
                putExtra(StudyAlarmReceiver.EXTRA_TASK_TITLE, "${task.category}: ${task.title}")
                putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notifId)
            },
            PENDING_FLAGS
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("${task.category} Reminder")
            .setContentText(task.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${task.title}\nTap 'Start 12m Lock' to stay rooted."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_shield_notification, "Done", donePending)
            .addAction(R.drawable.ic_shield_notification, "Start 12m Lock", lockPending)
            .build()

        manager.notify(notifId, notification)
    }

    fun showNightSummaryNotification(
        context: Context,
        verdictTitle: String,
        verdictBody: String
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val openReportPending = PendingIntent.getActivity(
            context,
            NIGHT_SUMMARY_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, "report")
            },
            PENDING_FLAGS
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_NIGHT_SUMMARY)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(verdictTitle)
            .setContentText(verdictBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(verdictBody))
            .setAutoCancel(true)
            .setContentIntent(openReportPending)
            .build()

        manager.notify(NIGHT_SUMMARY_NOTIFICATION_ID, notification)
    }

    fun buildLockCountdownNotification(
        context: Context,
        remainingText: String,
        activeTaskTitle: String
    ): Notification {
        ensureChannels(context)
        val lockPending = PendingIntent.getActivity(
            context,
            LOCK_NOTIFICATION_ID,
            Intent(context, LockOverlayActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PENDING_FLAGS
        )

        return NotificationCompat.Builder(context, CHANNEL_FOCUS_LOCK)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("FocusShield Lock — $remainingText")
            .setContentText(activeTaskTitle.ifBlank { "Staying rooted. Distractions paused." })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(lockPending)
            .build()
    }

    fun cancelNotification(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    fun taskNotificationId(taskId: Long): Int = (10_000 + (taskId % 50_000)).toInt()
}
