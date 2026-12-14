package com.shivansh.focusshield.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.shivansh.focusshield.data.local.PreferencesManager
import java.time.LocalDate

object AccountabilitySmsHelper {

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Dispatches at most one local accountability SMS per day if the user opted in,
     * configured a trusted phone number, and granted SEND_SMS.
     */
    suspend fun maybeSendBreachAlert(
        context: Context,
        preferencesManager: PreferencesManager,
        reason: String
    ): Boolean {
        val prefs = preferencesManager.getSnapshot()
        if (!prefs.accountabilityEnabled) return false
        val phone = prefs.accountabilityPartnerPhone.trim()
        if (phone.isBlank() || !hasSmsPermission(context)) return false

        val todayKey = LocalDate.now().toEpochDay()
        if (prefs.accountabilityLastAlertDayKey == todayKey) return false

        val userName = prefs.accountabilityUserName.trim().ifBlank { "Your accountability buddy" }
        val message =
            "FocusShield Alert: $userName $reason today. Check in on their study goal!"

        val sent = runCatching {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            if (smsManager != null) {
                val parts = smsManager.divideMessage(message)
                if (parts.size > 1) {
                    smsManager.sendMultipartTextMessage(phone, null, parts, null, null)
                } else {
                    smsManager.sendTextMessage(phone, null, message, null, null)
                }
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (sent) {
            preferencesManager.markAccountabilityAlertSentToday()
        }
        return sent
    }
}
