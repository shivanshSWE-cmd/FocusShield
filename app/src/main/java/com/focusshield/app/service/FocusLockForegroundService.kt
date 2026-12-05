package com.focusshield.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.MainActivity
import com.focusshield.app.alarm.NotificationHelper
import com.focusshield.app.data.local.FocusLockPreferences
import com.focusshield.app.ui.screens.LockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Special-Use Foreground Service keeping the 12-minute anti-scroll lock alive against
 * Samsung One UI Device Care / Memory Guardian, updating the live countdown notification,
 * and hosting the SYSTEM_ALERT_WINDOW overlay controller.
 */
class FocusLockForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private lateinit var overlayController: LockOverlayController

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        overlayController = LockOverlayController(
            context = this,
            onReturnToStudy = {
                overlayController.hide()
                val dashboardIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(dashboardIntent)
            },
            onEmergencyAbort = {
                performEmergencyAbort()
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESUME_OR_CHECK
        val app = applicationContext as FocusShieldApp

        // Satisfy Android 14–17 startForegroundService contract without flashing placeholder text mid-lock.
        if (tickerJob?.isActive != true &&
            (action == ACTION_START_LOCK || action == ACTION_RESUME_OR_CHECK || action == ACTION_SHOW_OVERLAY)
        ) {
            startForegroundWithNotification("12:00", "Activating FocusShield...")
        }

        when (action) {
            ACTION_START_LOCK -> {
                val source = intent?.getStringExtra(EXTRA_TRIGGER_SOURCE) ?: "MANUAL"
                val pkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)
                val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE)
                val showOverlay = intent?.getBooleanExtra(EXTRA_SHOW_OVERLAY, false) ?: false

                serviceScope.launch {
                    app.container.focusLockRepository.startFocusLock(
                        triggerSource = source,
                        targetAppPackage = pkg,
                        explicitTaskTitle = taskTitle
                    )
                    val snapshot = app.container.focusLockRepository.getSnapshot()
                    startCountdownLoop(snapshot, showOverlayNow = showOverlay)
                }
            }

            ACTION_SHOW_OVERLAY -> {
                serviceScope.launch {
                    val snapshot = app.container.focusLockRepository.getSnapshot()
                    if (snapshot.isLockActive()) {
                        startCountdownLoop(snapshot, showOverlayNow = true)
                    } else {
                        app.container.focusLockRepository.completeActiveLockIfExpired()
                        stopLockService()
                    }
                }
            }

            ACTION_HIDE_OVERLAY -> {
                overlayController.hide()
            }

            ACTION_EMERGENCY_ABORT -> {
                performEmergencyAbort()
            }

            ACTION_RESUME_OR_CHECK -> {
                serviceScope.launch {
                    val snapshot = app.container.focusLockRepository.getSnapshot()
                    if (snapshot.isLockActive()) {
                        startCountdownLoop(snapshot, showOverlayNow = false)
                    } else {
                        app.container.focusLockRepository.completeActiveLockIfExpired()
                        stopLockService()
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun startCountdownLoop(snapshot: FocusLockPreferences, showOverlayNow: Boolean) {
        if (showOverlayNow) {
            presentOverlayOrFallback(snapshot)
        }

        if (tickerJob?.isActive == true) {
            updateOverlayAndNotification(snapshot)
            return
        }

        val app = applicationContext as FocusShieldApp
        tickerJob = serviceScope.launch {
            while (isActive) {
                val latest = app.container.focusLockRepository.getSnapshot()
                val remaining = latest.remainingMillis()
                if (remaining <= 0L) {
                    app.container.focusLockRepository.completeActiveLockIfExpired()
                    overlayController.hide()
                    stopLockService()
                    break
                }
                updateOverlayAndNotification(latest)
                delay(1000L)
            }
        }
    }

    private fun updateOverlayAndNotification(prefs: FocusLockPreferences) {
        val remaining = prefs.remainingMillis()
        val formatted = formatMillis(remaining)
        overlayController.updateState(
            remainingMillis = remaining,
            activeTaskTitle = prefs.activeTaskTitle,
            triggerSource = prefs.activeTriggerSource,
            emergencyAbortEnabled = prefs.emergencyAbortEnabled
        )
        val notification = NotificationHelper.buildLockCountdownNotification(
            context = this,
            remainingText = formatted,
            activeTaskTitle = prefs.activeTaskTitle
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NotificationHelper.LOCK_NOTIFICATION_ID, notification)
    }

    private fun presentOverlayOrFallback(prefs: FocusLockPreferences) {
        overlayController.updateState(
            remainingMillis = prefs.remainingMillis(),
            activeTaskTitle = prefs.activeTaskTitle,
            triggerSource = prefs.activeTriggerSource,
            emergencyAbortEnabled = prefs.emergencyAbortEnabled
        )
        val shownWindow = overlayController.show()
        if (!shownWindow) {
            val activityIntent = Intent(this, LockOverlayActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(activityIntent)
        }
    }

    private fun performEmergencyAbort() {
        val app = applicationContext as FocusShieldApp
        serviceScope.launch {
            app.container.focusLockRepository.emergencyAbortActiveLock()
            overlayController.hide()
            stopLockService()
        }
    }

    private fun startForegroundWithNotification(remainingText: String, taskTitle: String) {
        val notification = NotificationHelper.buildLockCountdownNotification(
            context = this,
            remainingText = remainingText,
            activeTaskTitle = taskTitle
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

    private fun stopLockService() {
        tickerJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        overlayController.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ACTION_START_LOCK = "com.focusshield.app.service.ACTION_START_LOCK"
        private const val ACTION_RESUME_OR_CHECK = "com.focusshield.app.service.ACTION_RESUME_OR_CHECK"
        private const val ACTION_SHOW_OVERLAY = "com.focusshield.app.service.ACTION_SHOW_OVERLAY"
        private const val ACTION_HIDE_OVERLAY = "com.focusshield.app.service.ACTION_HIDE_OVERLAY"
        private const val ACTION_EMERGENCY_ABORT = "com.focusshield.app.service.ACTION_EMERGENCY_ABORT"

        private const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
        private const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        private const val EXTRA_TASK_TITLE = "extra_task_title"
        private const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"

        fun startLock(
            context: Context,
            triggerSource: String,
            targetAppPackage: String? = null,
            explicitTaskTitle: String? = null,
            showOverlayImmediately: Boolean = true
        ) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_START_LOCK
                putExtra(EXTRA_TRIGGER_SOURCE, triggerSource)
                putExtra(EXTRA_TARGET_PACKAGE, targetAppPackage)
                putExtra(EXTRA_TASK_TITLE, explicitTaskTitle)
                putExtra(EXTRA_SHOW_OVERLAY, showOverlayImmediately)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumeIfActive(context: Context) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_RESUME_OR_CHECK
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun showOverlay(context: Context) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_SHOW_OVERLAY
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun hideOverlay(context: Context) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_HIDE_OVERLAY
            }
            context.startService(intent)
        }

        fun emergencyAbort(context: Context) {
            val intent = Intent(context, FocusLockForegroundService::class.java).apply {
                action = ACTION_EMERGENCY_ABORT
            }
            context.startService(intent)
        }

        fun formatMillis(millis: Long): String {
            val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
