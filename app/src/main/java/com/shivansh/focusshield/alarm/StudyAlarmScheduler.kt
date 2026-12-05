package com.shivansh.focusshield.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.receiver.StudyAlarmReceiver
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules exact study reminders, Ebbinghaus spaced-repetition alerts,
 * morning study proof alarms, and 5-minute Intent Gate expiration locks.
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
        val scheduledMillis = task.scheduledTimeEpochMillis ?: return
        val localTime = Instant.ofEpochMilli(scheduledMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()

        val triggerMillis = computeNextTriggerMillis(
            hour = localTime.hour,
            minute = localTime.minute,
            recurrenceRule = task.recurrenceRule,
            customDaysMask = task.customDaysMask,
            forceNextDay = false
        ) ?: return

        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_STUDY_REMINDER
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
        }
        scheduleExact(requestCode = task.id.toInt(), triggerAtMillis = triggerMillis, intent = intent)
    }

    fun scheduleSpacedRevisionAlarm(task: StudyTaskEntity, triggerAtMillis: Long) {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_SPACED_REVISION
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
            putExtra(StudyAlarmReceiver.EXTRA_TASK_TITLE, "${task.subjectTag}: ${task.title}")
        }
        scheduleExact(
            requestCode = (200_000 + task.id).toInt(),
            triggerAtMillis = triggerAtMillis,
            intent = intent
        )
    }

    fun scheduleMorningProofAlarm(hour: Int, minute: Int) {
        val triggerMillis = computeNextTriggerMillis(
            hour = hour,
            minute = minute,
            recurrenceRule = StudyTaskEntity.RECURRENCE_DAILY,
            customDaysMask = 0,
            forceNextDay = false
        ) ?: return

        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_MORNING_PROOF_ALARM
        }
        scheduleExact(
            requestCode = MORNING_ALARM_REQUEST_CODE,
            triggerAtMillis = triggerMillis,
            intent = intent
        )
    }

    fun cancelMorningProofAlarm() {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_MORNING_PROOF_ALARM
        }
        cancelAlarm(MORNING_ALARM_REQUEST_CODE, intent)
    }

    fun scheduleIntentPassExpiryLock(packageName: String, expiresAtMillis: Long) {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_INTENT_PASS_EXPIRED
            putExtra(StudyAlarmReceiver.EXTRA_PACKAGE_NAME, packageName)
        }
        scheduleExact(
            requestCode = INTENT_PASS_REQUEST_CODE,
            triggerAtMillis = expiresAtMillis,
            intent = intent
        )
    }

    fun cancelTaskReminder(taskId: Long) {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_STUDY_REMINDER
        }
        cancelAlarm(taskId.toInt(), intent)
    }

    private fun scheduleExact(requestCode: Int, triggerAtMillis: Long, intent: Intent) {
        val manager = alarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun cancelAlarm(requestCode: Int, intent: Intent) {
        val manager = alarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(pending)
        pending.cancel()
    }

    private fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        recurrenceRule: String,
        customDaysMask: Int,
        forceNextDay: Boolean
    ): Long? {
        val now = LocalDateTime.now()
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var date = LocalDate.now()
        if (forceNextDay || !LocalDateTime.of(date, time).isAfter(now.plusSeconds(5))) {
            date = date.plusDays(1)
        }

        for (offset in 0..7) {
            val candidateDate = date.plusDays(offset.toLong())
            val dayOfWeekBit = 1 shl (candidateDate.dayOfWeek.value - 1)
            val matches = when (recurrenceRule) {
                StudyTaskEntity.RECURRENCE_WEEKDAYS -> candidateDate.dayOfWeek.value in 1..5
                StudyTaskEntity.RECURRENCE_CUSTOM_DAYS ->
                    customDaysMask == 0 || (customDaysMask and dayOfWeekBit) != 0
                else -> true
            }
            if (matches) {
                return LocalDateTime.of(candidateDate, time)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
        }
        return null
    }

    companion object {
        private const val MORNING_ALARM_REQUEST_CODE = 900_001
        private const val INTENT_PASS_REQUEST_CODE = 900_002
    }
}
