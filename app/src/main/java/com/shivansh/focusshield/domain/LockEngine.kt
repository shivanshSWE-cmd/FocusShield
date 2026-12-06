package com.shivansh.focusshield.domain

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.shivansh.focusshield.alarm.StudyAlarmScheduler
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.DistractionLogEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldDatabase
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.service.FocusLockTileService
import com.shivansh.focusshield.widget.FocusShieldGlanceWidget
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class LockEngine(
    private val context: Context,
    val database: FocusShieldDatabase,
    val preferencesManager: PreferencesManager,
    val alarmScheduler: StudyAlarmScheduler,
    val spacedRepetition: SpacedRepetitionScheduler
) {
    private val taskDao = database.studyTaskDao()
    private val sessionDao = database.focusSessionDao()
    private val flashcardDao = database.flashcardDao()
    private val appRuleDao = database.appRuleDao()
    private val distractionLogDao = database.distractionLogDao()

    val preferencesFlow: Flow<FocusShieldPreferences> = preferencesManager.preferencesFlow

    suspend fun getSnapshot(): FocusShieldPreferences = preferencesManager.getSnapshot()

    suspend fun startSession(
        mode: String,
        durationMinutes: Int,
        triggerSource: String,
        explicitTaskId: Long? = null,
        explicitTaskTitle: String? = null,
        explicitSubjectTag: String? = null,
        targetAppPackage: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.isLockActive(now)) {
            return snapshot.lockEndTimeEpochMillis
        }

        val resolvedMinutes = if (triggerSource == "AUTO_DOOMSCROLL" || triggerSource == "SHORTS_ESCALATION") {
            PenaltyCalculator.computeAutoLockMinutes(
                storedMultiplier = snapshot.currentDayPenaltyMultiplier,
                storedDayKey = snapshot.penaltyDayKey
            )
        } else {
            durationMinutes.coerceAtLeast(1)
        }

        val task = when {
            explicitTaskId != null && explicitTaskId > 0L -> taskDao.getTaskById(explicitTaskId)
            else -> taskDao.getNextPendingTask()
        }

        val taskId = task?.id ?: 0L
        val taskTitle = explicitTaskTitle?.takeIf { it.isNotBlank() }
            ?: task?.title
            ?: "Deep Study Session"
        val subjectTag = explicitSubjectTag?.takeIf { it.isNotBlank() }
            ?: task?.subjectTag
            ?: "General"

        val durationSec = resolvedMinutes * 60
        val endTime = now + durationSec * 1000L

        val initialStatus = if (triggerSource == "AUTO_DOOMSCROLL" || triggerSource == "SHORTS_ESCALATION") {
            FocusSessionEntity.STATUS_AUTO_TRIGGERED_LOCK
        } else {
            FocusSessionEntity.STATUS_ACTIVE
        }

        val sessionId = sessionDao.insertSession(
            FocusSessionEntity(
                taskId = taskId.takeIf { it > 0L },
                subjectTag = subjectTag,
                mode = mode,
                plannedDurationSec = durationSec,
                actualDurationSec = 0,
                startTimeEpochMillis = now,
                endTimeEpochMillis = endTime,
                status = initialStatus,
                blockedAttemptsCount = 0
            )
        )

        if (targetAppPackage != null) {
            val triggerType = if (triggerSource == "SHORTS_ESCALATION") {
                DistractionLogEntity.TRIGGER_SHORTS_NODE_DETECTED
            } else {
                DistractionLogEntity.TRIGGER_DOOMSCROLL_VELOCITY
            }
            distractionLogDao.insertLog(
                DistractionLogEntity(
                    packageName = targetAppPackage,
                    triggerType = triggerType,
                    timestampEpochMillis = now,
                    penaltyAppliedMinutes = resolvedMinutes
                )
            )
        }

        preferencesManager.setActiveSessionLock(
            lockEndTimeEpochMillis = endTime,
            sessionId = sessionId,
            taskId = taskId,
            taskTitle = taskTitle,
            subjectTag = subjectTag,
            mode = mode,
            triggerSource = triggerSource,
            plannedDurationSec = durationSec
        )

        notifySystemSurfaces()
        return endTime
    }

    suspend fun completeActiveSessionIfExpired(): Boolean {
        val snapshot = preferencesManager.getSnapshot()
        val now = System.currentTimeMillis()
        if (snapshot.lockEndTimeEpochMillis <= 0L || now < snapshot.lockEndTimeEpochMillis) {
            return false
        }

        if (snapshot.activeSessionId > 0L) {
            val existing = sessionDao.getSessionById(snapshot.activeSessionId)
            val finalStatus = if (existing?.status == FocusSessionEntity.STATUS_AUTO_TRIGGERED_LOCK) {
                FocusSessionEntity.STATUS_COMPLETED
            } else {
                FocusSessionEntity.STATUS_COMPLETED
            }
            sessionDao.finishSession(
                sessionId = snapshot.activeSessionId,
                actualDurationSec = snapshot.plannedDurationSec,
                endTimeEpochMillis = snapshot.lockEndTimeEpochMillis,
                status = finalStatus
            )
        }

        if (snapshot.activeTaskId > 0L &&
            (snapshot.activeMode == FocusSessionEntity.MODE_POMODORO_25_5 ||
                snapshot.activeMode == FocusSessionEntity.MODE_DEEP_FLOW_50_10)
        ) {
            taskDao.incrementCompletedPomodoro(snapshot.activeTaskId)
        }

        preferencesManager.clearActiveLock()
        notifySystemSurfaces()
        return true
    }

    suspend fun abortActiveSessionEarly() {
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

        val todayKey = PenaltyCalculator.currentPenaltyDayKey()
        val nextMultiplier = PenaltyCalculator.nextEscalatedMultiplier(
            currentMultiplier = snapshot.currentDayPenaltyMultiplier,
            storedDayKey = snapshot.penaltyDayKey
        )
        preferencesManager.setPenaltyState(nextMultiplier, todayKey)

        distractionLogDao.insertLog(
            DistractionLogEntity(
                packageName = context.packageName,
                triggerType = DistractionLogEntity.TRIGGER_EARLY_ABORT_PENALTY,
                timestampEpochMillis = now,
                penaltyAppliedMinutes = PreferencesManager.BASE_LOCK_MINUTES * nextMultiplier
            )
        )

        preferencesManager.clearActiveLock()
        notifySystemSurfaces()
    }

    suspend fun recordBlockedAttempt(packageName: String, triggerType: String) {
        val now = System.currentTimeMillis()
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.activeSessionId > 0L) {
            sessionDao.incrementBlockedAttempts(snapshot.activeSessionId)
        }
        distractionLogDao.insertLog(
            DistractionLogEntity(
                packageName = packageName,
                triggerType = triggerType,
                timestampEpochMillis = now,
                penaltyAppliedMinutes = 0
            )
        )
    }

    suspend fun countRecentShortsBlocks(packageName: String, windowMinutes: Int = 5): Int {
        val sinceMillis = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(windowMinutes.toLong())
        return distractionLogDao.countRecentShortsBlocks(packageName, sinceMillis)
    }

    suspend fun toggleTaskCompletion(task: StudyTaskEntity) {
        val updated = if (!task.isCompleted) {
            alarmScheduler.cancelTaskReminder(task.id)
            spacedRepetition.advanceTaskRevision(task)
        } else {
            spacedRepetition.resetTaskForRevision(task).also {
                alarmScheduler.scheduleTaskReminder(it)
            }
        }
        taskDao.updateTask(updated)
        notifySystemSurfaces()
    }

    suspend fun completeTaskById(taskId: Long) {
        val task = taskDao.getTaskById(taskId) ?: return
        if (!task.isCompleted) {
            toggleTaskCompletion(task)
        }
    }

    suspend fun saveTask(task: StudyTaskEntity): Long {
        val id = if (task.id == 0L) {
            taskDao.insertTask(task)
        } else {
            taskDao.updateTask(task)
            task.id
        }
        val persisted = task.copy(id = id)
        if (!persisted.isCompleted) {
            alarmScheduler.scheduleTaskReminder(persisted)
        } else {
            alarmScheduler.cancelTaskReminder(persisted.id)
        }
        notifySystemSurfaces()
        return id
    }

    suspend fun deleteTask(task: StudyTaskEntity) {
        alarmScheduler.cancelTaskReminder(task.id)
        taskDao.deleteTask(task)
        notifySystemSurfaces()
    }

    suspend fun reconcileDailyTasksAndAlarms() {
        enforceSingleNonScrollingCustomApp()
        val todayStart = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        taskDao.resetRecurringTasksBefore(todayStart)
        taskDao.getAllTasks().forEach { task ->
            if (!task.isCompleted) {
                alarmScheduler.scheduleTaskReminder(task)
            }
        }
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.morningAlarmEnabled) {
            alarmScheduler.scheduleMorningProofAlarm(
                snapshot.morningAlarmHour,
                snapshot.morningAlarmMinute
            )
        }
    }

    suspend fun seedDefaultsIfNeeded() {
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.seededV2Defaults) return

        val today = LocalDate.now()
        fun timeMillis(hour: Int, min: Int): Long =
            today.atTime(LocalTime.of(hour, min)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        if (taskDao.getAllTasks().isEmpty()) {
            val defaultTasks = listOf(
                StudyTaskEntity(
                    title = "DAA — Dynamic Programming & Greedy Proofs",
                    subjectTag = "DAA",
                    priority = StudyTaskEntity.PRIORITY_CRITICAL,
                    estimatedPomodoros = 3,
                    scheduledTimeEpochMillis = timeMillis(17, 0),
                    recurrenceRule = StudyTaskEntity.RECURRENCE_DAILY
                ),
                StudyTaskEntity(
                    title = "DBMS — BCNF Normalization & B+ Tree Indexing",
                    subjectTag = "DBMS",
                    priority = StudyTaskEntity.PRIORITY_MEDIUM,
                    estimatedPomodoros = 2,
                    scheduledTimeEpochMillis = timeMillis(18, 30),
                    recurrenceRule = StudyTaskEntity.RECURRENCE_DAILY
                ),
                StudyTaskEntity(
                    title = "Data Analytics — Regression & PCA Feature Cleaning",
                    subjectTag = "DA",
                    priority = StudyTaskEntity.PRIORITY_MEDIUM,
                    estimatedPomodoros = 2,
                    scheduledTimeEpochMillis = timeMillis(20, 0),
                    recurrenceRule = StudyTaskEntity.RECURRENCE_DAILY
                ),
                StudyTaskEntity(
                    title = "Constitution of India — Fundamental Rights & Writs",
                    subjectTag = "COI",
                    priority = StudyTaskEntity.PRIORITY_MEDIUM,
                    estimatedPomodoros = 1,
                    scheduledTimeEpochMillis = timeMillis(21, 15),
                    recurrenceRule = StudyTaskEntity.RECURRENCE_WEEKDAYS
                ),
                StudyTaskEntity(
                    title = "Coding Practice — 2 Graph BFS/Dijkstra Problems",
                    subjectTag = "Coding",
                    priority = StudyTaskEntity.PRIORITY_CRITICAL,
                    estimatedPomodoros = 2,
                    scheduledTimeEpochMillis = timeMillis(22, 0),
                    recurrenceRule = StudyTaskEntity.RECURRENCE_DAILY
                )
            )
            taskDao.insertTasks(defaultTasks)
        }

        if (flashcardDao.getAllFlashcards().isEmpty()) {
            val defaultCards = listOf(
                FlashcardEntity(
                    subjectTag = "DAA",
                    question = "What is the time complexity of Dijkstra's algorithm with a binary min-heap on V vertices and E edges?",
                    answer = "O((V + E) log V)",
                    distractor1 = "O(V^2 log V)",
                    distractor2 = "O(V * E)",
                    distractor3 = "O(V + E)"
                ),
                FlashcardEntity(
                    subjectTag = "DBMS",
                    question = "Which normal form eliminates all transitive functional dependencies of non-prime attributes on candidate keys?",
                    answer = "Third Normal Form (3NF)",
                    distractor1 = "First Normal Form (1NF)",
                    distractor2 = "Second Normal Form (2NF)",
                    distractor3 = "Fourth Normal Form (4NF)"
                ),
                FlashcardEntity(
                    subjectTag = "COI",
                    question = "Which Article of the Constitution of India empowers the Supreme Court to issue writs like Habeas Corpus and Mandamus?",
                    answer = "Article 32",
                    distractor1 = "Article 19",
                    distractor2 = "Article 21",
                    distractor3 = "Article 226"
                ),
                FlashcardEntity(
                    subjectTag = "DA",
                    question = "In Principal Component Analysis (PCA), the first principal component maximizes what quantity?",
                    answer = "Projected variance of the data",
                    distractor1 = "Mean squared classification error",
                    distractor2 = "L1 sparsity of weights",
                    distractor3 = "Euclidean distance between centroids"
                ),
                FlashcardEntity(
                    subjectTag = "Coding",
                    question = "Which data structure guarantees O(1) amortized lookup and O(1) insertion without preserving sorted order?",
                    answer = "Hash Table",
                    distractor1 = "AVL Tree",
                    distractor2 = "Min-Heap",
                    distractor3 = "Trie"
                )
            )
            flashcardDao.insertFlashcards(defaultCards)
        }

        val allRules = appRuleDao.getAllRules()
        if (allRules.isEmpty()) {
            val defaultRules = listOf(
                AppRuleEntity(
                    packageName = "com.google.android.youtube",
                    appName = "YouTube",
                    ruleType = AppRuleEntity.RULE_SHORTS_REELS_ONLY,
                    scrollThresholdSeconds = 45
                ),
                AppRuleEntity(
                    packageName = "com.instagram.android",
                    appName = "Instagram",
                    ruleType = AppRuleEntity.RULE_SHORTS_REELS_ONLY,
                    scrollThresholdSeconds = 45
                ),
                AppRuleEntity(
                    packageName = "com.twitter.android",
                    appName = "X (Twitter)",
                    ruleType = AppRuleEntity.RULE_INTENT_GATE_5S,
                    scrollThresholdSeconds = 45
                ),
                AppRuleEntity(
                    packageName = "com.reddit.frontpage",
                    appName = "Reddit",
                    ruleType = AppRuleEntity.RULE_INTENT_GATE_5S,
                    scrollThresholdSeconds = 45
                ),
                AppRuleEntity(
                    packageName = "com.android.chrome",
                    appName = "Chrome",
                    ruleType = AppRuleEntity.RULE_FULL_BLOCK,
                    scrollThresholdSeconds = 60
                ),
                AppRuleEntity(
                    packageName = "com.sec.android.app.popupcalculator",
                    appName = "Samsung Calculator",
                    ruleType = AppRuleEntity.RULE_WHITELIST_STUDY_TOOL,
                    scrollThresholdSeconds = 45
                )
            )
            appRuleDao.upsertRules(defaultRules)
        } else {
            enforceSingleNonScrollingCustomApp()
        }

        if (snapshot.examDateEpochMillis == 0L) {
            val defaultExamMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(21)
            preferencesManager.setExamSprint(
                name = "Semester Exams & Coding Sprint",
                dateEpochMillis = defaultExamMillis,
                dailyTargetMinutes = 240
            )
        }

        reconcileDailyTasksAndAlarms()
        preferencesManager.markSeededV2Defaults()
    }

    suspend fun enforceSingleNonScrollingCustomApp() {
        val whitelisted = appRuleDao.getAllRules()
            .filter { it.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL }
        var keptPackage: String? = null
        whitelisted.forEach { rule ->
            if (ScrollingAppClassifier.isDisallowedScrollingApp(rule.packageName, rule.appName) ||
                ScrollingAppClassifier.isPhoneOrCallPackage(rule.packageName)
            ) {
                appRuleDao.demoteScrollingWhitelistApp(rule.packageName)
            } else if (keptPackage == null) {
                keptPackage = rule.packageName
            }
        }
        if (keptPackage != null) {
            appRuleDao.clearOtherWhitelistedApps(keptPackage)
        }
    }

    suspend fun notifySystemSurfaces() {
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, FocusLockTileService::class.java)
            )
        }
        runCatching {
            FocusShieldGlanceWidget.refreshAll(context)
        }
    }
}
