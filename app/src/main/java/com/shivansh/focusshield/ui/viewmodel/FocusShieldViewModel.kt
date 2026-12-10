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
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.ImportantQuestionEntity
import com.shivansh.focusshield.data.local.MonitoredAppEntity
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.CallAndAppWhitelistPolicy
import com.shivansh.focusshield.domain.DailyUsageSummary
import com.shivansh.focusshield.domain.DayVerdict
import com.shivansh.focusshield.domain.PlantGrowthStatus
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
    val remainingMillis: Long = 0L,
    val lockProgress: Float = 0f,
    val sproutMood: SproutMood = SproutMood.IDLE,
    val plantGrowth: PlantGrowthStatus = PlantGrowthStatus(0, "Tiny Seedling", 0, 0),
    val reelsTodayCount: Int = 0,
    val tasks: List<StudyTaskEntity> = emptyList(),
    val allowedSingleAppName: String = "",
    val isShieldHealthy: Boolean = false
)

data class RecallUiState(
    val questions: List<ImportantQuestionEntity> = emptyList(),
    val categoryFilter: String = "ALL",
    val starredOnly: Boolean = false
)

data class DayReportUiState(
    val verdict: DayVerdict = DayVerdict("Quiet Day", "Start a calm 12m lock to grow Sprout.", "Resting Calmly", 0, 0, 0),
    val plantGrowth: PlantGrowthStatus = PlantGrowthStatus(0, "Tiny Seedling", 0, 0),
    val usageSummary: DailyUsageSummary = DailyUsageSummary(false, 0, 0, emptyList()),
    val recentSessions: List<FocusSessionEntity> = emptyList(),
    val sproutMood: SproutMood = SproutMood.IDLE
)

data class InstalledAppChoice(
    val packageName: String,
    val appName: String,
    val isScrollingApp: Boolean,
    val isSelectedSingleApp: Boolean,
    val isMonitoredForScrolling: Boolean,
    val iconBitmap: Bitmap?
)

data class ShieldSetupUiState(
    val apps: List<InstalledAppChoice> = emptyList(),
    val searchQuery: String = "",
    val allowedSingleAppPackage: String = "",
    val allowedSingleAppName: String = "",
    val requireQuestionsToUnlockEarly: Boolean = true,
    val isLoadingApps: Boolean = true
)

data class PermissionHealthState(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false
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

    val homeState: StateFlow<HomeUiState> = combine(
        lockEngine.preferencesFlow,
        db.studyTaskDao().observeAllTasks(),
        db.focusSessionDao().observeRecentSessions(),
        tickerFlow,
        usageRefreshTick
    ) { prefs, tasks, sessions, now, _ ->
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

        val growth = lockEngine.computePlantGrowth(sessions)

        HomeUiState(
            isLockActive = isActive,
            remainingMillis = remaining,
            lockProgress = progress,
            sproutMood = mood,
            plantGrowth = growth,
            reelsTodayCount = prefs.effectiveReelsToday(),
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
        lockEngine.preferencesFlow,
        setupSearchFlow,
        loadingAppsFlow
    ) { installed, monitoredList, prefs, query, loading ->
        val monitoredSet = monitoredList.filter { it.isMonitored }.map { it.packageName }.toSet()
        val choices = installed
            .filter {
                query.isBlank() ||
                    it.appName.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
            .map { meta ->
                InstalledAppChoice(
                    packageName = meta.packageName,
                    appName = meta.appName,
                    isScrollingApp = meta.isScrollingApp,
                    isSelectedSingleApp = meta.packageName == prefs.allowedSingleAppPackage,
                    isMonitoredForScrolling = meta.packageName in monitoredSet,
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
            batteryUnrestricted = powerMgr?.isIgnoringBatteryOptimizations(app.packageName) == true
        )
        usageRefreshTick.value += 1
        refreshDayReport()
    }

    fun refreshDayReport() {
        viewModelScope.launch(Dispatchers.IO) {
            val monitored = db.monitoredAppDao().getMonitoredApps().map { it.packageName }.toSet()
            val usage = UsageStatsTracker.collectTodayUsage(app, monitored)
            val verdict = lockEngine.computeTodayVerdict(usage.totalScrollingMinutes)
            val sessions = db.focusSessionDao().getSessionsSince(
                System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
            )
            val growth = lockEngine.computePlantGrowth(sessions)
            val prefs = lockEngine.getSnapshot()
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
                recentSessions = sessions,
                sproutMood = mood
            )
        }
    }

    fun markOnboardingReviewed() {
        viewModelScope.launch { prefsManager.setOnboardingDismissed(true) }
    }

    fun start12MinLock(task: StudyTaskEntity? = null) {
        FocusLockForegroundService.startLock(
            context = app,
            triggerSource = "MANUAL",
            explicitTaskId = task?.id,
            explicitTaskTitle = task?.let { "${it.category}: ${it.title}" },
            showOverlayImmediately = false
        )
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

    // Important Questions Vault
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

    fun markQuestionReviewed(item: ImportantQuestionEntity) {
        viewModelScope.launch {
            db.importantQuestionDao().updateQuestion(
                item.copy(
                    timesReviewed = item.timesReviewed + 1,
                    lastReviewedEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteQuestion(item: ImportantQuestionEntity) {
        viewModelScope.launch { db.importantQuestionDao().deleteQuestion(item) }
    }

    // Shield Setup: Strictly 1 Allowed Non-Scrolling App + Monitored Scrolling Apps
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
            db.monitoredAppDao().upsertApp(
                MonitoredAppEntity(
                    packageName = choice.packageName,
                    appName = choice.appName,
                    isMonitored = monitored
                )
            )
        }
    }

    fun setRequireQuestionsUnlock(required: Boolean) {
        viewModelScope.launch { prefsManager.setRequireQuestionsToUnlockEarly(required) }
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
