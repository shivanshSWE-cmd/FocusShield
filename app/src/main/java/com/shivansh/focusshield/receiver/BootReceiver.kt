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
        if (userManager?.isUserUnlocked == false) {
            if (app.container.preferencesManager.getDirectBootLockEndTime() > System.currentTimeMillis()) {
                FocusLockForegroundService.resumeIfActive(context)
            }
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.lockEngine.reconcileAlarms()
                val snapshot = app.container.lockEngine.getSnapshot()
                if (snapshot.isLockActive()) {
                    FocusLockForegroundService.resumeIfActive(context)
                } else if (snapshot.lockEndTimeEpochMillis > 0L) {
                    app.container.lockEngine.completeActiveLockIfExpired()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
