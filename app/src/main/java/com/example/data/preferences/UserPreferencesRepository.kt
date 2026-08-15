package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.data.models.ActiveSessionState
import com.example.data.models.FocusMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class UserPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("focus_lock_prefs", Context.MODE_PRIVATE)

    private val _activeSessionFlow = MutableStateFlow(loadActiveSession())
    val activeSessionFlow: StateFlow<ActiveSessionState> = _activeSessionFlow.asStateFlow()

    private val _dailyGoalMinutesFlow = MutableStateFlow(prefs.getInt(KEY_DAILY_GOAL, 180))
    val dailyGoalMinutesFlow: StateFlow<Int> = _dailyGoalMinutesFlow.asStateFlow()

    private val _isOnboardingCompletedFlow = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false))
    val isOnboardingCompletedFlow: StateFlow<Boolean> = _isOnboardingCompletedFlow.asStateFlow()

    private val _darkModeFlow = MutableStateFlow(prefs.getString(KEY_DARK_MODE, "SYSTEM") ?: "SYSTEM")
    val darkModeFlow: StateFlow<String> = _darkModeFlow.asStateFlow()

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
        _isOnboardingCompletedFlow.value = completed
    }

    fun getDefaultDurationMinutes(): Int = prefs.getInt(KEY_DEFAULT_DURATION, 25)

    fun setDefaultDurationMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_DEFAULT_DURATION, minutes).apply()
    }

    fun getDefaultFocusMode(): FocusMode {
        val modeStr = prefs.getString(KEY_DEFAULT_MODE, FocusMode.STANDARD.name) ?: FocusMode.STANDARD.name
        return try { FocusMode.valueOf(modeStr) } catch (e: Exception) { FocusMode.STANDARD }
    }

    fun setDefaultFocusMode(mode: FocusMode) {
        prefs.edit().putString(KEY_DEFAULT_MODE, mode.name).apply()
    }

    fun getDailyGoalMinutes(): Int = prefs.getInt(KEY_DAILY_GOAL, 180)

    fun setDailyGoalMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_DAILY_GOAL, minutes).apply()
        _dailyGoalMinutesFlow.value = minutes
    }

    fun getSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun getVibrationEnabled(): Boolean = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }

    fun getDarkMode(): String = prefs.getString(KEY_DARK_MODE, "SYSTEM") ?: "SYSTEM"

    fun setDarkMode(mode: String) {
        prefs.edit().putString(KEY_DARK_MODE, mode).apply()
        _darkModeFlow.value = mode
    }

    fun getPomodoroFocusMinutes(): Int = prefs.getInt(KEY_POMO_FOCUS, 25)
    fun setPomodoroFocusMinutes(mins: Int) = prefs.edit().putInt(KEY_POMO_FOCUS, mins).apply()

    fun getPomodoroBreakMinutes(): Int = prefs.getInt(KEY_POMO_BREAK, 5)
    fun setPomodoroBreakMinutes(mins: Int) = prefs.edit().putInt(KEY_POMO_BREAK, mins).apply()

    fun saveActiveSession(state: ActiveSessionState) {
        val json = JSONObject().apply {
            put("sessionId", state.sessionId)
            put("isActive", state.isActive)
            put("isPaused", state.isPaused)
            put("mode", state.mode.name)
            put("targetDurationMinutes", state.targetDurationMinutes)
            put("startTimeMillis", state.startTimeMillis)
            put("endTimeMillis", state.endTimeMillis)
            put("pauseTimestampMillis", state.pauseTimestampMillis)
            put("totalPausedDurationMillis", state.totalPausedDurationMillis)
            put("restrictedAppsCount", state.restrictedAppsCount)
            put("isBreakActive", state.isBreakActive)
            put("breakDurationMinutes", state.breakDurationMinutes)
            put("currentPomodoroCycle", state.currentPomodoroCycle)
            put("totalPomodoroCycles", state.totalPomodoroCycles)
        }
        prefs.edit().putString(KEY_ACTIVE_SESSION, json.toString()).apply()
        _activeSessionFlow.value = state
    }

    fun clearActiveSession() {
        prefs.edit().remove(KEY_ACTIVE_SESSION).apply()
        _activeSessionFlow.value = ActiveSessionState(isActive = false)
    }

    fun loadActiveSession(): ActiveSessionState {
        val jsonString = prefs.getString(KEY_ACTIVE_SESSION, null) ?: return ActiveSessionState(isActive = false)
        return try {
            val json = JSONObject(jsonString)
            ActiveSessionState(
                sessionId = json.optLong("sessionId", 0L),
                isActive = json.optBoolean("isActive", false),
                isPaused = json.optBoolean("isPaused", false),
                mode = try { FocusMode.valueOf(json.optString("mode", FocusMode.STANDARD.name)) } catch (e: Exception) { FocusMode.STANDARD },
                targetDurationMinutes = json.optInt("targetDurationMinutes", 25),
                startTimeMillis = json.optLong("startTimeMillis", 0L),
                endTimeMillis = json.optLong("endTimeMillis", 0L),
                pauseTimestampMillis = json.optLong("pauseTimestampMillis", 0L),
                totalPausedDurationMillis = json.optLong("totalPausedDurationMillis", 0L),
                restrictedAppsCount = json.optInt("restrictedAppsCount", 0),
                isBreakActive = json.optBoolean("isBreakActive", false),
                breakDurationMinutes = json.optInt("breakDurationMinutes", 5),
                currentPomodoroCycle = json.optInt("currentPomodoroCycle", 1),
                totalPomodoroCycles = json.optInt("totalPomodoroCycles", 4)
            )
        } catch (e: Exception) {
            ActiveSessionState(isActive = false)
        }
    }

    fun clearAllPreferences() {
        prefs.edit().clear().apply()
        _activeSessionFlow.value = ActiveSessionState(isActive = false)
        _dailyGoalMinutesFlow.value = 180
        _isOnboardingCompletedFlow.value = false
        _darkModeFlow.value = "SYSTEM"
    }

    companion object {
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_DEFAULT_DURATION = "default_duration"
        private const val KEY_DEFAULT_MODE = "default_mode"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_POMO_FOCUS = "pomo_focus"
        private const val KEY_POMO_BREAK = "pomo_break"
        private const val KEY_ACTIVE_SESSION = "active_session_json"
    }
}
