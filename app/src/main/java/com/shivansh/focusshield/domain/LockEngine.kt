package com.shivansh.focusshield.domain

import android.content.Context
import com.shivansh.focusshield.alarm.StudyAlarmScheduler
import com.shivansh.focusshield.data.local.DailyStatEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldDatabase
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.MonitoredAppEntity
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.data.local.ScheduledWindowEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class DayVerdict(
    val title: String,
    val subtitle: String,
    val sproutMoodLabel: String,
    val studyMinutesToday: Int,
    val doomscrollLocksToday: Int,
    val reelsToday: Int,
    val urgesResistedToday: Int,
    val treeHealth: Int
)

data class MorningRecap(
    val yesterdayFocusMinutes: Int,
    val yesterdayScrollMinutes: Int,
    val yesterdayUrgesResisted: Int,
    val netFocusScore: Int,
    val headline: String
)

data class PlantGrowthStatus(
    val stage: Int, // 0..4 (5 stages: Seed -> Sapling -> Rooted Tree -> Flourishing Canopy -> Blossom & Firefly Elder)
    val stageName: String,
    val todayStudyMinutes: Int,
    val streakDays: Int,
    val focusXpTotal: Int,
    val tierName: String,
    val treeHealth: Int
)

class LockEngine(
    private val context: Context,
    val database: FocusShieldDatabase,
    val preferencesManager: PreferencesManager,
    val alarmScheduler: StudyAlarmScheduler
) {
    private val taskDao = database.studyTaskDao()
    private val questionDao = database.importantQuestionDao()
    private val sessionDao = database.focusSessionDao()
    private val monitoredAppDao = database.monitoredAppDao()
    private val windowDao = database.scheduledWindowDao()
    private val dailyStatDao = database.dailyStatDao()
    private val cognitiveDao = database.cognitiveDao()

    val preferencesFlow = preferencesManager.preferencesFlow

    suspend fun recordCognitiveAttempt(
        domain: CognitiveDomain,
        difficultyTier: Int,
        isCorrect: Boolean,
        reactionLatencyMs: Long,
        awardXp: Int = if (isCorrect) 25 else 0
    ): Int {
        cognitiveDao.insertAttempt(
            com.shivansh.focusshield.data.local.CognitiveAttemptEntity(
                domain = domain.name,
                difficultyTier = difficultyTier,
                isCorrect = isCorrect,
                reactionLatencyMs = reactionLatencyMs,
                xpAwarded = awardXp
            )
        )
        if (awardXp > 0) {
            preferencesManager.addFocusXpAndStreak(
                xpDelta = awardXp,
                healthDelta = 6,
                countsForStreak = false
            )
            upsertTodayStatDelta(xpDelta = awardXp, healthSnapshot = preferencesManager.getSnapshot().treeHealth)
        }
        return awardXp
    }

    suspend fun calibrateNBack(accuracy: Float): Int {
        val current = preferencesManager.getSnapshot().nBackLevel
        val next = CognitiveGenerator.calibrateNBackLevel(current, accuracy)
        preferencesManager.setNBackLevel(next)
        return next
    }

    suspend fun saveIqReport(
        candidateName: String,
        result: PsychometricResult,
        isMensaSelfReport: Boolean = false
    ): com.shivansh.focusshield.data.local.IqReportEntity {
        val preliminary = com.shivansh.focusshield.data.local.IqReportEntity(
            candidateName = candidateName.ifBlank { "FocusShield Scholar" },
            estimatedIq = result.estimatedIq,
            thetaScore = result.thetaScore,
            percentile = result.percentile,
            stanine = result.stanine,
            tScore = result.tScore,
            patternScore = result.patternScore,
            memoryScore = result.memoryScore,
            spatialScore = result.spatialScore,
            speedScore = result.speedScore,
            durationSec = result.durationSec,
            correctCount = result.correctCount,
            totalItems = result.totalItems,
            isMensaSelfReport = isMensaSelfReport
        )
        val insertedId = cognitiveDao.insertReport(preliminary)
        return preliminary.copy(id = insertedId)
    }

    suspend fun startMensaShieldSession() {
        val until = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(25)
        preferencesManager.setMensaSessionUntil(until)
    }

    suspend fun getSnapshot(): FocusShieldPreferences = preferencesManager.getSnapshot()

    suspend fun startLock(
        triggerSource: String,
        durationSec: Int = PreferencesManager.LOCK_DURATION_SEC,
        sessionMode: String = FocusSessionEntity.MODE_LOCK_12M,
        beastMode: Boolean = false,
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
            ?: "Deep Focus Sanctuary"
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
                blockedAttemptsCount = 0,
                sessionMode = sessionMode,
                xpEarned = 0
            )
        )

        val warningUntil = if (triggerSource == "AUTO_DOOMSCROLL") {
            now + TimeUnit.MINUTES.toMillis(12)
        } else {
            0L
        }
        if (triggerSource == "AUTO_DOOMSCROLL") {
            preferencesManager.adjustTreeHealth(-8)
            recordUrgeEventToday(resisted = false)
        }

        preferencesManager.setActiveLock(
            lockEndTimeEpochMillis = endTime,
            sessionId = sessionId,
            taskTitle = taskTitle,
            triggerSource = triggerSource,
            sessionMode = sessionMode,
            beastMode = beastMode,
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

        val focusMins = (snapshot.plannedDurationSec / 60).coerceAtLeast(1)
        val xpBonus = (focusMins * 2) + if (snapshot.activeBeastMode) 20 else 0

        if (snapshot.activeSessionId > 0L) {
            sessionDao.finishSession(
                sessionId = snapshot.activeSessionId,
                actualDurationSec = snapshot.plannedDurationSec,
                endTimeEpochMillis = snapshot.lockEndTimeEpochMillis,
                status = FocusSessionEntity.STATUS_COMPLETED,
                xpEarned = xpBonus
            )
        }

        preferencesManager.addFocusXpAndStreak(
            xpDelta = xpBonus,
            healthDelta = 8,
            countsForStreak = true
        )
        upsertTodayStatDelta(
            focusMinutesDelta = focusMins,
            xpDelta = xpBonus,
            healthSnapshot = preferencesManager.getSnapshot().treeHealth
        )
        preferencesManager.clearActiveLock(brokenEarly = false)
        return true
    }

    suspend fun abortActiveLockEarly() {
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.activeBeastMode) {
            // Beast Mode strictly disallows early session termination
            return
        }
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
                status = FocusSessionEntity.STATUS_BROKEN_EARLY,
                xpEarned = 0
            )
        }
        preferencesManager.adjustTreeHealth(-12)
        preferencesManager.clearActiveLock(brokenEarly = true)
        AccountabilitySmsHelper.maybeSendBreachAlert(
            context = context,
            preferencesManager = preferencesManager,
            reason = "cancelled a focus session early"
        )
    }

    suspend fun recordBlockedAttempt() {
        val snapshot = preferencesManager.getSnapshot()
        if (snapshot.activeSessionId > 0L) {
            sessionDao.incrementBlockedAttempts(snapshot.activeSessionId)
        }
    }

    suspend fun recordMindfulPauseResisted(): Int {
        val newCount = preferencesManager.recordUrgeResisted(xpBonus = 15, healthGain = 4)
        recordUrgeEventToday(resisted = true, xpDelta = 15)
        return newCount
    }

    suspend fun recordReelOpenedToday() {
        val todayKey = LocalDate.now().toEpochDay()
        val count = preferencesManager.incrementDailyReelsCount()
        val stat = getOrCreateDailyStat(todayKey)
        dailyStatDao.upsertStat(stat.copy(reelsOpened = count))
    }

    suspend fun syncTodayScrollAndCheckAccountability(scrollMinutesFromUsage: Int) {
        val todayKey = LocalDate.now().toEpochDay()
        val stat = getOrCreateDailyStat(todayKey)
        val prevHealth = preferencesManager.getSnapshot().treeHealth
        dailyStatDao.upsertStat(
            stat.copy(
                doomscrollMinutes = scrollMinutesFromUsage,
                treeHealth = prevHealth
            )
        )
        val prefs = preferencesManager.getSnapshot()
        if (prefs.accountabilityEnabled &&
            scrollMinutesFromUsage >= prefs.accountabilityDailyScrollLimitMin
        ) {
            AccountabilitySmsHelper.maybeSendBreachAlert(
                context = context,
                preferencesManager = preferencesManager,
                reason = "crossed their ${prefs.accountabilityDailyScrollLimitMin}m daily scrolling limit"
            )
        }
    }

    suspend fun recordMonitoredAppOpenAndCheckCap(
        packageName: String,
        appUsedMinutesToday: Int
    ): AppCapCheckResult {
        val rule = monitoredAppDao.getAppByPackage(packageName) ?: return AppCapCheckResult.ALLOWED
        if (!rule.isMonitored) return AppCapCheckResult.ALLOWED

        val todayKey = LocalDate.now().toEpochDay()
        val nextOpens = rule.effectiveOpensToday(todayKey) + 1
        monitoredAppDao.upsertApp(
            rule.copy(
                opensToday = nextOpens,
                lastOpenDayKey = todayKey
            )
        )

        val minuteCapReached = rule.dailyMinuteCap > 0 && appUsedMinutesToday >= rule.dailyMinuteCap
        val openCapReached = rule.dailyOpenCap > 0 && nextOpens > rule.dailyOpenCap
        return when {
            minuteCapReached -> AppCapCheckResult.MINUTE_CAP_EXCEEDED
            openCapReached -> AppCapCheckResult.OPEN_CAP_EXCEEDED
            else -> AppCapCheckResult.ALLOWED
        }
    }

    suspend fun getActiveScheduledWindow(): ScheduledWindowEntity? {
        val nowTime = LocalTime.now()
        val minuteOfDay = nowTime.hour * 60 + nowTime.minute
        return windowDao.getEnabledWindows().firstOrNull { it.isActiveNow(minuteOfDay) }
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
            preferencesManager.addFocusXpAndStreak(xpDelta = 10, healthDelta = 2, countsForStreak = false)
            upsertTodayStatDelta(xpDelta = 10, healthSnapshot = preferencesManager.getSnapshot().treeHealth)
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
        val autoLocks = sessions.count {
            it.status == FocusSessionEntity.STATUS_AUTO_TRIGGERED_LOCK ||
                (it.blockedAttemptsCount > 0 && it.plannedDurationSec == PreferencesManager.LOCK_DURATION_SEC)
        }
        val prefs = preferencesManager.getSnapshot()
        val reelsToday = prefs.effectiveReelsToday()
        val urgesResisted = prefs.effectiveUrgesResistedToday()

        val studyFormatted = formatMinutes(studyMinutes)
        val scrollFormatted = formatMinutes(scrollMinutesFromUsage)

        return when {
            studyMinutes >= 60 && scrollMinutesFromUsage <= 45 -> DayVerdict(
                title = "$studyFormatted Reclaimed for Deep Study",
                subtitle = "JOMO Win: You resisted $urgesResisted urges and kept scrolling to $scrollFormatted.",
                sproutMoodLabel = "Thriving & Calm",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday,
                urgesResistedToday = urgesResisted,
                treeHealth = prefs.treeHealth
            )
            studyMinutes >= 20 || urgesResisted >= 2 -> DayVerdict(
                title = "$studyFormatted Reclaimed vs $scrollFormatted Scrolled",
                subtitle = "Steady detachment. Your tree companion absorbed $urgesResisted resisted urges today.",
                sproutMoodLabel = "Growing Steadily",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday,
                urgesResistedToday = urgesResisted,
                treeHealth = prefs.treeHealth
            )
            scrollMinutesFromUsage > 60 -> DayVerdict(
                title = "$scrollFormatted Lost to Feeds Today",
                subtitle = "Gentle reset tomorrow: $reelsToday short videos watched. Protect your focus aura tonight.",
                sproutMoodLabel = "Wilting Softly",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday,
                urgesResistedToday = urgesResisted,
                treeHealth = prefs.treeHealth
            )
            else -> DayVerdict(
                title = "Clean Slate — $studyFormatted Reclaimed",
                subtitle = "Start a calm 15m or 25m Present Session to grow your tree.",
                sproutMoodLabel = "Resting Quietly",
                studyMinutesToday = studyMinutes,
                doomscrollLocksToday = autoLocks,
                reelsToday = reelsToday,
                urgesResistedToday = urgesResisted,
                treeHealth = prefs.treeHealth
            )
        }
    }

    suspend fun buildMorningRecapIfAvailable(): MorningRecap? {
        val prefs = preferencesManager.getSnapshot()
        val todayKey = LocalDate.now().toEpochDay()
        if (prefs.lastMorningRecapDayKey == todayKey) return null
        val yesterdayStat = dailyStatDao.getStatForDay(todayKey - 1L) ?: return null
        if (yesterdayStat.focusMinutes == 0 && yesterdayStat.doomscrollMinutes == 0 && yesterdayStat.urgesResisted == 0) {
            return null
        }
        val netScore = (yesterdayStat.focusMinutes + yesterdayStat.urgesResisted * 4 - yesterdayStat.doomscrollMinutes)
            .coerceIn(0, 100)
        val headline = if (yesterdayStat.focusMinutes >= yesterdayStat.doomscrollMinutes) {
            "Yesterday: ${formatMinutes(yesterdayStat.focusMinutes)} reclaimed • ${yesterdayStat.urgesResisted} urges resisted"
        } else {
            "Fresh start today: ${formatMinutes(yesterdayStat.focusMinutes)} studied yesterday"
        }
        return MorningRecap(
            yesterdayFocusMinutes = yesterdayStat.focusMinutes,
            yesterdayScrollMinutes = yesterdayStat.doomscrollMinutes,
            yesterdayUrgesResisted = yesterdayStat.urgesResisted,
            netFocusScore = netScore,
            headline = headline
        )
    }

    suspend fun computePlantGrowth(
        recentSessions: List<FocusSessionEntity>,
        prefs: FocusShieldPreferences? = null
    ): PlantGrowthStatus {
        val snapshot = prefs ?: preferencesManager.getSnapshot()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()

        val todayMinutes = recentSessions
            .filter { it.startTimeEpochMillis >= todayStart && it.status == FocusSessionEntity.STATUS_COMPLETED }
            .sumOf { it.actualDurationSec } / 60

        val completedDays = recentSessions
            .filter { it.status == FocusSessionEntity.STATUS_COMPLETED }
            .map { java.time.Instant.ofEpochMilli(it.startTimeEpochMillis).atZone(zone).toLocalDate() }
            .toSet()

        var computedStreak = 0
        var cursor = if (today in completedDays) today else today.minusDays(1)
        while (cursor in completedDays) {
            computedStreak++
            cursor = cursor.minusDays(1)
        }
        val effectiveStreak = maxOf(computedStreak, snapshot.streakDays)

        // 5 growth stages driven by daily Focus XP & unbroken streak
        val xp = snapshot.focusXpTotal
        val stage = when {
            xp >= 1400 || (todayMinutes >= 90 && effectiveStreak >= 5) -> 4
            xp >= 700 || todayMinutes >= 60 -> 3
            xp >= 300 || todayMinutes >= 25 -> 2
            xp >= 100 || todayMinutes >= 10 || effectiveStreak >= 1 -> 1
            else -> 0
        }
        val stageName = when (stage) {
            4 -> "Blossom Elder Tree"
            3 -> "Flourishing Canopy"
            2 -> "Rooted Tree"
            1 -> "Young Sapling"
            else -> "Seed & Sprout"
        }

        return PlantGrowthStatus(
            stage = stage,
            stageName = stageName,
            todayStudyMinutes = todayMinutes,
            streakDays = effectiveStreak,
            focusXpTotal = xp,
            tierName = snapshot.xpTierName(),
            treeHealth = snapshot.treeHealth
        )
    }

    private suspend fun getOrCreateDailyStat(dayKey: Long): DailyStatEntity =
        dailyStatDao.getStatForDay(dayKey) ?: DailyStatEntity(
            dayEpochKey = dayKey,
            hourlyUrgesCsv = DailyStatEntity.encodeHourlyUrges(List(24) { 0 })
        )

    private suspend fun upsertTodayStatDelta(
        focusMinutesDelta: Int = 0,
        xpDelta: Int = 0,
        healthSnapshot: Int = 85
    ) {
        val todayKey = LocalDate.now().toEpochDay()
        val stat = getOrCreateDailyStat(todayKey)
        dailyStatDao.upsertStat(
            stat.copy(
                focusMinutes = (stat.focusMinutes + focusMinutesDelta).coerceAtLeast(0),
                xpEarned = (stat.xpEarned + xpDelta).coerceAtLeast(0),
                treeHealth = healthSnapshot
            )
        )
    }

    private suspend fun recordUrgeEventToday(resisted: Boolean, xpDelta: Int = 0) {
        val todayKey = LocalDate.now().toEpochDay()
        val hour = LocalTime.now().hour.coerceIn(0, 23)
        val stat = getOrCreateDailyStat(todayKey)
        val hourly = stat.hourlyUrgesList().toMutableList()
        hourly[hour] = hourly[hour] + 1
        dailyStatDao.upsertStat(
            stat.copy(
                urgesResisted = stat.urgesResisted + if (resisted) 1 else 0,
                xpEarned = stat.xpEarned + xpDelta,
                hourlyUrgesCsv = DailyStatEntity.encodeHourlyUrges(hourly)
            )
        )
    }

    suspend fun seedDefaultsIfNeeded() {
        val prefs = preferencesManager.getSnapshot()
        if (!prefs.seededV3Defaults) {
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
            preferencesManager.markSeededV3Defaults()
        }

        if (!prefs.seededV4Defaults) {
            if (windowDao.getAllWindows().isEmpty()) {
                windowDao.upsertWindow(
                    ScheduledWindowEntity(
                        label = "Sleep Sanctuary",
                        startMinutesOfDay = 23 * 60, // 11:00 PM
                        endMinutesOfDay = 6 * 60 + 30, // 6:30 AM
                        isEnabled = false,
                        strictBeastMode = true
                    )
                )
            }
            preferencesManager.markSeededV4Defaults()
        }

        reconcileAlarms()
    }

    enum class AppCapCheckResult {
        ALLOWED,
        OPEN_CAP_EXCEEDED,
        MINUTE_CAP_EXCEEDED
    }

    companion object {
        fun formatMinutes(minutes: Int): String {
            val h = minutes / 60
            val m = minutes % 60
            return if (h > 0) "${h}h ${m}m" else "${m}m"
        }
    }
}
