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
import com.shivansh.focusshield.ui.screens.MorningAlarmActivity

object NotificationHelper {

    const val CHANNEL_STUDY_REMINDERS = "study_reminders_channel"
    const val CHANNEL_FOCUS_LOCK = "focus_lock_channel"
    const val CHANNEL_MORNING_ALARM = "morning_proof_alarm_channel"
    const val LOCK_NOTIFICATION_ID = 4096
    const val MORNING_ALARM_NOTIFICATION_ID = 4097

    private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val reminderChannel = NotificationChannel(
            CHANNEL_STUDY_REMINDERS,
            "Study & Spaced-Repetition Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Exact daily study alerts and Ebbinghaus revision reminders."
            enableVibration(true)
            setShowBadge(true)
        }

        val lockChannel = NotificationChannel(
            CHANNEL_FOCUS_LOCK,
            "Focus Lock Countdown",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent live countdown for One UI Memory Guardian protection."
            setShowBadge(false)
        }

        val morningChannel = NotificationChannel(
            CHANNEL_MORNING_ALARM,
            "Morning Study Proof Alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen morning study wake-up proof alarm."
            enableVibration(true)
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(lockChannel)
        manager.createNotificationChannel(morningChannel)
    }

    fun showStudyReminderNotification(
        context: Context,
        task: StudyTaskEntity,
        isRevision: Boolean = false
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notificationId = taskNotificationId(task.id)

        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PENDING_FLAGS
        )

        val markDonePending = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 1).toInt(),
            Intent(context, StudyAlarmReceiver::class.java).apply {
                action = StudyAlarmReceiver.ACTION_MARK_DONE
                putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
                putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PENDING_FLAGS
        )

        val startLockPending = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 2).toInt(),
            Intent(context, StudyAlarmReceiver::class.java).apply {
                action = StudyAlarmReceiver.ACTION_START_FOCUS_LOCK
                putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
                putExtra(StudyAlarmReceiver.EXTRA_TASK_TITLE, "${task.subjectTag}: ${task.title}")
                putExtra(StudyAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PENDING_FLAGS
        )

        val header = if (isRevision) {
            "[${task.subjectTag}] Active Recall Revision Due"
        } else {
            "[${task.subjectTag}] Study Session Due"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_STUDY_REMINDERS)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(header)
            .setContentText(task.title)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${task.title}\nTap 'Start 12-Min Focus Lock' to engage distraction quarantine.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_shield_notification, "Mark Done", markDonePending)
            .addAction(R.drawable.ic_shield_notification, "Start 12-Min Focus Lock", startLockPending)
            .build()

        manager.notify(notificationId, notification)
    }

    fun showMorningProofAlarmNotification(context: Context) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val fullScreenIntent = Intent(context, MorningAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            MORNING_ALARM_NOTIFICATION_ID,
            fullScreenIntent,
            PENDING_FLAGS
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MORNING_ALARM)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("Morning Study Proof Alarm")
            .setContentText("Solve 3 recall questions to dismiss alarm.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .build()

        manager.notify(MORNING_ALARM_NOTIFICATION_ID, notification)
    }

    fun buildLockCountdownNotification(
        context: Context,
        remainingText: String,
        activeTaskTitle: String,
        modeLabel: String
    ): Notification {
        ensureChannels(context)
        val lockScreenPending = PendingIntent.getActivity(
            context,
            LOCK_NOTIFICATION_ID,
            Intent(context, LockOverlayActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PENDING_FLAGS
        )

        return NotificationCompat.Builder(context, CHANNEL_FOCUS_LOCK)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("$modeLabel — $remainingText")
            .setContentText(activeTaskTitle.ifBlank { "Distraction shield enforced" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(lockScreenPending)
            .build()
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        context.getSystemService(NotificationManager::class.java)?.cancel(notificationId)
    }

    fun taskNotificationId(taskId: Long): Int = (10_000 + (taskId % 50_000)).toInt()
}
