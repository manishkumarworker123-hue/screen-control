package com.example.ui.viewmodel

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.FocusSessionEntity
import com.example.data.models.AchievementBadge
import com.example.data.models.AppUsageItem
import com.example.data.models.DayFocusStats
import com.example.data.models.StreakInfo
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AppRestrictionRepository
import com.example.data.repository.FocusRepository
import com.example.data.repository.StatsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StatsUiState(
    val isLoading: Boolean = true,
    val todayFocusedMinutes: Int = 0,
    val todayCompletedSessions: Int = 0,
    val dailyGoalMinutes: Int = 180,
    val totalFocusMinutes: Int = 0,
    val totalSessionsCount: Int = 0,
    val averageSessionMinutes: Int = 0,
    val weeklyStats: List<DayFocusStats> = emptyList(),
    val streakInfo: StreakInfo = StreakInfo(),
    val achievements: List<AchievementBadge> = emptyList(),
    val sessionHistory: List<FocusSessionEntity> = emptyList(),
    val appUsageList: List<AppUsageItem> = emptyList(),
    val hasUsageAccessPermission: Boolean = false
)

class StatsViewModel(
    private val context: Context,
    private val statsRepository: StatsRepository,
    private val appRestrictionRepository: AppRestrictionRepository,
    private val focusRepository: FocusRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        loadStatistics()
        observeSessions()
    }

    private fun observeSessions() {
        viewModelScope.launch {
            statsRepository.allSessionsFlow.collect { sessions ->
                refreshStats(sessions)
            }
        }
    }

    private fun checkUsageAccessGranted(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
    }

    fun loadStatistics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val hasUsage = checkUsageAccessGranted()
            val weekly = statsRepository.getWeeklyStats()
            val streak = statsRepository.calculateStreakInfo()
            val badges = statsRepository.getAchievements(streak)
            val appUsage = statsRepository.getDailyAppUsage()
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

            val allSessions = _uiState.value.sessionHistory
            val completedSessions = allSessions.filter { it.isCompleted }
            val todaySessions = completedSessions.filter { it.dateString == todayStr }
            val todayMinutes = todaySessions.sumOf { it.actualFocusedMinutes }
            val totalMinutes = completedSessions.sumOf { it.actualFocusedMinutes }
            val avgDuration = if (completedSessions.isNotEmpty()) totalMinutes / completedSessions.size else 0

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    hasUsageAccessPermission = hasUsage,
                    todayFocusedMinutes = todayMinutes,
                    todayCompletedSessions = todaySessions.size,
                    dailyGoalMinutes = prefsRepository.getDailyGoalMinutes(),
                    totalFocusMinutes = totalMinutes,
                    totalSessionsCount = completedSessions.size,
                    averageSessionMinutes = avgDuration,
                    weeklyStats = weekly,
                    streakInfo = streak,
                    achievements = badges,
                    appUsageList = appUsage
                )
            }
        }
    }

    private suspend fun refreshStats(sessions: List<FocusSessionEntity>) {
        val hasUsage = checkUsageAccessGranted()
        val weekly = statsRepository.getWeeklyStats()
        val streak = statsRepository.calculateStreakInfo()
        val badges = statsRepository.getAchievements(streak)
        val appUsage = statsRepository.getDailyAppUsage()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        val completedSessions = sessions.filter { it.isCompleted }
        val todaySessions = completedSessions.filter { it.dateString == todayStr }
        val todayMinutes = todaySessions.sumOf { it.actualFocusedMinutes }
        val totalMinutes = completedSessions.sumOf { it.actualFocusedMinutes }
        val avgDuration = if (completedSessions.isNotEmpty()) totalMinutes / completedSessions.size else 0

        _uiState.update {
            it.copy(
                isLoading = false,
                hasUsageAccessPermission = hasUsage,
                sessionHistory = sessions,
                todayFocusedMinutes = todayMinutes,
                todayCompletedSessions = todaySessions.size,
                dailyGoalMinutes = prefsRepository.getDailyGoalMinutes(),
                totalFocusMinutes = totalMinutes,
                totalSessionsCount = completedSessions.size,
                averageSessionMinutes = avgDuration,
                weeklyStats = weekly,
                streakInfo = streak,
                achievements = badges,
                appUsageList = appUsage
            )
        }
    }

    fun toggleAppRestrictionFromStats(item: AppUsageItem) {
        viewModelScope.launch {
            val newRestricted = !item.isRestricted
            appRestrictionRepository.updateAppRestriction(
                packageName = item.packageName,
                appName = item.appName,
                isRestricted = newRestricted,
                isStudyAllowed = false,
                category = item.category.name
            )

            _uiState.update { state ->
                val updatedUsage = state.appUsageList.map {
                    if (it.packageName == item.packageName) it.copy(isRestricted = newRestricted) else it
                }
                state.copy(appUsageList = updatedUsage)
            }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            focusRepository.deleteSession(sessionId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            focusRepository.clearHistory()
        }
    }
}

