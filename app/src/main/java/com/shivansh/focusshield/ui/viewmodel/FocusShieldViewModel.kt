package com.shivansh.focusshield.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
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
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.DistractionLogEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.StudyTaskEntity
import com.shivansh.focusshield.domain.BackupSerializer
import com.shivansh.focusshield.domain.PenaltyCalculator
import com.shivansh.focusshield.domain.ScrollingAppClassifier
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.service.ScrollGuardAccessibilityService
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class FocusTabUiState(
    val isLockActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val lockProgress: Float = 0f,
    val activeMode: String = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
    val selectedMode: String = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
    val selectedTaskId: Long = 0L,
    val activeTaskTitle: String = "",
    val pendingTasks: List<StudyTaskEntity> = emptyList(),
    val todayCompletedSessions: Int = 0,
    val todayFocusedMinutes: Int = 0,
    val hasRecentBrokenBranch: Boolean = false,
    val penaltyMultiplier: Int = 1,
    val examName: String = "Semester Exams",
    val examDaysRemaining: Long = 0L,
    val examHoursRemaining: Long = 0L,
    val scaledDailyTargetMinutes: Int = 240,
    val isShieldHealthy: Boolean = false
)

data class TasksTabUiState(
    val allTasks: List<StudyTaskEntity> = emptyList(),
    val dueRevisions: List<StudyTaskEntity> = emptyList(),
    val selectedSubjectFilter: String = "ALL"
)

data class FlashcardsTabUiState(
    val cards: List<FlashcardEntity> = emptyList(),
    val dueCardsCount: Int = 0,
    val selectedSubject: String = "ALL"
)

data class InstalledRuleUiItem(
    val packageName: String,
    val appName: String,
    val ruleType: String,
    val dailyQuotaMinutes: Int,
    val scrollThresholdSeconds: Int,
    val isScrollingApp: Boolean,
    val isPhoneApp: Boolean,
    val iconBitmap: Bitmap?
)

data class ShieldRulesTabUiState(
    val items: List<InstalledRuleUiItem> = emptyList(),
    val customAllowedApp: InstalledRuleUiItem? = null,
    val searchQuery: String = "",
    val globalScrollThresholdSeconds: Int = 45,
    val penaltyMultiplier: Int = 1,
    val isLoading: Boolean = true
)

data class AnalyticsTabUiState(
    val rangeDays: Int = 1, // 1 = Today, 7 = 7d, 30 = 30d
    val totalFocusMinutes: Int = 0,
    val totalBlockedAttempts: Int = 0,
    val focusScorePercent: Int = 100,
    val subjectMinutes: Map<String, Int> = emptyMap(),
    val hourlyDistractions: List<Int> = List(24) { 0 },
    val morningAlarmEnabled: Boolean = false,
    val morningAlarmHour: Int = 6,
    val morningAlarmMinute: Int = 30,
    val morningAlarmProofMode: String = FocusShieldPreferences.PROOF_MODE_FLASHCARDS
)

data class PermissionHealthState(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false
) {
    val allGranted: Boolean
        get() = accessibilityEnabled && overlayGranted && notificationsGranted && exactAlarmsGranted && batteryUnrestricted
    val readyCount: Int
        get() = listOf(accessibilityEnabled, overlayGranted, notificationsGranted, exactAlarmsGranted, batteryUnrestricted).count { it }
}

class FocusShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusShieldApp
    private val db = app.container.database
    private val lockEngine = app.container.lockEngine
    private val prefsManager = app.container.preferencesManager

    private val selectedModeFlow = MutableStateFlow(FocusSessionEntity.MODE_ANTI_SCROLL_LOCK)
    private val selectedTaskIdFlow = MutableStateFlow(0L)
    private val taskSubjectFilterFlow = MutableStateFlow("ALL")
    private val cardSubjectFilterFlow = MutableStateFlow("ALL")
    private val ruleSearchQueryFlow = MutableStateFlow("")
    private val analyticsRangeDaysFlow = MutableStateFlow(1)
    private val healthTickFlow = MutableStateFlow(0)

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppMeta>>(emptyList())
    private val installedLoadingFlow = MutableStateFlow(true)

    private val _healthState = MutableStateFlow(PermissionHealthState())
    val healthState: StateFlow<PermissionHealthState> = _healthState.asStateFlow()

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val focusState: StateFlow<FocusTabUiState> = combine(
        lockEngine.preferencesFlow,
        db.studyTaskDao().observeAllTasks(),
        db.focusSessionDao().observeAllSessions(),
        selectedModeFlow,
        selectedTaskIdFlow,
        tickerFlow,
        healthTickFlow
    ) { arr ->
        val prefs = arr[0] as FocusShieldPreferences
        @Suppress("UNCHECKED_CAST")
        val tasks = arr[1] as List<StudyTaskEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = arr[2] as List<FocusSessionEntity>
        val selectedMode = arr[3] as String
        val selectedTaskId = arr[4] as Long
        val now = arr[5] as Long

        val remaining = prefs.remainingMillis(now)
        val isActive = remaining > 0L
        val plannedMs = (prefs.plannedDurationSec * 1000f).coerceAtLeast(1f)
        val progress = if (isActive) 1f - (remaining.toFloat() / plannedMs).coerceIn(0f, 1f) else 0f

        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val todaySessions = sessions.filter { it.startTimeEpochMillis >= todayStart }
        val completedToday = todaySessions.count { it.status == FocusSessionEntity.STATUS_COMPLETED }
        val focusedMinToday = todaySessions.sumOf { it.actualDurationSec } / 60
        val brokenRecently = todaySessions.firstOrNull()?.status == FocusSessionEntity.STATUS_BROKEN_EARLY

        val examDiffMs = (prefs.examDateEpochMillis - now).coerceAtLeast(0L)
        val examDays = TimeUnit.MILLISECONDS.toDays(examDiffMs)
        val examHours = TimeUnit.MILLISECONDS.toHours(examDiffMs) % 24L
        val scaledTarget = when {
            prefs.examDateEpochMillis <= 0L -> prefs.dailyTargetMinutes
            examDays <= 3L -> (prefs.dailyTargetMinutes * 1.5f).toInt()
            examDays <= 10L -> (prefs.dailyTargetMinutes * 1.25f).toInt()
            else -> prefs.dailyTargetMinutes
        }

        FocusTabUiState(
            isLockActive = isActive,
            remainingMillis = remaining,
            lockProgress = progress,
            activeMode = prefs.activeMode,
            selectedMode = selectedMode,
            selectedTaskId = selectedTaskId,
            activeTaskTitle = prefs.activeTaskTitle,
            pendingTasks = tasks.filter { !it.isCompleted },
            todayCompletedSessions = completedToday,
            todayFocusedMinutes = focusedMinToday,
            hasRecentBrokenBranch = brokenRecently,
            penaltyMultiplier = PenaltyCalculator.effectiveMultiplier(
                prefs.currentDayPenaltyMultiplier,
                prefs.penaltyDayKey
            ),
            examName = prefs.examName,
            examDaysRemaining = examDays,
            examHoursRemaining = examHours,
            scaledDailyTargetMinutes = scaledTarget,
            isShieldHealthy = ScrollGuardAccessibilityService.isServiceEnabled(app) && Settings.canDrawOverlays(app)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), FocusTabUiState())

    val tasksState: StateFlow<TasksTabUiState> = combine(
        db.studyTaskDao().observeAllTasks(),
        db.studyTaskDao().observeDueRevisions(System.currentTimeMillis()),
        taskSubjectFilterFlow
    ) { tasks, dueRevisions, filter ->
        val filtered = if (filter == "ALL") tasks else tasks.filter { it.subjectTag.equals(filter, true) }
        TasksTabUiState(
            allTasks = filtered,
            dueRevisions = dueRevisions,
            selectedSubjectFilter = filter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TasksTabUiState())

    val flashcardsState: StateFlow<FlashcardsTabUiState> = combine(
        db.flashcardDao().observeAllFlashcards(),
        cardSubjectFilterFlow
    ) { cards, filter ->
        val now = System.currentTimeMillis()
        val filtered = if (filter == "ALL") cards else cards.filter { it.subjectTag.equals(filter, true) }
        FlashcardsTabUiState(
            cards = filtered,
            dueCardsCount = cards.count { it.dueEpochMillis <= now },
            selectedSubject = filter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), FlashcardsTabUiState())

    val shieldRulesState: StateFlow<ShieldRulesTabUiState> = combine(
        installedAppsFlow,
        db.appRuleDao().observeAllRules(),
        lockEngine.preferencesFlow,
        ruleSearchQueryFlow,
        installedLoadingFlow
    ) { installed, rules, prefs, query, loading ->
        val rulesMap = rules.associateBy { it.packageName }
        val allUiItems = installed.map { meta ->
            val rule = rulesMap[meta.packageName]
            val isScrolling = ScrollingAppClassifier.isDisallowedScrollingApp(meta.packageName, meta.appName)
            val isPhone = ScrollingAppClassifier.isPhoneOrCallPackage(meta.packageName)
            InstalledRuleUiItem(
                packageName = meta.packageName,
                appName = meta.appName,
                ruleType = rule?.ruleType ?: AppRuleEntity.RULE_ALLOW,
                dailyQuotaMinutes = rule?.dailyQuotaMinutes ?: 0,
                scrollThresholdSeconds = rule?.scrollThresholdSeconds ?: prefs.globalScrollThresholdSeconds,
                isScrollingApp = isScrolling,
                isPhoneApp = isPhone,
                iconBitmap = meta.iconBitmap
            )
        }
        val activeCustomAllowed = allUiItems.firstOrNull {
            it.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL && !it.isScrollingApp && !it.isPhoneApp
        }
        val merged = allUiItems
            .filter {
                !it.isPhoneApp &&
                    (query.isBlank() ||
                        it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true))
            }
            .sortedWith(
                compareByDescending<InstalledRuleUiItem> { it.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL }
                    .thenByDescending { it.ruleType != AppRuleEntity.RULE_ALLOW }
                    .thenBy { it.appName.lowercase() }
            )

        ShieldRulesTabUiState(
            items = merged,
            customAllowedApp = activeCustomAllowed,
            searchQuery = query,
            globalScrollThresholdSeconds = prefs.globalScrollThresholdSeconds,
            penaltyMultiplier = PenaltyCalculator.effectiveMultiplier(
                prefs.currentDayPenaltyMultiplier,
                prefs.penaltyDayKey
            ),
            isLoading = loading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ShieldRulesTabUiState())

    val analyticsState: StateFlow<AnalyticsTabUiState> = combine(
        db.focusSessionDao().observeAllSessions(),
        db.distractionLogDao().observeRecentLogs(),
        lockEngine.preferencesFlow,
        analyticsRangeDaysFlow
    ) { sessions, logs, prefs, rangeDays ->
        val sinceMillis = if (rangeDays == 1) {
            LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } else {
            System.currentTimeMillis() - TimeUnit.DAYS.toMillis(rangeDays.toLong())
        }

        val filteredSessions = sessions.filter { it.startTimeEpochMillis >= sinceMillis }
        val filteredLogs = logs.filter { it.timestampEpochMillis >= sinceMillis }

        val focusMin = filteredSessions.sumOf { it.actualDurationSec } / 60
        val blockedCount = filteredLogs.size
        val distractionPenaltyMin = filteredLogs.sumOf { it.penaltyAppliedMinutes.coerceAtLeast(1) }
        val denominator = (focusMin + distractionPenaltyMin * 2).coerceAtLeast(1)
        val focusScore = if (focusMin == 0 && blockedCount == 0) 100 else ((focusMin * 100f) / denominator).toInt().coerceIn(0, 100)

        val bySubject = mutableMapOf<String, Int>()
        filteredSessions.forEach { s ->
            val min = (s.actualDurationSec / 60).coerceAtLeast(if (s.status == FocusSessionEntity.STATUS_COMPLETED) 1 else 0)
            if (min > 0) {
                bySubject[s.subjectTag] = (bySubject[s.subjectTag] ?: 0) + min
            }
        }

        val hourly = IntArray(24)
        filteredLogs.forEach { log ->
            val hour = Instant.ofEpochMilli(log.timestampEpochMillis)
                .atZone(ZoneId.systemDefault())
                .hour
            if (hour in 0..23) hourly[hour]++
        }

        AnalyticsTabUiState(
            rangeDays = rangeDays,
            totalFocusMinutes = focusMin,
            totalBlockedAttempts = blockedCount,
            focusScorePercent = focusScore,
            subjectMinutes = bySubject,
            hourlyDistractions = hourly.toList(),
            morningAlarmEnabled = prefs.morningAlarmEnabled,
            morningAlarmHour = prefs.morningAlarmHour,
            morningAlarmMinute = prefs.morningAlarmMinute,
            morningAlarmProofMode = prefs.morningAlarmProofMode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AnalyticsTabUiState())

    init {
        refreshPermissions()
        loadInstalledApps()
        viewModelScope.launch {
            lockEngine.reconcileDailyTasksAndAlarms()
        }
    }

    fun refreshPermissions() {
        val powerManager = app.getSystemService(PowerManager::class.java)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

        _healthState.value = PermissionHealthState(
            accessibilityEnabled = ScrollGuardAccessibilityService.isServiceEnabled(app),
            overlayGranted = Settings.canDrawOverlays(app),
            notificationsGranted = notifGranted,
            exactAlarmsGranted = app.container.alarmScheduler.canScheduleExactAlarms(),
            batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(app.packageName) == true
        )
        healthTickFlow.value += 1
    }

    fun markOnboardingReviewed() {
        viewModelScope.launch { prefsManager.setOnboardingDismissed(true) }
    }

    fun selectFocusMode(mode: String) {
        selectedModeFlow.value = mode
    }

    fun selectActiveTask(taskId: Long) {
        selectedTaskIdFlow.value = taskId
    }

    fun startSelectedSession() {
        val state = focusState.value
        val mode = state.selectedMode
        val durationMin = when (mode) {
            FocusSessionEntity.MODE_POMODORO_25_5 -> 25
            FocusSessionEntity.MODE_DEEP_FLOW_50_10 -> 50
            FocusSessionEntity.MODE_EXAM_COUNTDOWN_SPRINT -> 45
            else -> 12
        }
        val task = state.pendingTasks.firstOrNull { it.id == state.selectedTaskId }
            ?: state.pendingTasks.firstOrNull()

        FocusLockForegroundService.startSession(
            context = app,
            mode = mode,
            durationMinutes = durationMin,
            triggerSource = "MANUAL",
            explicitTaskId = task?.id,
            explicitTaskTitle = task?.title,
            explicitSubjectTag = task?.subjectTag,
            showOverlayImmediately = false
        )
    }

    // Tasks CRUD & Spaced Repetition
    fun setTaskSubjectFilter(tag: String) {
        taskSubjectFilterFlow.value = tag
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch { lockEngine.toggleTaskCompletion(task) }
    }

    fun saveTask(
        existingId: Long,
        title: String,
        subjectTag: String,
        priority: Int,
        estimatedPomodoros: Int,
        recurrenceRule: String,
        hour: Int,
        minute: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val existing = if (existingId > 0L) db.studyTaskDao().getTaskById(existingId) else null
            val scheduledMillis = LocalDate.now()
                .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val entity = StudyTaskEntity(
                id = existingId,
                title = title.trim(),
                subjectTag = subjectTag.trim().ifBlank { "Study" },
                priority = priority,
                estimatedPomodoros = estimatedPomodoros.coerceIn(1, 12),
                completedPomodoros = existing?.completedPomodoros ?: 0,
                scheduledTimeEpochMillis = scheduledMillis,
                recurrenceRule = recurrenceRule,
                customDaysMask = existing?.customDaysMask ?: 0,
                isCompleted = existing?.isCompleted ?: false,
                completedAtEpochMillis = existing?.completedAtEpochMillis,
                spacedRepetitionStage = existing?.spacedRepetitionStage ?: 0,
                nextReviewEpochMillis = existing?.nextReviewEpochMillis
            )
            lockEngine.saveTask(entity)
        }
    }

    fun deleteTask(task: StudyTaskEntity) {
        viewModelScope.launch { lockEngine.deleteTask(task) }
    }

    // Flashcards CRUD & Bulk Import & SM-2
    fun setCardSubjectFilter(tag: String) {
        cardSubjectFilterFlow.value = tag
    }

    fun createFlashcard(
        subjectTag: String,
        question: String,
        answer: String,
        distractor1: String,
        distractor2: String,
        distractor3: String
    ) {
        if (question.isBlank() || answer.isBlank()) return
        viewModelScope.launch {
            db.flashcardDao().insertFlashcard(
                FlashcardEntity(
                    subjectTag = subjectTag.trim().ifBlank { "General" },
                    question = question.trim(),
                    answer = answer.trim(),
                    distractor1 = distractor1.trim().ifBlank { "Incorrect option A" },
                    distractor2 = distractor2.trim().ifBlank { "Incorrect option B" },
                    distractor3 = distractor3.trim().ifBlank { "None of the above" }
                )
            )
        }
    }

    fun importBulkFlashcards(subjectTag: String, rawText: String): Int {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val cards = mutableListOf<FlashcardEntity>()
        val tag = subjectTag.trim().ifBlank { "General" }
        lines.forEach { line ->
            val parts = when {
                "|" in line -> line.split("|").map { it.trim() }
                "\t" in line -> line.split("\t").map { it.trim() }
                "::" in line -> line.split("::").map { it.trim() }
                else -> emptyList()
            }
            if (parts.size >= 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                cards.add(
                    FlashcardEntity(
                        subjectTag = tag,
                        question = parts[0],
                        answer = parts[1],
                        distractor1 = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Not specified",
                        distractor2 = parts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "Reverse relation",
                        distractor3 = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "None of the above"
                    )
                )
            }
        }
        if (cards.isNotEmpty()) {
            viewModelScope.launch { db.flashcardDao().insertFlashcards(cards) }
        }
        return cards.size
    }

    fun reviewFlashcard(card: FlashcardEntity, recalledCorrectly: Boolean) {
        viewModelScope.launch {
            val updated = app.container.spacedRepetition.applySm2Review(card, recalledCorrectly)
            db.flashcardDao().updateFlashcard(updated)
        }
    }

    fun deleteFlashcard(card: FlashcardEntity) {
        viewModelScope.launch { db.flashcardDao().deleteFlashcard(card) }
    }

    // Shield Rules
    fun updateRuleSearch(query: String) {
        ruleSearchQueryFlow.value = query
    }

    fun setAppRule(packageName: String, appName: String, ruleType: String, scrollThresholdSec: Int): Boolean {
        if (ScrollingAppClassifier.isPhoneOrCallPackage(packageName)) {
            return false
        }
        if (ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL &&
            ScrollingAppClassifier.isDisallowedScrollingApp(packageName, appName)
        ) {
            return false
        }
        viewModelScope.launch {
            val existing = db.appRuleDao().getRule(packageName)
            if (ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL) {
                db.appRuleDao().clearOtherWhitelistedApps(packageName)
            }
            db.appRuleDao().upsertRule(
                AppRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    ruleType = ruleType,
                    dailyQuotaMinutes = existing?.dailyQuotaMinutes ?: 0,
                    usedTodayMinutes = existing?.usedTodayMinutes ?: 0,
                    scrollThresholdSeconds = scrollThresholdSec
                )
            )
        }
        return true
    }

    fun clearCustomAllowedApp(packageName: String) {
        viewModelScope.launch {
            val existing = db.appRuleDao().getRule(packageName) ?: return@launch
            db.appRuleDao().upsertRule(existing.copy(ruleType = AppRuleEntity.RULE_ALLOW))
        }
    }

    fun setGlobalScrollThreshold(seconds: Int) {
        viewModelScope.launch {
            prefsManager.setGlobalScrollThreshold(seconds)
            db.appRuleDao().updateGlobalScrollThreshold(seconds)
        }
    }

    // Analytics, Morning Alarm & Backup
    fun setAnalyticsRangeDays(days: Int) {
        analyticsRangeDaysFlow.value = days
    }

    fun updateExamSprint(name: String, daysFromNow: Int, dailyTargetMin: Int) {
        viewModelScope.launch {
            val dateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(daysFromNow.coerceAtLeast(1).toLong())
            prefsManager.setExamSprint(name.ifBlank { "Exams" }, dateMillis, dailyTargetMin)
        }
    }

    fun updateMorningAlarm(enabled: Boolean, hour: Int, minute: Int, proofMode: String) {
        viewModelScope.launch {
            prefsManager.setMorningAlarm(enabled, hour, minute, proofMode)
            if (enabled) {
                app.container.alarmScheduler.scheduleMorningProofAlarm(hour, minute)
            } else {
                app.container.alarmScheduler.cancelMorningProofAlarm()
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        BackupSerializer.exportJson(db)
    }

    suspend fun exportSessionsCsv(): String = withContext(Dispatchers.IO) {
        BackupSerializer.exportSessionsCsv(db)
    }

    suspend fun importBackupJson(json: String): Int = withContext(Dispatchers.IO) {
        BackupSerializer.importJson(db, json)
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            installedLoadingFlow.value = true
            val list = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val launcherPkgs = pm.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                    PackageManager.MATCH_ALL
                ).mapNotNull { it.activityInfo?.packageName }.toSet()

                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .asSequence()
                    .filter { it.packageName != app.packageName && it.packageName in launcherPkgs }
                    .distinctBy { it.packageName }
                    .map { info ->
                        val label = pm.getApplicationLabel(info).toString()
                        val icon = runCatching { pm.getApplicationIcon(info).toScaledBitmap(88) }.getOrNull()
                        InstalledAppMeta(info.packageName, label, icon)
                    }
                    .toList()
            }
            installedAppsFlow.value = list
            installedLoadingFlow.value = false
        }
    }

    private data class InstalledAppMeta(
        val packageName: String,
        val appName: String,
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
