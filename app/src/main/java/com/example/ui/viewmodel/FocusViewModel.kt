package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.FocusGoalEntity
import com.example.data.models.ActiveSessionState
import com.example.data.models.FocusMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AppRestrictionRepository
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FocusUiState(
    val activeSession: ActiveSessionState = ActiveSessionState(),
    val remainingMillis: Long = 0L,
    val selectedDurationMinutes: Int = 25,
    val selectedMode: FocusMode = FocusMode.STANDARD,
    val selectedAppsCount: Int = 0,
    val todayFocusedMinutes: Int = 0,
    val todayCompletedSessions: Int = 0,
    val todayGoal: FocusGoalEntity = FocusGoalEntity(date = "", targetMinutes = 180, completedMinutes = 0),
    val isSessionCompleteDialogVisible: Boolean = false,
    val lastCompletedDurationMinutes: Int = 0
)

class FocusViewModel(
    private val focusRepository: FocusRepository,
    private val appRestrictionRepository: AppRestrictionRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    private val _selectedDuration = MutableStateFlow(prefsRepository.getDefaultDurationMinutes())
    private val _selectedMode = MutableStateFlow(prefsRepository.getDefaultFocusMode())
    private val _remainingMillis = MutableStateFlow(0L)
    private val _isCompleteDialogVisible = MutableStateFlow(false)
    private val _lastCompletedDuration = MutableStateFlow(0)

    private var timerJob: Job? = null

    private val sessionInfoFlow = combine(
        focusRepository.activeSessionFlow,
        _remainingMillis,
        _selectedDuration,
        _selectedMode,
        appRestrictionRepository.restrictedAppsFlow
    ) { activeSession, remaining, duration, mode, restrictedApps ->
        FocusUiState(
            activeSession = activeSession,
            remainingMillis = remaining,
            selectedDurationMinutes = duration,
            selectedMode = mode,
            selectedAppsCount = restrictedApps.size
        )
    }

    private val statsInfoFlow = combine(
        focusRepository.getTodayFocusedMinutesFlow(),
        focusRepository.getTodayCompletedSessionsCountFlow(),
        focusRepository.getTodayGoalFlow(),
        _isCompleteDialogVisible,
        _lastCompletedDuration
    ) { todayMins, todaySessions, goal, completeDialog, lastDuration ->
        Triple(Pair(todayMins, todaySessions), goal, Pair(completeDialog, lastDuration))
    }

    val uiState: StateFlow<FocusUiState> = combine(
        sessionInfoFlow,
        statsInfoFlow
    ) { sessionInfo, statsInfo ->
        val (todayMins, todaySessions) = statsInfo.first
        val goal = statsInfo.second
        val (completeDialog, lastDuration) = statsInfo.third

        sessionInfo.copy(
            todayFocusedMinutes = todayMins,
            todayCompletedSessions = todaySessions,
            todayGoal = goal,
            isSessionCompleteDialogVisible = completeDialog,
            lastCompletedDurationMinutes = lastDuration
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FocusUiState()
    )

    init {
        observeActiveSession()
    }

    private fun observeActiveSession() {
        viewModelScope.launch {
            focusRepository.activeSessionFlow.collect { session ->
                if (session.isActive) {
                    startLocalCountdown(session)
                } else {
                    timerJob?.cancel()
                    _remainingMillis.value = 0L
                }
            }
        }
    }

    private fun startLocalCountdown(session: ActiveSessionState) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val current = prefsRepository.loadActiveSession()
                if (!current.isActive) {
                    _remainingMillis.value = 0L
                    break
                }

                val now = System.currentTimeMillis()
                val remaining = if (current.isPaused) {
                    (current.endTimeMillis - current.pauseTimestampMillis).coerceAtLeast(0L)
                } else {
                    (current.endTimeMillis - now).coerceAtLeast(0L)
                }

                _remainingMillis.value = remaining

                if (remaining <= 0L && !current.isPaused) {
                    _lastCompletedDuration.value = current.targetDurationMinutes
                    _isCompleteDialogVisible.value = true
                    focusRepository.completeSession()
                    break
                }

                delay(1000L)
            }
        }
    }

    fun setDuration(minutes: Int) {
        _selectedDuration.value = minutes.coerceIn(1, 480)
    }

    fun setFocusMode(mode: FocusMode) {
        _selectedMode.value = mode
    }

    fun startFocusSession() {
        viewModelScope.launch {
            val restrictedCount = appRestrictionRepository.getRestrictedPackageNames().size
            val pomoBreak = prefsRepository.getPomodoroBreakMinutes()
            val duration = _selectedDuration.value
            val mode = _selectedMode.value

            focusRepository.startSession(
                durationMinutes = duration,
                mode = mode,
                restrictedAppsCount = restrictedCount,
                pomodoroBreakMinutes = pomoBreak
            )
        }
    }

    fun pauseSession() {
        viewModelScope.launch {
            focusRepository.pauseSession()
        }
    }

    fun resumeSession() {
        viewModelScope.launch {
            focusRepository.resumeSession()
        }
    }

    fun startBreak() {
        viewModelScope.launch {
            focusRepository.startBreak()
        }
    }

    fun endSessionEarly() {
        viewModelScope.launch {
            focusRepository.endSessionEarly(isInterrupted = true)
        }
    }

    fun dismissCompletionDialog() {
        _isCompleteDialogVisible.value = false
    }
}
