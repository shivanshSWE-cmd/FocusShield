package com.shivansh.focusshield.domain

import com.shivansh.focusshield.alarm.StudyAlarmScheduler
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldDatabase
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.MonitoredAppEntity
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.data.local.StudyTaskEntity
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class DayVerdict(
    val title: String,
    val subtitle: String,
    val sproutMoodLabel: String,
    val studyMinutesToday: Int,
    val doomscrollLocksToday: Int,
    val reelsToday: Int
)

data class PlantGrowthStatus(
    val stage: Int, // 0 = Seedling, 1 = Young Sprout, 2 = Leafy Plant, 3 = Blooming Plant
    val stageName: String,
    val todayStudyMinutes: Int,
    val streakDays: Int
)

class LockEngine(
    val database: FocusShieldDatabase,
    val preferencesManager: PreferencesManager,
    val alarmScheduler: StudyAlarmScheduler
) {
    private val taskDao = database.studyTaskDao()
    private val questionDao = database.importantQuestionDao()
    private val sessionDao = database.focusSessionDao()
    private val monitoredAppDao = database.monitoredAppDao()

    val preferencesFlow = preferencesManager.preferencesFlow

    suspend fun getSnapshot(): FocusShieldPreferences = preferencesManager.getSnapshot()

    suspend fun startLock(
        triggerSource: String,
        durationSec: Int = PreferencesManager.LOCK_DURATION_SEC,
        explicitTaskId: Long? = null,
        explicitTaskTitle: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.isLockActive(now)) {
            return snapshot.lockEndTimeEpochMillis
        }

        val task = when {
            explicitTaskId != null && explicitTaskId > 0L -> taskDao.getTaskById(explicitTaskId)
            else -> taskDao.getNextPendingTask()
        }

        val taskId = task?.id
        val taskTitle = explicitTaskTitle?.takeIf { it.isNotBlank() }
            ?: task?.let { "${it.category}: ${it.title}" }
            ?: "Calm Study Focus"
        val category = task?.category ?: StudyTaskEntity.CATEGORY_STUDY

        val endTime = now + durationSec * 1000L
        val status = if (triggerSource == "AUTO_DOOMSCROLL") {
            FocusSessionEntity.STATUS_AUTO_TRIGGERED_LOCK
        } else {
            FocusSessionEntity.STATUS_ACTIVE
        }

        val sessionId = sessionDao.insertSession(
            FocusSessionEntity(
                taskId = taskId,
                category = category,
                plannedDurationSec = durationSec,
                actualDurationSec = 0,
                startTimeEpochMillis = now,
                endTimeEpochMillis = endTime,
                status = status,
                blockedAttemptsCount = 0
            )
        )

        val warningUntil = if (triggerSource == "AUTO_DOOMSCROLL") {
            now + TimeUnit.MINUTES.toMillis(12)
        } else {
            0L
        }

        preferencesManager.setActiveLock(
            lockEndTimeEpochMillis = endTime,
            sessionId = sessionId,
            taskTitle = taskTitle,
            triggerSource = triggerSource,
            plannedDurationSec = durationSec,
            doomscrollWarningUntilMillis = warningUntil
        )
        return endTime
    }

    suspend fun completeActiveLockIfExpired(): Boolean {
        val snapshot = preferencesManager.getSnapshot()
        val now = System.currentTimeMillis()
        if (snapshot.lockEndTimeEpochMillis <= 0L || now < snapshot.lockEndTimeEpochMillis) {
            return false
        }

        if (snapshot.activeSessionId > 0L) {
            sessionDao.finishSession(
                sessionId = snapshot.activeSessionId,
                actualDurationSec = snapshot.plannedDurationSec,
                endTimeEpochMillis = snapshot.lockEndTimeEpochMillis,
                status = FocusSessionEntity.STATUS_COMPLETED
            )
        }
        preferencesManager.clearActiveLock(brokenEarly = false)
        return true
    }

    suspend fun abortActiveLockEarly() {
        val snapshot = preferencesManager.getSnapshot()
        val now = System.currentTimeMillis()
        if (snapshot.activeSessionId > 0L) {
            val session = sessionDao.getSessionById(snapshot.activeSessionId)
            val elapsedSec = if (session != null) {
                ((now - session.startTimeEpochMillis) / 1000L).toInt().coerceAtLeast(1)
            } else {
                0
            }
            sessionDao.finishSession(
                sessionId = snapshot.activeSessionId,
                actualDurationSec = elapsedSec,
                endTimeEpochMillis = now,
                status = FocusSessionEntity.STATUS_BROKEN_EARLY
            )
        }
        preferencesManager.clearActiveLock(brokenEarly = true)
    }

    suspend fun recordBlockedAttempt() {
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.activeSessionId > 0L) {
            sessionDao.incrementBlockedAttempts(snapshot.activeSessionId)
        }
    }

    suspend fun saveTask(task: StudyTaskEntity): Long {
        val id = if (task.id == 0L) taskDao.insertTask(task) else {
            taskDao.updateTask(task)
            task.id
        }
        val saved = task.copy(id = id)
        if (!saved.isCompleted && saved.scheduledTimeEpochMillis != null) {
            alarmScheduler.scheduleTaskReminder(saved)
        } else {
            alarmScheduler.cancelTaskReminder(saved.id)
        }
        return id
    }

    suspend fun toggleTaskCompleted(task: StudyTaskEntity) {
        val now = System.currentTimeMillis()
        val nextDone = !task.isCompleted
        val updated = task.copy(
            isCompleted = nextDone,
            completedAtEpochMillis = if (nextDone) now else null
        )
        taskDao.updateTask(updated)
        if (nextDone) {
            alarmScheduler.cancelTaskReminder(updated.id)
        } else if (updated.scheduledTimeEpochMillis != null) {
            alarmScheduler.scheduleTaskReminder(updated)
        }
    }

    suspend fun markTaskDoneById(taskId: Long) {
        val task = taskDao.getTaskById(taskId) ?: return
        if (!task.isCompleted) toggleTaskCompleted(task)
    }

    suspend fun deleteTask(task: StudyTaskEntity) {
        alarmScheduler.cancelTaskReminder(task.id)
        taskDao.deleteTask(task)
    }

    suspend fun reconcileAlarms() {
        taskDao.getAllTasks().forEach { task ->
            if (!task.isCompleted && task.scheduledTimeEpochMillis != null) {
                alarmScheduler.scheduleTaskReminder(task)
            }
        }
        val prefs = preferencesManager.getSnapshot()
        alarmScheduler.scheduleNightSummary(prefs.nightlyReportHour, prefs.nightlyReportMinute)
    }

    suspend fun computeTodayVerdict(scrollMinutesFromUsage: Int): DayVerdict {
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val sessions = sessionDao.getSessionsSince(todayStart)
        val studyMinutes = sessions
            .filter { it.status == FocusSessionEntity.STATUS_COMPLETED || it.status == FocusSessionEntity.STATUS_BROKEN_EARLY }
            .sumOf { it.actualDurationSec } / 60
        val autoLocks = sessions.count { it.status == FocusSessionEntity.STATUS_AUTO_TRIGGERED_LOCK ||
            (it.blockedAttemptsCount > 0 && it.plannedDurationSec == PreferencesManager.LOCK_DURATION_SEC) }
        val reelsToday = preferencesManager.getSnapshot().effectiveReelsToday()

        val studyFormatted = formatMinutes(studyMinutes)
        val scrollFormatted = formatMinutes(scrollMinutesFromUsage)

        return when {
            studyMinutes >= 90 && scrollMinutesFromUsage <= 45 -> DayVerdict(
                title = "Balanced Day — $studyFormatted Focused vs $scrollFormatted Scrolled",
                subtitle = "Sprout bloomed today with steady, distraction-free focus.",
                sproutMoodLabel = "Rooted & Calm",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday
            )
            studyMinutes >= 30 -> DayVerdict(
                title = "Steady Progress — $studyFormatted Focused vs $scrollFormatted Scrolled",
                subtitle = "Good momentum. Your cute plant grew stronger today.",
                sproutMoodLabel = "Growing Steadily",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday
            )
            scrollMinutesFromUsage > 60 -> DayVerdict(
                title = "Heavy Scroll Day — $studyFormatted Focused vs $scrollFormatted Scrolled",
                subtitle = "Sprout felt pulled by $reelsToday Reels/Shorts today. Rest up and start fresh.",
                sproutMoodLabel = "Needs Rest",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday
            )
            else -> DayVerdict(
                title = "Quiet Day — $studyFormatted Focused vs $scrollFormatted Scrolled",
                subtitle = "Start a 12-minute focus session or add a quick study task to grow Sprout.",
                sproutMoodLabel = "Resting Calmly",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday
            )
        }
    }

    suspend fun computePlantGrowth(recentSessions: List<FocusSessionEntity>): PlantGrowthStatus {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()

        val todayMinutes = recentSessions
            .filter { it.startTimeEpochMillis >= todayStart && it.status == FocusSessionEntity.STATUS_COMPLETED }
            .sumOf { it.actualDurationSec } / 60

        val completedDays = recentSessions
            .filter { it.status == FocusSessionEntity.STATUS_COMPLETED }
            .map {
                java.time.Instant.ofEpochMilli(it.startTimeEpochMillis).atZone(zone).toLocalDate()
            }
            .toSet()

        var streak = 0
        var cursor = if (today in completedDays) today else today.minusDays(1)
        while (cursor in completedDays) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val growthPoints = todayMinutes + streak * 15
        val stage = when {
            growthPoints >= 75 || todayMinutes >= 60 -> 3
            growthPoints >= 35 || todayMinutes >= 25 -> 2
            growthPoints >= 10 || todayMinutes >= 1 -> 1
            else -> 0
        }
        val stageName = when (stage) {
            3 -> "Blooming Plant"
            2 -> "Leafy Plant"
            1 -> "Young Sprout"
            else -> "Tiny Seedling"
        }

        return PlantGrowthStatus(
            stage = stage,
            stageName = stageName,
            todayStudyMinutes = todayMinutes,
            streakDays = streak
        )
    }

    suspend fun seedDefaultsIfNeeded() {
        val prefs = preferencesManager.getSnapshot()
        if (prefs.seededV3Defaults) return

        if (taskDao.getAllTasks().isEmpty()) {
            taskDao.insertTasks(
                listOf(
                    StudyTaskEntity(
                        title = "Complete 2 dynamic programming practice problems",
                        category = StudyTaskEntity.CATEGORY_CODING
                    ),
                    StudyTaskEntity(
                        title = "Revise core architecture notes for 25 minutes",
                        category = StudyTaskEntity.CATEGORY_STUDY
                    ),
                    StudyTaskEntity(
                        title = "Review starred Important Questions before sleep",
                        category = StudyTaskEntity.CATEGORY_REMINDER
                    )
                )
            )
        }

        if (questionDao.getAllQuestions().isEmpty()) {
            questionDao.insertQuestions(
                listOf(
                    ImportantQuestionEntity(
                        category = StudyTaskEntity.CATEGORY_CODING,
                        question = "When should you prefer a HashMap over a Binary Search Tree?",
                        answer = "When O(1) average lookup/insert is needed and key ordering or range queries are not required.",
                        revisionNote = "Watch out for worst-case O(n) hash collisions.",
                        isStarred = true
                    ),
                    ImportantQuestionEntity(
                        category = StudyTaskEntity.CATEGORY_STUDY,
                        question = "What is the key idea behind Active Recall vs passive re-reading?",
                        answer = "Retrieving an answer from memory strengthens neural pathways far more than recognizing text on a page.",
                        revisionNote = "Test yourself before checking notes.",
                        isStarred = true
                    ),
                    ImportantQuestionEntity(
                        category = StudyTaskEntity.CATEGORY_CODING,
                        question = "What is the difference between BFS and DFS space complexity on a tree?",
                        answer = "BFS uses O(W) queue space (max width); DFS uses O(H) stack space (tree height).",
                        revisionNote = "Balanced tree: W ≈ N/2, H = log N.",
                        isStarred = true
                    )
                )
            )
        }

        if (monitoredAppDao.getAllApps().isEmpty()) {
            val defaults = CallAndAppWhitelistPolicy.DEFAULT_MONITORED_SCROLL_PACKAGES.map { (pkg, name) ->
                MonitoredAppEntity(packageName = pkg, appName = name, isMonitored = true)
            }
            monitoredAppDao.upsertApps(defaults)
        }

        reconcileAlarms()
        preferencesManager.markSeededV3Defaults()
    }

    companion object {
        fun formatMinutes(minutes: Int): String {
            val h = minutes / 60
            val m = minutes % 60
            return if (h > 0) "${h}h ${m}m" else "${m}m"
        }
    }
}
