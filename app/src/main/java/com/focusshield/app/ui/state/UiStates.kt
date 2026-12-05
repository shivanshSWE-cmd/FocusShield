package com.focusshield.app.ui.state

import android.graphics.Bitmap
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.data.local.StudyTaskEntity

data class DashboardUiState(
    val isLockActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val lockProgress: Float = 0f,
    val activeTaskTitle: String = "",
    val triggerSource: String = "",
    val tasks: List<StudyTaskEntity> = emptyList(),
    val todayCompletedLocks: Int = 0,
    val todayDoomscrollInterventions: Int = 0,
    val isAccessibilityReady: Boolean = false,
    val isOverlayReady: Boolean = false
)

data class PermissionHealthState(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false
) {
    val allGranted: Boolean
        get() = accessibilityEnabled &&
            overlayGranted &&
            notificationsGranted &&
            exactAlarmsGranted &&
            batteryUnrestricted

    val readyCount: Int
        get() = listOf(
            accessibilityEnabled,
            overlayGranted,
            notificationsGranted,
            exactAlarmsGranted,
            batteryUnrestricted
        ).count { it }
}

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isSelected: Boolean,
    val iconBitmap: Bitmap? = null
)

data class TargetAppsUiState(
    val apps: List<InstalledAppItem> = emptyList(),
    val searchQuery: String = "",
    val scrollThresholdSeconds: Int = PreferencesManager.DEFAULT_SCROLL_THRESHOLD_SECONDS,
    val emergencyAbortEnabled: Boolean = true,
    val isLoading: Boolean = true
)
