package com.shivansh.focusshield.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.data.local.CognitiveAttemptEntity
import com.shivansh.focusshield.data.local.DailyStatEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.IqReportEntity
import com.shivansh.focusshield.data.local.MonitoredAppEntity
import com.shivansh.focusshield.data.local.ScheduledWindowEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.AccountabilitySmsHelper
import com.shivansh.focusshield.domain.AssessmentItemResponse
import com.shivansh.focusshield.domain.CallAndAppWhitelistPolicy
import com.shivansh.focusshield.domain.CognitiveDomain
import com.shivansh.focusshield.domain.DailyUsageSummary
import com.shivansh.focusshield.domain.DayVerdict
import com.shivansh.focusshield.domain.MorningRecap
import com.shivansh.focusshield.domain.PlantGrowthStatus
import com.shivansh.focusshield.domain.PsychometricResult
import com.shivansh.focusshield.domain.PsychometricScorer
import com.shivansh.focusshield.domain.UsageStatsTracker
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.service.ScrollGuardAccessibilityService
import com.shivansh.focusshield.ui.components.SproutMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class HomeUiState(
    val isLockActive: Boolean = false,
    val activeBeastMode: Boolean = false,
    val beastModeSelected: Boolean = false,
    val remainingMillis: Long = 0L,
    val lockProgress: Float = 0f,
    val focusVsScrollRatio: Float = 1f,
    val sproutMood: SproutMood = SproutMood.IDLE,
    val plantGrowth: PlantGrowthStatus = PlantGrowthStatus(0, "Seed & Sprout", 0, 0, 0, "Novice", 85),
    val reelsTodayCount: Int = 0,
    val urgesResistedToday: Int = 0,
    val todayScrollMinutes: Int = 0,
    val quickRecallQuestion: ImportantQuestionEntity? = null,
    val morningRecap: MorningRecap? = null,
    val cognitiveSharpnessIndex: Int = 50,
    val tasks: List<StudyTaskEntity> = emptyList(),
    val allowedSingleAppName: String = "",
    val isShieldHealthy: Boolean = false
)

data class CognitiveUiState(
    val sharpnessIndex: Int = 50,
    val nBackLevel: Int = 2,
    val recentAttempts: List<CognitiveAttemptEntity> = emptyList(),
    val reports: List<IqReportEntity> = emptyList(),
    val defaultCandidateName: String = "Scholar"
)

data class RecallUiState(
    val questions: List<ImportantQuestionEntity> = emptyList(),
    val categoryFilter: String = "ALL",
    val starredOnly: Boolean = false
)

data class DayReportUiState(
    val verdict: DayVerdict = DayVerdict("Clean Slate — 0m Reclaimed", "Start a calm session to grow your tree.", "Resting Quietly", 0, 0, 0, 0, 85),
    val plantGrowth: PlantGrowthStatus = PlantGrowthStatus(0, "Seed & Sprout", 0, 0, 0, "Novice", 85),
    val usageSummary: DailyUsageSummary = DailyUsageSummary(false, 0, 0, emptyList()),
    val weeklyStats: List<DailyStatEntity> = emptyList(),
    val todayHourlyUrges: List<Int> = List(24) { 0 },
    val recentSessions: List<FocusSessionEntity> = emptyList(),
    val sproutMood: SproutMood = SproutMood.IDLE
)

data class InstalledAppChoice(
    val packageName: String,
    val appName: String,
    val isScrollingApp: Boolean,
    val isSelectedSingleApp: Boolean,
    val isMonitoredForScrolling: Boolean,
    val dailyMinuteCap: Int,
    val dailyOpenCap: Int,
    val opensToday: Int,
    val iconBitmap: Bitmap?
)

data class ShieldSetupUiState(
    val apps: List<InstalledAppChoice> = emptyList(),
    val searchQuery: String = "",
    val allowedSingleAppPackage: String = "",
    val allowedSingleAppName: String = "",
    val requireQuestionsToUnlockEarly: Boolean = true,
    val shortFormDetectorEnabled: Boolean = true,
    val mindfulPauseEnabled: Boolean = true,
    val cognitiveGateEnabled: Boolean = false,
    val continuousScrollThresholdSec: Int = 90,
    val scheduledWindows: List<ScheduledWindowEntity> = emptyList(),
    val accountabilityEnabled: Boolean = false,
    val accountabilityUserName: String = "User",
    val accountabilityPartnerName: String = "",
    val accountabilityPartnerPhone: String = "",
    val accountabilityDailyScrollLimitMin: Int = 45,
    val isLoadingApps: Boolean = true
)

