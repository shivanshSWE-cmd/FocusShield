package com.focusshield.app.data.repository

import com.focusshield.app.alarm.StudyAlarmScheduler
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.data.local.StudyTaskDao
import com.focusshield.app.data.local.StudyTaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class StudyTaskRepository(
    private val studyTaskDao: StudyTaskDao,
    private val preferencesManager: PreferencesManager,
    private val alarmScheduler: StudyAlarmScheduler
) {

    fun observeAllTasks(): Flow<List<StudyTaskEntity>> = studyTaskDao.observeAllTasks()

    fun observeNextPendingTask(): Flow<StudyTaskEntity?> = studyTaskDao.observeNextPendingTask()

    suspend fun getNextPendingTask(): StudyTaskEntity? = studyTaskDao.getNextPendingTask()

    suspend fun getTaskById(taskId: Long): StudyTaskEntity? = studyTaskDao.getTaskById(taskId)

    suspend fun refreshDailyRecurringTasks() {
        val todayEpochDay = LocalDate.now().toEpochDay()
        studyTaskDao.resetExpiredRecurringTasks(todayEpochDay)
    }

    suspend fun seedInitialTasksIfNeeded() {
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.seededDefaultTasks) return
        if (studyTaskDao.getAllTasks().isEmpty()) {
            val defaults = listOf(
                StudyTaskEntity(
                    title = "DAA — Dynamic Programming & Greedy Proofs",
                    subjectTag = "DAA",
                    reminderHour = 17,
                    reminderMinute = 0,
                    isDailyRecurring = true
                ),
                StudyTaskEntity(
                    title = "DBMS — Normalization & Transaction Indexing",
                    subjectTag = "DBMS",
                    reminderHour = 18,
                    reminderMinute = 30,
                    isDailyRecurring = true
                ),
                StudyTaskEntity(
                    title = "Data Analytics — Regression & Feature Cleaning",
                    subjectTag = "Data Analytics",
                    reminderHour = 20,
                    reminderMinute = 0,
                    isDailyRecurring = true
                ),
                StudyTaskEntity(
                    title = "Constitution of India — Fundamental Rights Notes",
                    subjectTag = "Constitution",
                    reminderHour = 21,
                    reminderMinute = 15,
                    isDailyRecurring = true
                ),
                StudyTaskEntity(
                    title = "Coding Practice — 2 LeetCode Medium Graphs",
                    subjectTag = "Coding",
                    reminderHour = 22,
                    reminderMinute = 0,
                    isDailyRecurring = true
                )
            )
            studyTaskDao.insertTasks(defaults)
            studyTaskDao.getAllTasks().forEach { task ->
                if (!task.isCompleted) {
                    alarmScheduler.scheduleTaskReminder(task)
                }
            }
        }
        preferencesManager.markDefaultTasksSeeded()
    }

    suspend fun saveTask(task: StudyTaskEntity): Long {
        val id = if (task.id == 0L) {
            studyTaskDao.insertTask(task)
        } else {
            studyTaskDao.updateTask(task)
            task.id
        }
        val persisted = task.copy(id = id)
        if (persisted.isCompleted) {
            alarmScheduler.cancelTaskReminder(persisted.id)
        } else {
            alarmScheduler.scheduleTaskReminder(persisted)
        }
        return id
    }

    suspend fun setTaskCompleted(taskId: Long, completed: Boolean) {
        val epochDay = if (completed) LocalDate.now().toEpochDay() else null
        studyTaskDao.setTaskCompleted(taskId, completed, epochDay)
        val task = studyTaskDao.getTaskById(taskId) ?: return
        if (completed) {
            if (task.isDailyRecurring) {
                alarmScheduler.scheduleNextDayReminder(task)
            } else {
                alarmScheduler.cancelTaskReminder(taskId)
            }
        } else {
            alarmScheduler.scheduleTaskReminder(task)
        }
    }

    suspend fun deleteTask(task: StudyTaskEntity) {
        alarmScheduler.cancelTaskReminder(task.id)
        studyTaskDao.deleteTask(task)
    }

    suspend fun rescheduleAllPendingTasks() {
        refreshDailyRecurringTasks()
        studyTaskDao.getAllTasks().forEach { task ->
            if (!task.isCompleted) {
                alarmScheduler.scheduleTaskReminder(task)
            }
        }
    }
}
