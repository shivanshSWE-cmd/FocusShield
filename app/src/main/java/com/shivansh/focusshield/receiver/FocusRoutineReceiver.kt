package com.shivansh.focusshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService

/**
 * Module D2: Samsung Modes & Routines Integration Receiver.
 * Accepts external routine broadcasts (or intent extras: minutes, subject, mode)
 * to engage focus locks automatically based on Wi-Fi, location, or time routines.
 */
class FocusRoutineReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val minutes = intent.getIntExtra("minutes", 12).coerceIn(1, 180)
        val subject = intent.getStringExtra("subject")
        val mode = intent.getStringExtra("mode") ?: FocusSessionEntity.MODE_ANTI_SCROLL_LOCK

        FocusLockForegroundService.startSession(
            context = context,
            mode = mode,
            durationMinutes = minutes,
            triggerSource = "SAMSUNG_ROUTINE",
            explicitSubjectTag = subject,
            showOverlayImmediately = false
        )
    }
}
