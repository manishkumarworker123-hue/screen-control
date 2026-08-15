package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.models.FocusMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FocusRepository
import com.example.service.PermissionHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class PermissionStatus(
    val hasUsageAccess: Boolean = false,
    val hasAccessibilityService: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false
)

data class SettingsUiState(
    val defaultDurationMinutes: Int = 25,
    val defaultMode: FocusMode = FocusMode.STANDARD,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val darkMode: String = "SYSTEM",
    val dailyGoalMinutes: Int = 180,
    val permissions: PermissionStatus = PermissionStatus(),
    val showResetConfirmation: Boolean = false
)

class SettingsViewModel(
    private val context: Context,
    private val prefsRepository: UserPreferencesRepository,
    private val focusRepository: FocusRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            defaultDurationMinutes = prefsRepository.getDefaultDurationMinutes(),
            defaultMode = prefsRepository.getDefaultFocusMode(),
            pomodoroFocusMinutes = prefsRepository.getPomodoroFocusMinutes(),
            pomodoroBreakMinutes = prefsRepository.getPomodoroBreakMinutes(),
            soundEnabled = prefsRepository.getSoundEnabled(),
            vibrationEnabled = prefsRepository.getVibrationEnabled(),
            darkMode = prefsRepository.getDarkMode(),
            dailyGoalMinutes = prefsRepository.getDailyGoalMinutes(),
            permissions = checkPermissions()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun refreshPermissions() {
        _uiState.update { it.copy(permissions = checkPermissions()) }
    }

    private fun checkPermissions(): PermissionStatus {
        return PermissionStatus(
            hasUsageAccess = PermissionHelper.isUsageAccessGranted(context),
            hasAccessibilityService = PermissionHelper.isAccessibilityServiceEnabled(context),
            hasOverlayPermission = PermissionHelper.isOverlayPermissionGranted(context),
            hasNotificationPermission = PermissionHelper.isNotificationPermissionGranted(context)
        )
    }

    fun setDefaultDuration(minutes: Int) {
        prefsRepository.setDefaultDurationMinutes(minutes)
        _uiState.update { it.copy(defaultDurationMinutes = minutes) }
    }

    fun setDefaultMode(mode: FocusMode) {
        prefsRepository.setDefaultFocusMode(mode)
        _uiState.update { it.copy(defaultMode = mode) }
    }

    fun setDailyGoal(minutes: Int) {
        prefsRepository.setDailyGoalMinutes(minutes)
        _uiState.update { it.copy(dailyGoalMinutes = minutes) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefsRepository.setSoundEnabled(enabled)
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefsRepository.setVibrationEnabled(enabled)
        _uiState.update { it.copy(vibrationEnabled = enabled) }
    }

    fun setDarkMode(mode: String) {
        prefsRepository.setDarkMode(mode)
        _uiState.update { it.copy(darkMode = mode) }
    }

    fun setPomodoroFocus(minutes: Int) {
        prefsRepository.setPomodoroFocusMinutes(minutes)
        _uiState.update { it.copy(pomodoroFocusMinutes = minutes) }
    }

    fun setPomodoroBreak(minutes: Int) {
        prefsRepository.setPomodoroBreakMinutes(minutes)
        _uiState.update { it.copy(pomodoroBreakMinutes = minutes) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            focusRepository.clearHistory()
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            focusRepository.clearHistory()
            prefsRepository.clearAllPreferences()
            _uiState.value = SettingsUiState(permissions = checkPermissions())
        }
    }
}
