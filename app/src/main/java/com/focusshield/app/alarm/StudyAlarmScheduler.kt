package com.focusshield.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.focusshield.app.data.local.StudyTaskEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules exact study reminders via AlarmManager.setExactAndAllowWhileIdle()
 * so Samsung One UI battery optimization does not defer critical study alerts.
 */
class StudyAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleTaskReminder(task: StudyTaskEntity) {
        val triggerAtMillis = computeNextTriggerMillis(
            hour = task.reminderHour,
            minute = task.reminderMinute,
            forceNextDay = false
        )
        scheduleExactAt(task.id, triggerAtMillis)
    }

    fun scheduleNextDayReminder(task: StudyTaskEntity) {
        val triggerAtMillis = computeNextTriggerMillis(
            hour = task.reminderHour,
            minute = task.reminderMinute,
            forceNextDay = true
        )
        scheduleExactAt(task.id, triggerAtMillis)
    }

    fun cancelTaskReminder(taskId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildReminderPendingIntent(taskId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun scheduleExactAt(taskId: Long, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildReminderPendingIntent(taskId)
        if (canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildReminderPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_STUDY_REMINDER
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        forceNextDay: Boolean
    ): Long {
        val now = LocalDateTime.now()
        var targetDate = LocalDate.now()
        var candidate = LocalDateTime.of(targetDate, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (forceNextDay || !candidate.isAfter(now.plusSeconds(5))) {
            targetDate = targetDate.plusDays(1)
            candidate = LocalDateTime.of(targetDate, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        }
        return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
