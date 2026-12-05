package com.focusshield.app.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.service.ScrollGuardAccessibilityService
import com.focusshield.app.ui.state.PermissionHealthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusShieldApp

    private val _healthState = MutableStateFlow(PermissionHealthState())
    val healthState: StateFlow<PermissionHealthState> = _healthState.asStateFlow()

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        val powerManager = app.getSystemService(PowerManager::class.java)
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        _healthState.value = PermissionHealthState(
            accessibilityEnabled = ScrollGuardAccessibilityService.isServiceEnabled(app),
            overlayGranted = Settings.canDrawOverlays(app),
            notificationsGranted = notificationsGranted,
            exactAlarmsGranted = app.container.alarmScheduler.canScheduleExactAlarms(),
            batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(app.packageName) == true
        )
    }

    fun markOnboardingReviewed() {
        viewModelScope.launch {
            app.container.focusLockRepository.setOnboardingDismissed(true)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                OnboardingViewModel(app)
            }
        }
    }
}
