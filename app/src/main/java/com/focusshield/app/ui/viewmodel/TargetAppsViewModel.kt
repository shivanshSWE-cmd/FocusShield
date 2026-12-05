package com.focusshield.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.ui.state.InstalledAppItem
import com.focusshield.app.ui.state.TargetAppsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TargetAppsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusShieldApp
    private val lockRepository = app.container.focusLockRepository

    private val installedAppsRaw = MutableStateFlow<List<InstalledAppRaw>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val isLoading = MutableStateFlow(true)

    val uiState: StateFlow<TargetAppsUiState> = combine(
        installedAppsRaw,
        lockRepository.preferencesFlow,
        searchQuery,
        isLoading
    ) { rawApps, prefs, query, loading ->
        val filtered = rawApps
            .filter { item ->
                query.isBlank() ||
                    item.appName.contains(query, ignoreCase = true) ||
                    item.packageName.contains(query, ignoreCase = true)
            }
            .map { item ->
                InstalledAppItem(
                    packageName = item.packageName,
                    appName = item.appName,
                    isSystemApp = item.isSystemApp,
                    isSelected = item.packageName in prefs.targetPackages,
                    iconBitmap = item.iconBitmap
                )
            }
            .sortedWith(
                compareByDescending<InstalledAppItem> { it.isSelected }
                    .thenByDescending { it.packageName in PreferencesManager.DEFAULT_TARGET_PACKAGES }
                    .thenBy { it.appName.lowercase() }
            )

        TargetAppsUiState(
            apps = filtered,
            searchQuery = query,
            scrollThresholdSeconds = prefs.scrollThresholdSeconds,
            emergencyAbortEnabled = prefs.emergencyAbortEnabled,
            isLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TargetAppsUiState()
    )

    init {
        loadInstalledApps()
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleAppSelection(packageName: String, selected: Boolean) {
        viewModelScope.launch {
            lockRepository.toggleTargetPackage(packageName, selected)
        }
    }

    fun updateScrollThreshold(seconds: Int) {
        viewModelScope.launch {
            lockRepository.setScrollThresholdSeconds(seconds)
        }
    }

    fun toggleEmergencyAbort(enabled: Boolean) {
        viewModelScope.launch {
            lockRepository.setEmergencyAbortEnabled(enabled)
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            isLoading.value = true
            val loaded = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val launcherPackages = pm.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                    PackageManager.MATCH_ALL
                ).mapNotNull { it.activityInfo?.packageName }.toSet()

                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .asSequence()
                    .filter { info ->
                        info.packageName != app.packageName &&
                            (info.packageName in launcherPackages ||
                                info.packageName in PreferencesManager.DEFAULT_TARGET_PACKAGES)
                    }
                    .distinctBy { it.packageName }
                    .map { info ->
                        val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                        val label = pm.getApplicationLabel(info).toString()
                        val icon = runCatching { pm.getApplicationIcon(info).toScaledBitmap(96) }.getOrNull()
                        InstalledAppRaw(
                            packageName = info.packageName,
                            appName = label,
                            isSystemApp = isSystem,
                            iconBitmap = icon
                        )
                    }
                    .toList()
            }
            installedAppsRaw.value = loaded
            isLoading.value = false
        }
    }

    private data class InstalledAppRaw(
        val packageName: String,
        val appName: String,
        val isSystemApp: Boolean,
        val iconBitmap: Bitmap?
    )

    private fun Drawable.toScaledBitmap(sizePx: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null) {
            return Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bitmap
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                TargetAppsViewModel(app)
            }
        }
    }
}
