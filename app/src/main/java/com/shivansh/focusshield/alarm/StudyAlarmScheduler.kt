package com.shivansh.focusshield.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.receiver.StudyAlarmReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class StudyAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val mgr = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mgr.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleTaskReminder(task: StudyTaskEntity) {
        val triggerAt = task.scheduledTimeEpochMillis ?: return
        if (triggerAt <= System.currentTimeMillis() - 30_000L || task.isCompleted) return

        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_STUDY_REMINDER
            putExtra(StudyAlarmReceiver.EXTRA_TASK_ID, task.id)
        }
        scheduleExact(task.id.toInt(), triggerAt, intent)
    }

    fun cancelTaskReminder(taskId: Long) {
        val mgr = alarmManager ?: return
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_STUDY_REMINDER
        }
        val pending = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mgr.cancel(pending)
        pending.cancel()
    }

    fun scheduleNightSummary(hour: Int = 21, minute: Int = 30) {
        val now = LocalDateTime.now()
        var date = LocalDate.now()
        var target = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now.plusSeconds(10))) {
            date = date.plusDays(1)
            target = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        }
        val triggerMillis = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_NIGHT_SUMMARY
        }
        scheduleExact(NIGHT_SUMMARY_REQUEST_CODE, triggerMillis, intent)
    }

    private fun scheduleExact(requestCode: Int, triggerAtMillis: Long, intent: Intent) {
        val mgr = alarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canScheduleExactAlarms()) {
            mgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    companion object {
        private const val NIGHT_SUMMARY_REQUEST_CODE = 950_930
    }
}
