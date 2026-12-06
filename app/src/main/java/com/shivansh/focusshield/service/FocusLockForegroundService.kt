package com.shivansh.focusshield.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.domain.PenaltyCalculator
import com.shivansh.focusshield.domain.ScrollingAppClassifier
import com.shivansh.focusshield.ui.screens.LockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

class FocusLockForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private lateinit var overlayManager: OverlayWindowManager

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        val app = applicationContext as FocusShieldApp

        overlayManager = OverlayWindowManager(
            context = this,
            onReturnToStudy = {
                overlayManager.hide()
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                )
            },
            onLaunchStudyTool = {
                overlayManager.showFloatingPill()
            },
            onEmergencyAbort = {
                performEmergencyAbort()
            },
            onGrantIntentPass = { packageName, purpose ->
                serviceScope.launch {
                    val expiresAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5)
                    app.container.preferencesManager.grantTempPass(packageName, purpose, expiresAt)
                    app.container.alarmScheduler.scheduleIntentPassExpiryLock(packageName, expiresAt)
                    val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launchIntent)
                    }
                    if (!app.container.lockEngine.getSnapshot().isLockActive()) {
                        stopServiceCleanly()
                    }
                }
            },
            onCancelIntentGate = {
                startActivity(
                    Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                )
                serviceScope.launch {
                    if (!app.container.lockEngine.getSnapshot().isLockActive()) {
                        stopServiceCleanly()
                    }
                }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESUME_OR_CHECK
        val app = applicationContext as FocusShieldApp

        if (tickerJob?.isActive != true &&
            (action == ACTION_START_SESSION ||
                action == ACTION_RESUME_OR_CHECK ||
                action == ACTION_SHOW_FULL_OVERLAY ||
                action == ACTION_SHOW_INTENT_GATE)
        ) {
            startForegroundWithNotification("12:00", "FocusShield Active", "Focus Lock")
        }

        when (action) {
            ACTION_START_SESSION -> {
                val mode = intent?.getStringExtra(EXTRA_MODE) ?: FocusSessionEntity.MODE_ANTI_SCROLL_LOCK
                val minutes = intent?.getIntExtra(EXTRA_DURATION_MIN, 12) ?: 12
                val source = intent?.getStringExtra(EXTRA_TRIGGER_SOURCE) ?: "MANUAL"
                val taskId = intent?.getLongExtra(EXTRA_TASK_ID, 0L) ?: 0L
                val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE)
                val subjectTag = intent?.getStringExtra(EXTRA_SUBJECT_TAG)
                val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)
                val showOverlay = intent?.getBooleanExtra(EXTRA_SHOW_OVERLAY, false) ?: false

                serviceScope.launch {
                    app.container.lockEngine.startSession(
                        mode = mode,
                        durationMinutes = minutes,
                        triggerSource = source,
                        explicitTaskId = taskId.takeIf { it > 0L },
                        explicitTaskTitle = taskTitle,
                        explicitSubjectTag = subjectTag,
                        targetAppPackage = targetPkg
                    )
                    val snapshot = app.container.lockEngine.getSnapshot()
                    startCountdownLoop(snapshot, showOverlayNow = showOverlay)
                }
            }

            ACTION_RESUME_OR_CHECK -> {
                serviceScope.launch {
                    val snapshot = app.container.lockEngine.getSnapshot()
                    if (snapshot.isLockActive()) {
                        startCountdownLoop(snapshot, showOverlayNow = false)
                    } else {
                        app.container.lockEngine.completeActiveSessionIfExpired()
                        stopServiceCleanly()
                    }
                }
            }

            ACTION_SHOW_FULL_OVERLAY -> {
                serviceScope.launch {
                    val snapshot = app.container.lockEngine.getSnapshot()
                    if (snapshot.isLockActive()) {
                        startCountdownLoop(snapshot, showOverlayNow = true)
                    } else {
                        app.container.lockEngine.completeActiveSessionIfExpired()
                        stopServiceCleanly()
                    }
                }
            }

            ACTION_COLLAPSE_TO_PILL -> {
                serviceScope.launch {
                    val snapshot = app.container.lockEngine.getSnapshot()
                    if (snapshot.isLockActive()) {
                        syncOverlayData(snapshot)
                        overlayManager.showFloatingPill()
                    }
                }
            }

            ACTION_RESTORE_IF_PILL -> {
                if (overlayManager.currentMode == OverlayWindowManager.OverlayMode.PILL) {
                    serviceScope.launch {
                        val snapshot = app.container.lockEngine.getSnapshot()
                        if (snapshot.isLockActive()) {
                            syncOverlayData(snapshot)
                            overlayManager.showFullLock()
                        }
                    }
                }
            }

            ACTION_HIDE_OVERLAY -> {
                overlayManager.hide()
            }

            ACTION_SHOW_INTENT_GATE -> {
                val pkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
                val appName = intent?.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { pkg }
                if (pkg.isNotBlank()) {
                    overlayManager.showIntentGate(pkg, appName)
                }
            }

            ACTION_EMERGENCY_ABORT -> {
                performEmergencyAbort()
            }
        }

        return START_STICKY
    }

    private fun startCountdownLoop(snapshot: FocusShieldPreferences, showOverlayNow: Boolean) {
        serviceScope.launch {
            syncOverlayData(snapshot)
            if (showOverlayNow) {
                if (!overlayManager.showFullLock()) {
                    startActivity(
                        Intent(this@FocusLockForegroundService, LockOverlayActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                    )
                }
            }
        }

        if (tickerJob?.isActive == true) return

        val app = applicationContext as FocusShieldApp
        var lastSurfaceSyncSec = 0L
        tickerJob = serviceScope.launch {
            while (isActive) {
                val latest = app.container.lockEngine.getSnapshot()
                val remaining = latest.remainingMillis()
                if (remaining <= 0L) {
                    app.container.lockEngine.completeActiveSessionIfExpired()
                    overlayManager.hide()
                    stopServiceCleanly()
                    break
                }

                syncOverlayData(latest)
                val formatted = formatMillis(remaining)
                val modeLabel = modeDisplayName(latest.activeMode)
                val notification = NotificationHelper.buildLockCountdownNotification(
                    context = this@FocusLockForegroundService,
                    remainingText = formatted,
                    activeTaskTitle = latest.activeTaskTitle,
                    modeLabel = modeLabel
                )
                getSystemService(NotificationManager::class.java)
                    ?.notify(NotificationHelper.LOCK_NOTIFICATION_ID, notification)

                val sec = remaining / 1000L
                if (kotlin.math.abs(lastSurfaceSyncSec - sec) >= 10L) {
                    lastSurfaceSyncSec = sec
                    app.container.lockEngine.notifySystemSurfaces()
                }
                delay(1000L)
            }
        }
    }

    private suspend fun syncOverlayData(prefs: FocusShieldPreferences) {
        val app = applicationContext as FocusShieldApp
        val tools = app.container.database.appRuleDao().getAllRules()
            .filter {
                it.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL &&
                    !ScrollingAppClassifier.isDisallowedScrollingApp(it.packageName, it.appName) &&
                    !ScrollingAppClassifier.isPhoneOrCallPackage(it.packageName)
            }
            .take(1)
        val cards = app.container.database.flashcardDao().getDueFlashcards(System.currentTimeMillis(), 10)
            .ifEmpty { app.container.database.flashcardDao().getRandomFlashcards(6) }
        val multiplier = PenaltyCalculator.effectiveMultiplier(
            prefs.currentDayPenaltyMultiplier,
            prefs.penaltyDayKey
        )

        overlayManager.updateLockData(
            remainingMillis = prefs.remainingMillis(),
            plannedDurationSec = prefs.plannedDurationSec,
            activeTaskTitle = prefs.activeTaskTitle,
            triggerSource = prefs.activeTriggerSource,
            penaltyMultiplier = multiplier,
            whitelistedTools = tools,
            gateFlashcards = cards
        )
    }

    private fun performEmergencyAbort() {
        val app = applicationContext as FocusShieldApp
        serviceScope.launch {
            app.container.lockEngine.abortActiveSessionEarly()
            overlayManager.hide()
            stopServiceCleanly()
        }
    }

    private fun startForegroundWithNotification(remainingText: String, taskTitle: String, modeLabel: String) {
        val notification = NotificationHelper.buildLockCountdownNotification(
            context = this,
            remainingText = remainingText,
            activeTaskTitle = taskTitle,
            modeLabel = modeLabel
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.LOCK_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.LOCK_NOTIFICATION_ID, notification)
        }
    }

    private fun stopServiceCleanly() {
        tickerJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        overlayManager.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ACTION_START_SESSION = "com.shivansh.focusshield.ACTION_START_SESSION"
        private const val ACTION_RESUME_OR_CHECK = "com.shivansh.focusshield.ACTION_RESUME_OR_CHECK"
        private const val ACTION_SHOW_FULL_OVERLAY = "com.shivansh.focusshield.ACTION_SHOW_FULL_OVERLAY"
        private const val ACTION_COLLAPSE_TO_PILL = "com.shivansh.focusshield.ACTION_COLLAPSE_TO_PILL"
        private const val ACTION_RESTORE_IF_PILL = "com.shivansh.focusshield.ACTION_RESTORE_IF_PILL"
        private const val ACTION_HIDE_OVERLAY = "com.shivansh.focusshield.ACTION_HIDE_OVERLAY"
        private const val ACTION_SHOW_INTENT_GATE = "com.shivansh.focusshield.ACTION_SHOW_INTENT_GATE"
        private const val ACTION_EMERGENCY_ABORT = "com.shivansh.focusshield.ACTION_EMERGENCY_ABORT"

        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_DURATION_MIN = "extra_duration_min"
        private const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
        private const val EXTRA_TASK_ID = "extra_task_id"
        private const val EXTRA_TASK_TITLE = "extra_task_title"
        private const val EXTRA_SUBJECT_TAG = "extra_subject_tag"
        private const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"

        fun startSession(
            context: Context,
            mode: String,
            durationMinutes: Int,
            triggerSource: String,
            explicitTaskId: Long? = null,
            explicitTaskTitle: String? = null,
            explicitSubjectTag: String? = null,
            targetAppPackage: String? = null,
            showOverlayImmediately: Boolean = false
        ) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_START_SESSION
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_DURATION_MIN, durationMinutes)
                putExtra(EXTRA_TRIGGER_SOURCE, triggerSource)
                if (explicitTaskId != null) putExtra(EXTRA_TASK_ID, explicitTaskId)
                putExtra(EXTRA_TASK_TITLE, explicitTaskTitle)
                putExtra(EXTRA_SUBJECT_TAG, explicitSubjectTag)
                putExtra(EXTRA_TARGET_PACKAGE, targetAppPackage)
                putExtra(EXTRA_SHOW_OVERLAY, showOverlayImmediately)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumeIfActive(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_RESUME_OR_CHECK
                }
            )
        }

        fun showFullOverlay(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_SHOW_FULL_OVERLAY
                }
            )
        }

        fun collapseToPill(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_COLLAPSE_TO_PILL
                }
            )
        }

        fun restoreFullOverlayIfPill(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_RESTORE_IF_PILL
                }
            )
        }

        fun hideOverlay(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_HIDE_OVERLAY
                }
            )
        }

        fun showIntentGate(context: Context, packageName: String, appName: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_SHOW_INTENT_GATE
                    putExtra(EXTRA_TARGET_PACKAGE, packageName)
                    putExtra(EXTRA_APP_NAME, appName)
                }
            )
        }

        fun emergencyAbort(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_EMERGENCY_ABORT
                }
            )
        }

        fun formatMillis(millis: Long): String {
            val totalSec = (millis / 1000L).coerceAtLeast(0L)
            return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
        }

        fun modeDisplayName(mode: String): String = when (mode) {
            FocusSessionEntity.MODE_POMODORO_25_5 -> "Pomodoro 25m"
            FocusSessionEntity.MODE_DEEP_FLOW_50_10 -> "Deep Flow 50m"
            FocusSessionEntity.MODE_EXAM_COUNTDOWN_SPRINT -> "Exam Sprint"
            else -> "Anti-Scroll Lock"
        }
    }
}
