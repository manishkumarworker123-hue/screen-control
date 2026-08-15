package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiFocusCoach
import com.example.data.models.StreakInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CoachUiState(
    val isLoading: Boolean = false,
    val coachMessage: String = "Welcome! Ready to protect your focus and get into the zone?"
)

class CoachViewModel(context: Context) : ViewModel() {
    private val coach = GeminiFocusCoach(context)
    private val _uiState = MutableStateFlow(CoachUiState())
    val uiState: StateFlow<CoachUiState> = _uiState.asStateFlow()

    fun refreshCoachAdvice(
        todayMinutes: Int,
        todayCompletedSessions: Int,
        targetGoalMinutes: Int,
        streakInfo: StreakInfo
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val advice = coach.getFocusAdvice(todayMinutes, todayCompletedSessions, targetGoalMinutes, streakInfo)
            _uiState.value = CoachUiState(isLoading = false, coachMessage = advice)
        }
    }
}
