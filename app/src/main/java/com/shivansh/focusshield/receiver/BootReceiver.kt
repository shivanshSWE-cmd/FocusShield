package com.shivansh.focusshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.service.FocusLockForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Direct-boot aware BootReceiver:
 * - On LOCKED_BOOT_COMPLETED, checks device-protected lock timestamp and resumes FGS immediately.
 * - On BOOT_COMPLETED / MY_PACKAGE_REPLACED (user unlocked), reconciles all Room tasks, alarms & FGS.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val app = context.applicationContext as? FocusShieldApp ?: return
        val userManager = context.getSystemService(UserManager::class.java)
        val isUnlocked = userManager?.isUserUnlocked != false

        if (!isUnlocked) {
            // Before credential unlock, check device-protected storage lock timestamp
            val lockEnd = app.container.preferencesManager.getDirectBootLockEndTime()
            if (lockEnd > System.currentTimeMillis()) {
                FocusLockForegroundService.resumeIfActive(context)
            }
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.lockEngine.reconcileDailyTasksAndAlarms()
                val snapshot = app.container.lockEngine.getSnapshot()
                if (snapshot.isLockActive()) {
                    FocusLockForegroundService.resumeIfActive(context)
                } else if (snapshot.lockEndTimeEpochMillis > 0L) {
                    app.container.lockEngine.completeActiveSessionIfExpired()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
