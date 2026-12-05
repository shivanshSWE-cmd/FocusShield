package com.focusshield.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focusshield.app.FocusShieldApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores any active 12-minute anti-scroll lock countdown and exact study alarms
 * immediately after device reboot or APK update.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val app = context.applicationContext as? FocusShieldApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.studyTaskRepository.rescheduleAllPendingTasks()
                val prefs = app.container.focusLockRepository.getSnapshot()
                if (prefs.isLockActive()) {
                    FocusLockForegroundService.resumeIfActive(context)
                } else if (prefs.lockEndTimeEpochMillis > 0L) {
                    app.container.focusLockRepository.completeActiveLockIfExpired()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
