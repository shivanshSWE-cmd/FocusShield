package com.shivansh.focusshield.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.PreferencesManager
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
            onReturnToFocusShield = {
                overlayManager.hide()
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                )
            },
            onOpenAllowedApp = {
                serviceScope.launch {
                    val pkg = app.container.lockEngine.getSnapshot().allowedSingleAppPackage
                    if (pkg.isNotBlank()) {
                        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                        if (launchIntent != null) {
                            overlayManager.showCornerPill()
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(launchIntent)
                        } else {
                            Toast.makeText(this@FocusLockForegroundService, "App unavailable", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onEmergencyUnlock = {
                performEmergencyUnlock()
            },
            onRecallMastered = {
                serviceScope.launch {
                    app.container.preferencesManager.addFocusXpAndStreak(
                        xpDelta = 5,
                        healthDelta = 2,
                        countsForStreak = false
                    )
                }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESUME_OR_CHECK
        val app = applicationContext as FocusShieldApp

        if (tickerJob?.isActive != true &&
            (action == ACTION_START_LOCK || action == ACTION_RESUME_OR_CHECK || action == ACTION_SHOW_FULL_OVERLAY)
        ) {
            startForegroundWithNotification("12:00", "Sanctuary active.")
        }

        when (action) {
            ACTION_START_LOCK -> {
                val source = intent?.getStringExtra(EXTRA_TRIGGER_SOURCE) ?: "MANUAL"
                val durationSec = intent?.getIntExtra(EXTRA_DURATION_SEC, PreferencesManager.LOCK_DURATION_SEC)
                    ?: PreferencesManager.LOCK_DURATION_SEC
                val sessionMode = intent?.getStringExtra(EXTRA_SESSION_MODE)
                    ?: FocusSessionEntity.MODE_LOCK_12M
                val beastMode = intent?.getBooleanExtra(EXTRA_BEAST_MODE, false) ?: false
                val taskId = intent?.getLongExtra(EXTRA_TASK_ID, 0L) ?: 0L
                val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE)
                val showOverlay = intent?.getBooleanExtra(EXTRA_SHOW_OVERLAY, false) ?: false

                serviceScope.launch {
                    app.container.lockEngine.startLock(
                        triggerSource = source,
                        durationSec = durationSec.coerceIn(60, 180 * 60),
                        sessionMode = sessionMode,
                        beastMode = beastMode,
                        explicitTaskId = taskId.takeIf { it > 0L },
                        explicitTaskTitle = taskTitle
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
                        app.container.lockEngine.completeActiveLockIfExpired()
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
                        app.container.lockEngine.completeActiveLockIfExpired()
                        stopServiceCleanly()
                    }
                }
            }

            ACTION_COLLAPSE_TO_PILL -> {
                serviceScope.launch {
                    val snapshot = app.container.lockEngine.getSnapshot()
                    if (snapshot.isLockActive()) {
                        syncOverlay(snapshot)
                        overlayManager.showCornerPill()
                    }
                }
            }

            ACTION_HIDE_FOR_CALL,
            ACTION_HIDE_OVERLAY -> {
                overlayManager.hide()
            }

            ACTION_EMERGENCY_UNLOCK -> {
                performEmergencyUnlock()
            }
        }

        return START_STICKY
    }

    private fun startCountdownLoop(snapshot: FocusShieldPreferences, showOverlayNow: Boolean) {
        serviceScope.launch {
            syncOverlay(snapshot)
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
        tickerJob = serviceScope.launch {
            while (isActive) {
                val latest = app.container.lockEngine.getSnapshot()
                val remaining = latest.remainingMillis()
                if (remaining <= 0L) {
                    app.container.lockEngine.completeActiveLockIfExpired()
                    overlayManager.hide()
                    stopServiceCleanly()
                    break
                }

                syncOverlay(latest)
                val notif = NotificationHelper.buildLockCountdownNotification(
                    context = this@FocusLockForegroundService,
                    remainingText = formatMillis(remaining),
                    activeTaskTitle = latest.activeTaskTitle
                )
                getSystemService(NotificationManager::class.java)
                    ?.notify(NotificationHelper.LOCK_NOTIFICATION_ID, notif)
                delay(1000L)
            }
        }
    }

    private suspend fun syncOverlay(prefs: FocusShieldPreferences) {
        val app = applicationContext as FocusShieldApp
        val questions = app.container.database.importantQuestionDao().getChallengeQuestions(6)
        val stage = when {
            prefs.focusXpTotal >= 1400 -> 4
            prefs.focusXpTotal >= 700 -> 3
            prefs.focusXpTotal >= 300 -> 2
            prefs.focusXpTotal >= 100 || prefs.streakDays >= 1 -> 1
            else -> 0
        }
        overlayManager.updateState(
            remainingMillis = prefs.remainingMillis(),
            plannedDurationSec = prefs.plannedDurationSec,
            activeTaskTitle = prefs.activeTaskTitle,
            triggerSource = prefs.activeTriggerSource,
            beastMode = prefs.activeBeastMode,
            treeHealth = prefs.treeHealth,
            streakDays = prefs.streakDays,
            focusXpTotal = prefs.focusXpTotal,
            growthStage = stage,
            allowedAppName = prefs.allowedSingleAppName,
            requireQuestionsUnlock = prefs.requireQuestionsToUnlockEarly,
            challengeQuestions = questions
        )
    }

    private fun performEmergencyUnlock() {
        val app = applicationContext as FocusShieldApp
        serviceScope.launch {
            val snapshot = app.container.lockEngine.getSnapshot()
            if (snapshot.activeBeastMode) {
                Toast.makeText(
                    this@FocusLockForegroundService,
                    "Beast Mode active — hold until 00:00",
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            app.container.lockEngine.abortActiveLockEarly()
            overlayManager.hide()
            stopServiceCleanly()
        }
    }

    private fun startForegroundWithNotification(remainingText: String, title: String) {
        val notification = NotificationHelper.buildLockCountdownNotification(this, remainingText, title)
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
        private const val ACTION_START_LOCK = "com.shivansh.focusshield.ACTION_START_LOCK"
        private const val ACTION_RESUME_OR_CHECK = "com.shivansh.focusshield.ACTION_RESUME_OR_CHECK"
        private const val ACTION_SHOW_FULL_OVERLAY = "com.shivansh.focusshield.ACTION_SHOW_FULL_OVERLAY"
        private const val ACTION_COLLAPSE_TO_PILL = "com.shivansh.focusshield.ACTION_COLLAPSE_TO_PILL"
        private const val ACTION_HIDE_FOR_CALL = "com.shivansh.focusshield.ACTION_HIDE_FOR_CALL"
        private const val ACTION_HIDE_OVERLAY = "com.shivansh.focusshield.ACTION_HIDE_OVERLAY"
        private const val ACTION_EMERGENCY_UNLOCK = "com.shivansh.focusshield.ACTION_EMERGENCY_UNLOCK"

        private const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
        private const val EXTRA_DURATION_SEC = "extra_duration_sec"
        private const val EXTRA_SESSION_MODE = "extra_session_mode"
        private const val EXTRA_BEAST_MODE = "extra_beast_mode"
        private const val EXTRA_TASK_ID = "extra_task_id"
        private const val EXTRA_TASK_TITLE = "extra_task_title"
        private const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"

        fun startLock(
            context: Context,
            triggerSource: String,
            durationSec: Int = PreferencesManager.LOCK_DURATION_SEC,
            sessionMode: String = FocusSessionEntity.MODE_LOCK_12M,
            beastMode: Boolean = false,
            explicitTaskId: Long? = null,
            explicitTaskTitle: String? = null,
            showOverlayImmediately: Boolean = false
        ) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_START_LOCK
                putExtra(EXTRA_TRIGGER_SOURCE, triggerSource)
                putExtra(EXTRA_DURATION_SEC, durationSec)
                putExtra(EXTRA_SESSION_MODE, sessionMode)
                putExtra(EXTRA_BEAST_MODE, beastMode)
                if (explicitTaskId != null) putExtra(EXTRA_TASK_ID, explicitTaskId)
                putExtra(EXTRA_TASK_TITLE, explicitTaskTitle)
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

        fun hideOverlayForCall(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_HIDE_FOR_CALL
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

        fun emergencyUnlock(context: Context) {
            context.startService(
                Intent(context, FocusLockForegroundService::class.java).apply {
                    action = ACTION_EMERGENCY_UNLOCK
                }
            )
        }

        fun formatMillis(millis: Long): String {
            val sec = (millis / 1000L).coerceAtLeast(0L)
            val m = sec / 60L
            val s = sec % 60L
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