data class PermissionHealthState(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val smsGranted: Boolean = false
) {
    val readyCount: Int
        get() = listOf(
            accessibilityEnabled,
            overlayGranted,
            usageAccessGranted,
            notificationsGranted,
            exactAlarmsGranted,
            batteryUnrestricted
        ).count { it }
    val allGranted: Boolean get() = readyCount == 6
}

class FocusShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusShieldApp
    private val db = app.container.database
    private val lockEngine = app.container.lockEngine
    private val prefsManager = app.container.preferencesManager

    private val recallCategoryFlow = MutableStateFlow("ALL")
    private val recallStarredOnlyFlow = MutableStateFlow(false)
    private val setupSearchFlow = MutableStateFlow("")
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppMeta>>(emptyList())
    private val loadingAppsFlow = MutableStateFlow(true)
    private val usageRefreshTick = MutableStateFlow(0)
    private val morningRecapFlow = MutableStateFlow<MorningRecap?>(null)

    private val _healthState = MutableStateFlow(PermissionHealthState())
    val healthState: StateFlow<PermissionHealthState> = _healthState.asStateFlow()

    private val _dayReportState = MutableStateFlow(DayReportUiState())
    val dayReportState: StateFlow<DayReportUiState> = _dayReportState.asStateFlow()

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val cognitiveState: StateFlow<CognitiveUiState> = combine(
        lockEngine.preferencesFlow,
        db.cognitiveDao().observeRecentAttempts(),
        db.cognitiveDao().observeAllReports()
    ) { prefs, attempts, reports ->
        CognitiveUiState(
            sharpnessIndex = PsychometricScorer.computeReadinessIndex(attempts),
            nBackLevel = prefs.nBackLevel,
            recentAttempts = attempts,
            reports = reports,
            defaultCandidateName = prefs.accountabilityUserName
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CognitiveUiState())

    val homeState: StateFlow<HomeUiState> = combine(
        lockEngine.preferencesFlow,
        db.studyTaskDao().observeAllTasks(),
        db.focusSessionDao().observeRecentSessions(),
        db.importantQuestionDao().observeAllQuestions(),
        _dayReportState,
        morningRecapFlow,
        cognitiveState,
        tickerFlow,
        usageRefreshTick
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val prefs = values[0] as com.shivansh.focusshield.data.local.FocusShieldPreferences
        @Suppress("UNCHECKED_CAST")
        val tasks = values[1] as List<StudyTaskEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[2] as List<FocusSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val questions = values[3] as List<ImportantQuestionEntity>
        val report = values[4] as DayReportUiState
        val recap = values[5] as MorningRecap?
        val cog = values[6] as CognitiveUiState
        val now = values[7] as Long

        val remaining = prefs.remainingMillis(now)
        val isActive = remaining > 0L
        val progress = if (isActive && prefs.plannedDurationSec > 0) {
            1f - (remaining.toFloat() / (prefs.plannedDurationSec * 1000f)).coerceIn(0f, 1f)
        } else 0f

        val mood = when {
            prefs.doomscrollWarningUntilMillis > now -> SproutMood.WARNING
            isActive -> SproutMood.FOCUSING
            prefs.lastSessionBrokenEarly -> SproutMood.SLEEPY
            else -> SproutMood.IDLE
        }

        val growth = lockEngine.computePlantGrowth(sessions, prefs)
        val scrollMins = report.usageSummary.totalScrollingMinutes
        val studyMins = growth.todayStudyMinutes
        val balanceRatio = if (studyMins + scrollMins == 0) {
            1f
        } else {
            (studyMins.toFloat() / (studyMins + scrollMins).toFloat()).coerceIn(0.08f, 1f)
        }

        val quickCard = questions.firstOrNull { it.isStarred } ?: questions.firstOrNull()

        HomeUiState(
            isLockActive = isActive,
            activeBeastMode = prefs.activeBeastMode,
            beastModeSelected = prefs.beastModeDefaultToggle,
            remainingMillis = remaining,
            lockProgress = progress,
            focusVsScrollRatio = balanceRatio,
            sproutMood = mood,
            plantGrowth = growth,
            reelsTodayCount = prefs.effectiveReelsToday(),
            urgesResistedToday = prefs.effectiveUrgesResistedToday(),
            todayScrollMinutes = scrollMins,
            quickRecallQuestion = quickCard,
            morningRecap = recap,
            cognitiveSharpnessIndex = cog.sharpnessIndex,
            tasks = tasks,
            allowedSingleAppName = prefs.allowedSingleAppName,
            isShieldHealthy = ScrollGuardAccessibilityService.isServiceEnabled(app) && Settings.canDrawOverlays(app)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HomeUiState())

    val recallState: StateFlow<RecallUiState> = combine(
        db.importantQuestionDao().observeAllQuestions(),
        recallCategoryFlow,
        recallStarredOnlyFlow
    ) { questions, cat, starred ->
        val filtered = questions.filter { q ->
            (cat == "ALL" || q.category.equals(cat, true)) && (!starred || q.isStarred)
        }
        RecallUiState(questions = filtered, categoryFilter = cat, starredOnly = starred)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), RecallUiState())

    val shieldSetupState: StateFlow<ShieldSetupUiState> = combine(
        installedAppsFlow,
        db.monitoredAppDao().observeAllApps(),
        db.scheduledWindowDao().observeAllWindows(),
        lockEngine.preferencesFlow,
        setupSearchFlow,
        loadingAppsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val installed = values[0] as List<InstalledAppMeta>
        @Suppress("UNCHECKED_CAST")
        val monitoredList = values[1] as List<MonitoredAppEntity>
        @Suppress("UNCHECKED_CAST")
        val windows = values[2] as List<ScheduledWindowEntity>
        val prefs = values[3] as com.shivansh.focusshield.data.local.FocusShieldPreferences
        val query = values[4] as String
        val loading = values[5] as Boolean

        val todayKey = LocalDate.now().toEpochDay()
        val ruleByPkg = monitoredList.associateBy { it.packageName }

        val choices = installed
            .filter {
                query.isBlank() ||
                    it.appName.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
            .map { meta ->
                val rule = ruleByPkg[meta.packageName]
                InstalledAppChoice(
                    packageName = meta.packageName,
                    appName = meta.appName,
                    isScrollingApp = meta.isScrollingApp,
                    isSelectedSingleApp = meta.packageName == prefs.allowedSingleAppPackage,
                    isMonitoredForScrolling = rule?.isMonitored == true,
                    dailyMinuteCap = rule?.dailyMinuteCap ?: 30,
                    dailyOpenCap = rule?.dailyOpenCap ?: 6,
                    opensToday = rule?.effectiveOpensToday(todayKey) ?: 0,
                    iconBitmap = meta.iconBitmap
                )
            }
            .sortedWith(
                compareByDescending<InstalledAppChoice> { it.isSelectedSingleApp }
                    .thenByDescending { it.isMonitoredForScrolling }
                    .thenBy { it.appName.lowercase() }
            )

        ShieldSetupUiState(
            apps = choices,
            searchQuery = query,
            allowedSingleAppPackage = prefs.allowedSingleAppPackage,
            allowedSingleAppName = prefs.allowedSingleAppName,
            requireQuestionsToUnlockEarly = prefs.requireQuestionsToUnlockEarly,
            shortFormDetectorEnabled = prefs.shortFormDetectorEnabled,
            mindfulPauseEnabled = prefs.mindfulPauseEnabled,
            cognitiveGateEnabled = prefs.cognitiveGateEnabled,
            continuousScrollThresholdSec = prefs.continuousScrollThresholdSec,
            scheduledWindows = windows,
            accountabilityEnabled = prefs.accountabilityEnabled,
            accountabilityUserName = prefs.accountabilityUserName,
            accountabilityPartnerName = prefs.accountabilityPartnerName,
            accountabilityPartnerPhone = prefs.accountabilityPartnerPhone,
            accountabilityDailyScrollLimitMin = prefs.accountabilityDailyScrollLimitMin,
            isLoadingApps = loading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ShieldSetupUiState())

    init {
        refreshPermissions()
        loadInstalledApps()
        refreshDayReport()
    }

    fun refreshPermissions() {
        val powerMgr = app.getSystemService(PowerManager::class.java)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

        _healthState.value = PermissionHealthState(
            accessibilityEnabled = ScrollGuardAccessibilityService.isServiceEnabled(app),
            overlayGranted = Settings.canDrawOverlays(app),
            usageAccessGranted = UsageStatsTracker.hasUsageAccess(app),
            notificationsGranted = notifGranted,
            exactAlarmsGranted = app.container.alarmScheduler.canScheduleExactAlarms(),
            batteryUnrestricted = powerMgr?.isIgnoringBatteryOptimizations(app.packageName) == true,
            smsGranted = AccountabilitySmsHelper.hasSmsPermission(app)
        )
        usageRefreshTick.value += 1
        refreshDayReport()
    }

    fun refreshDayReport() {
        viewModelScope.launch(Dispatchers.IO) {
            val monitored = db.monitoredAppDao().getMonitoredApps().map { it.packageName }.toSet()
            val usage = UsageStatsTracker.collectTodayUsage(app, monitored)
            if (usage.hasUsagePermission) {
                lockEngine.syncTodayScrollAndCheckAccountability(usage.totalScrollingMinutes)
            }
            val verdict = lockEngine.computeTodayVerdict(usage.totalScrollingMinutes)
            val sessions = db.focusSessionDao().getSessionsSince(
                System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
            )
            val todayKey = LocalDate.now().toEpochDay()
            val weeklyStats = db.dailyStatDao().getStatsSince(todayKey - 6L)
            val todayStat = weeklyStats.firstOrNull { it.dayEpochKey == todayKey }
            val prefs = lockEngine.getSnapshot()
            val growth = lockEngine.computePlantGrowth(sessions, prefs)
            morningRecapFlow.value = lockEngine.buildMorningRecapIfAvailable()

            val mood = when {
                prefs.isLockActive() -> SproutMood.FOCUSING
                prefs.lastSessionBrokenEarly -> SproutMood.SLEEPY
                usage.totalScrollingMinutes > 60 && verdict.studyMinutesToday < 30 -> SproutMood.WARNING
                else -> SproutMood.IDLE
            }
            _dayReportState.value = DayReportUiState(
                verdict = verdict,
                plantGrowth = growth,
                usageSummary = usage,
                weeklyStats = weeklyStats,
                todayHourlyUrges = todayStat?.hourlyUrgesList() ?: List(24) { 0 },
                recentSessions = sessions,
                sproutMood = mood
            )
        }
    }

    fun markOnboardingReviewed() {
        viewModelScope.launch { prefsManager.setOnboardingDismissed(true) }
    }

    fun setBeastModeToggle(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setBeastModeDefaultToggle(enabled) }
    }

    fun startPresentSession(
        durationMinutes: Int = 25,
        beastMode: Boolean = false,
        task: StudyTaskEntity? = null
    ) {
        val mode = when {
            beastMode -> FocusSessionEntity.MODE_BEAST
            durationMinutes == 12 -> FocusSessionEntity.MODE_LOCK_12M
            else -> FocusSessionEntity.MODE_PRESENT
        }
        FocusLockForegroundService.startLock(
            context = app,
            triggerSource = "MANUAL",
            durationSec = durationMinutes * 60,
            sessionMode = mode,
            beastMode = beastMode,
            explicitTaskId = task?.id,
            explicitTaskTitle = task?.let { "${it.category}: ${it.title}" } ?: "${durationMinutes}m Present Session",
            showOverlayImmediately = beastMode
        )
    }

    fun startQuickPresetReminder(minutes: Int) {
        addQuickTask(
            title = "$minutes-minute study check-in",
            category = StudyTaskEntity.CATEGORY_REMINDER,
            quickMinutesFromNow = minutes
        )
    }

    fun dismissMorningRecap() {
        viewModelScope.launch {
            prefsManager.dismissMorningRecapToday()
            morningRecapFlow.value = null
        }
    }

    // Tasks & Quick 5-15m Reminders
    fun addQuickTask(
        title: String,
        category: String,
        quickMinutesFromNow: Int?,
        customHour: Int? = null,
        customMinute: Int? = null
    ) {
        if (title.isBlank()) return
        val scheduledMillis = when {
            quickMinutesFromNow != null && quickMinutesFromNow > 0 ->
                System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(quickMinutesFromNow.toLong())
            customHour != null && customMinute != null -> {
                var target = LocalDate.now().atTime(LocalTime.of(customHour.coerceIn(0, 23), customMinute.coerceIn(0, 59)))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (target <= System.currentTimeMillis()) {
                    target += TimeUnit.DAYS.toMillis(1)
                }
                target
            }
            else -> null
        }

        viewModelScope.launch {
            lockEngine.saveTask(
                StudyTaskEntity(
                    title = title.trim(),
                    category = category,
                    scheduledTimeEpochMillis = scheduledMillis
                )
            )
        }
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch { lockEngine.toggleTaskCompleted(task) }
    }

    fun deleteTask(task: StudyTaskEntity) {
        viewModelScope.launch { lockEngine.deleteTask(task) }
    }

    // Active Recall Vault
    fun setRecallFilter(category: String) {
        recallCategoryFlow.value = category
    }

    fun toggleStarredOnly() {
        recallStarredOnlyFlow.value = !recallStarredOnlyFlow.value
    }

    fun saveImportantQuestion(
        existingId: Long,
        category: String,
        question: String,
        answer: String,
        revisionNote: String,
        isStarred: Boolean
    ) {
        if (question.isBlank() || answer.isBlank()) return
        viewModelScope.launch {
            db.importantQuestionDao().insertQuestion(
                ImportantQuestionEntity(
                    id = existingId,
                    category = category,
                    question = question.trim(),
                    answer = answer.trim(),
                    revisionNote = revisionNote.trim(),
                    isStarred = isStarred
                )
            )
        }
    }

    fun toggleQuestionStar(item: ImportantQuestionEntity) {
        viewModelScope.launch {
            db.importantQuestionDao().updateQuestion(item.copy(isStarred = !item.isStarred))
        }
    }

    fun markQuestionGotIt(item: ImportantQuestionEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nextIntervalDays = when (item.masteredCount) {
                0 -> 1L
                1 -> 3L
                else -> 7L
            }
            db.importantQuestionDao().updateQuestion(
                item.copy(
                    timesReviewed = item.timesReviewed + 1,
                    masteredCount = item.masteredCount + 1,
                    lastReviewedEpochMillis = now,
                    nextReviewEpochMillis = now + TimeUnit.DAYS.toMillis(nextIntervalDays)
                )
            )
            prefsManager.addFocusXpAndStreak(xpDelta = 5, healthDelta = 2, countsForStreak = false)
        }
    }

    fun markQuestionReviewAgain(item: ImportantQuestionEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            db.importantQuestionDao().updateQuestion(
                item.copy(
                    timesReviewed = item.timesReviewed + 1,
                    masteredCount = 0,
                    lastReviewedEpochMillis = now,
                    nextReviewEpochMillis = now
                )
            )
        }
    }

    fun deleteQuestion(item: ImportantQuestionEntity) {
        viewModelScope.launch { db.importantQuestionDao().deleteQuestion(item) }
    }

    // Shield Rules & Friction Settings
    fun updateSetupSearch(query: String) {
        setupSearchFlow.value = query
    }

    fun selectSingleAllowedApp(choice: InstalledAppChoice) {
        if (choice.isScrollingApp) return
        viewModelScope.launch {
            if (choice.isSelectedSingleApp) {
                prefsManager.setAllowedSingleApp("", "")
            } else {
                prefsManager.setAllowedSingleApp(choice.packageName, choice.appName)
            }
        }
    }

    fun toggleMonitoredApp(choice: InstalledAppChoice, monitored: Boolean) {
        viewModelScope.launch {
            val existing = db.monitoredAppDao().getAppByPackage(choice.packageName)
            db.monitoredAppDao().upsertApp(
                (existing ?: MonitoredAppEntity(packageName = choice.packageName, appName = choice.appName))
                    .copy(appName = choice.appName, isMonitored = monitored)
            )
        }
    }

    fun updateAppCaps(packageName: String, appName: String, minuteCap: Int, openCap: Int) {
        viewModelScope.launch {
            val existing = db.monitoredAppDao().getAppByPackage(packageName)
            db.monitoredAppDao().upsertApp(
                (existing ?: MonitoredAppEntity(packageName = packageName, appName = appName, isMonitored = true))
                    .copy(
                        appName = appName,
                        isMonitored = true,
                        dailyMinuteCap = minuteCap.coerceIn(0, 240),
                        dailyOpenCap = openCap.coerceIn(0, 50)
                    )
            )
        }
    }

    fun setRequireQuestionsUnlock(required: Boolean) {
        viewModelScope.launch { prefsManager.setRequireQuestionsToUnlockEarly(required) }
    }

    fun setShortFormDetectorEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setShortFormDetectorEnabled(enabled) }
    }

    fun setMindfulPauseEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setMindfulPauseEnabled(enabled) }
    }

    fun setCognitiveGateEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setCognitiveGateEnabled(enabled) }
    }

    fun recordCognitivePractice(
        domain: CognitiveDomain,
        tier: Int,
        isCorrect: Boolean,
        latencyMs: Long
    ) {
        viewModelScope.launch {
            lockEngine.recordCognitiveAttempt(domain, tier, isCorrect, latencyMs)
        }
    }

    fun completeDualNBackPractice(accuracy: Float, avgLatencyMs: Long) {
        viewModelScope.launch {
            val level = prefsManager.getSnapshot().nBackLevel
            val success = accuracy >= 0.65f
            lockEngine.recordCognitiveAttempt(
                domain = CognitiveDomain.DUAL_N_BACK,
                difficultyTier = level,
                isCorrect = success,
                reactionLatencyMs = avgLatencyMs,
                awardXp = if (success) 25 else 5
            )
            lockEngine.calibrateNBack(accuracy)
        }
    }

    fun submitFullIqAssessment(
        candidateName: String,
        responses: List<AssessmentItemResponse>,
        durationSec: Int
    ) {
        viewModelScope.launch {
            val prefs = prefsManager.getSnapshot()
            val recentSpan = db.cognitiveDao().getRecentAttempts()
                .filter { it.domain == CognitiveDomain.REVERSE_OP_SPAN.name }
            val spanAcc = if (recentSpan.isNotEmpty()) {
                recentSpan.count { it.isCorrect }.toFloat() / recentSpan.size.toFloat()
            } else null

            val result = PsychometricScorer.scoreAssessment(
                responses = responses,
                totalDurationSec = durationSec,
                rollingNBackLevel = prefs.nBackLevel,
                rollingSpanAccuracy = spanAcc
            )
            responses.forEach { item ->
                lockEngine.recordCognitiveAttempt(
                    domain = item.domain,
                    difficultyTier = item.difficultyTier,
                    isCorrect = item.isCorrect,
                    reactionLatencyMs = item.reactionLatencyMs,
                    awardXp = 0
                )
            }
            prefsManager.addFocusXpAndStreak(xpDelta = 40, healthDelta = 10, countsForStreak = true)
            lockEngine.saveIqReport(candidateName = candidateName, result = result, isMensaSelfReport = false)
        }
    }

    fun launchMensaShieldSession() {
        viewModelScope.launch {
            lockEngine.startMensaShieldSession()
        }
    }

    fun recordMensaOfficialScore(candidateName: String, mensaIq: Int) {
        viewModelScope.launch {
            val iq = mensaIq.coerceIn(85, 145)
            val z = (iq - 100f) / 15f
            val pct = (PsychometricScorer.normalCdf(z.toDouble()) * 100.0).toFloat().coerceIn(16f, 99.9f)
            val stanine = ((5f + 2f * z).toInt()).coerceIn(1, 9)
            val tScore = (50f + z * 10f).toInt().coerceIn(30, 80)
            val derivedDomain = ((iq - 70) * 1.15f).toInt().coerceIn(45, 98)

            lockEngine.saveIqReport(
                candidateName = candidateName,
                result = PsychometricResult(
                    estimatedIq = iq,
                    thetaScore = z,
                    percentile = pct,
                    stanine = stanine,
                    tScore = tScore,
                    patternScore = derivedDomain,
                    memoryScore = derivedDomain,
                    spatialScore = derivedDomain,
                    speedScore = derivedDomain,
                    correctCount = 35,
                    totalItems = 35,
                    durationSec = 25 * 60,
                    recommendations = listOf("Verified Mensa International score logged into FocusShield.")
                ),
                isMensaSelfReport = true
            )
        }
    }

    fun setContinuousScrollThresholdSec(seconds: Int) {
        viewModelScope.launch { prefsManager.setContinuousScrollThresholdSec(seconds) }
    }

    fun toggleScheduledWindow(window: ScheduledWindowEntity) {
        viewModelScope.launch {
            db.scheduledWindowDao().upsertWindow(window.copy(isEnabled = !window.isEnabled))
        }
    }

    fun saveScheduledWindow(
        label: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        strictBeastMode: Boolean
    ) {
        if (label.isBlank()) return
        viewModelScope.launch {
            db.scheduledWindowDao().upsertWindow(
                ScheduledWindowEntity(
                    label = label.trim(),
                    startMinutesOfDay = (startHour * 60 + startMinute).coerceIn(0, 1439),
                    endMinutesOfDay = (endHour * 60 + endMinute).coerceIn(0, 1439),
                    isEnabled = true,
                    strictBeastMode = strictBeastMode
                )
            )
        }
    }

    fun deleteScheduledWindow(window: ScheduledWindowEntity) {
        viewModelScope.launch { db.scheduledWindowDao().deleteWindow(window) }
    }

    fun saveAccountabilityConfig(
        enabled: Boolean,
        userName: String,
        partnerName: String,
        partnerPhone: String,
        dailyScrollLimitMin: Int
    ) {
        viewModelScope.launch {
            prefsManager.setAccountabilityConfig(
                enabled = enabled,
                userName = userName,
                partnerName = partnerName,
                partnerPhone = partnerPhone,
                dailyScrollLimitMin = dailyScrollLimitMin
            )
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            loadingAppsFlow.value = true
            val loaded = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val browserPkgs = CallAndAppWhitelistPolicy.resolveBrowserPackages(app)
                val callPkgs = CallAndAppWhitelistPolicy.resolveAllowedCallPackages(app)
                val launcherPkgs = pm.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                    PackageManager.MATCH_ALL
                ).mapNotNull { it.activityInfo?.packageName }.toSet()

                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .asSequence()
                    .filter { info ->
                        info.packageName != app.packageName &&
                            info.packageName !in callPkgs &&
                            (info.packageName in launcherPkgs ||
                                info.packageName in CallAndAppWhitelistPolicy.DEFAULT_MONITORED_SCROLL_PACKAGES)
                    }
                    .distinctBy { it.packageName }
                    .map { info ->
                        val label = pm.getApplicationLabel(info).toString()
                        val isScrolling = CallAndAppWhitelistPolicy.isDisqualifiedFromSingleUtility(
                            packageName = info.packageName,
                            appName = label,
                            browserPackages = browserPkgs
                        )
                        val icon = runCatching { pm.getApplicationIcon(info).toScaledBitmap(88) }.getOrNull()
                        InstalledAppMeta(info.packageName, label, isScrolling, icon)
                    }
                    .toList()
            }
            installedAppsFlow.value = loaded
            loadingAppsFlow.value = false
        }
    }

    private data class InstalledAppMeta(
        val packageName: String,
        val appName: String,
        val isScrollingApp: Boolean,
        val iconBitmap: Bitmap?
    )

    private fun Drawable.toScaledBitmap(sizePx: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null) {
            return Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bmp
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                FocusShieldViewModel(app)
            }
        }
    }
}
