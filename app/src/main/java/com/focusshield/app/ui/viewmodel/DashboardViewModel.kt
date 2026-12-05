package com.focusshield.app.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.local.LockLogEntity
import com.focusshield.app.data.local.PreferencesManager
import com.focusshield.app.data.local.StudyTaskEntity
import com.focusshield.app.service.FocusLockForegroundService
import com.focusshield.app.service.ScrollGuardAccessibilityService
import com.focusshield.app.ui.state.DashboardUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusShieldApp
    private val taskRepository = app.container.studyTaskRepository
    private val lockRepository = app.container.focusLockRepository

    private val healthTick = MutableStateFlow(0)

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        lockRepository.preferencesFlow,
        taskRepository.observeAllTasks(),
        lockRepository.observeTodayCompletedLocks(),
        lockRepository.observeTodayDoomscrollInterventions(),
        tickerFlow,
        healthTick
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val prefs = values[0] as com.focusshield.app.data.local.FocusLockPreferences
        @Suppress("UNCHECKED_CAST")
        val tasks = values[1] as List<StudyTaskEntity>
        val completedLocks = values[2] as Int
        val interventions = values[3] as Int
        val now = values[4] as Long

        val remaining = prefs.remainingMillis(now)
        val isActive = remaining > 0L
        val progress = if (isActive) {
            (remaining.toFloat() / PreferencesManager.LOCK_DURATION_MILLIS.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        DashboardUiState(
            isLockActive = isActive,
            remainingMillis = remaining,
            lockProgress = progress,
            activeTaskTitle = prefs.activeTaskTitle,
            triggerSource = prefs.activeTriggerSource,
            tasks = tasks,
            todayCompletedLocks = completedLocks,
            todayDoomscrollInterventions = interventions,
            isAccessibilityReady = ScrollGuardAccessibilityService.isServiceEnabled(app),
            isOverlayReady = Settings.canDrawOverlays(app)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState()
    )

    init {
        viewModelScope.launch {
            taskRepository.refreshDailyRecurringTasks()
        }
    }

    fun refreshPermissions() {
        healthTick.value += 1
    }

    fun startManual12MinLock() {
        FocusLockForegroundService.startLock(
            context = app,
            triggerSource = LockLogEntity.SOURCE_MANUAL,
            showOverlayImmediately = false
        )
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch {
            taskRepository.setTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun saveTask(
        existingId: Long,
        title: String,
        subjectTag: String,
        reminderHour: Int,
        reminderMinute: Int,
        isDailyRecurring: Boolean
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val existing = if (existingId > 0L) taskRepository.getTaskById(existingId) else null
            val entity = StudyTaskEntity(
                id = existingId,
                title = title.trim(),
                subjectTag = subjectTag.trim().ifBlank { "Study" },
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                isDailyRecurring = isDailyRecurring,
                isCompleted = existing?.isCompleted ?: false,
                lastCompletedEpochDay = existing?.lastCompletedEpochDay,
                createdAtEpochMillis = existing?.createdAtEpochMillis ?: System.currentTimeMillis()
            )
            taskRepository.saveTask(entity)
        }
    }

    fun deleteTask(task: StudyTaskEntity) {
        viewModelScope.launch {
            taskRepository.deleteTask(task)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                DashboardViewModel(app)
            }
        }
    }
}
