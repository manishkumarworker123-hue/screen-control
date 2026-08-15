package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.database.FocusDao
import com.example.data.database.FocusGoalEntity
import com.example.data.database.FocusSessionEntity
import com.example.data.models.ActiveSessionState
import com.example.data.models.FocusMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.service.FocusForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FocusRepository(
    private val context: Context,
    private val focusDao: FocusDao,
    private val prefsRepository: UserPreferencesRepository
) {
    val activeSessionFlow: Flow<ActiveSessionState> = prefsRepository.activeSessionFlow
    val allSessionsFlow: Flow<List<FocusSessionEntity>> = focusDao.getAllSessionsFlow()

    private fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    fun getTodayFocusedMinutesFlow(): Flow<Int> {
        val today = getTodayDateString()
        return focusDao.getTodayFocusedMinutesFlow(today).map { it ?: 0 }
    }

    fun getTodayCompletedSessionsCountFlow(): Flow<Int> {
        val today = getTodayDateString()
        return focusDao.getTodayCompletedSessionsCountFlow(today).map { it ?: 0 }
    }

    fun getTodayGoalFlow(): Flow<FocusGoalEntity> {
        val today = getTodayDateString()
        return focusDao.getGoalForDateFlow(today).map { entity ->
            entity ?: FocusGoalEntity(date = today, targetMinutes = prefsRepository.getDailyGoalMinutes(), completedMinutes = 0)
        }
    }

    suspend fun startSession(
        durationMinutes: Int,
        mode: FocusMode,
        restrictedAppsCount: Int,
        pomodoroBreakMinutes: Int = 5,
        totalPomodoroCycles: Int = 4
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val durationMillis = durationMinutes * 60 * 1000L
        val endTime = now + durationMillis
        val today = getTodayDateString()

        val sessionEntity = FocusSessionEntity(
            startTime = now,
            endTime = endTime,
            durationMinutes = durationMinutes,
            actualFocusedMinutes = 0,
            mode = mode.name,
            isCompleted = false,
            isInterrupted = false,
            restrictedAppsCount = restrictedAppsCount,
            dateString = today
        )
        val sessionId = focusDao.insertSession(sessionEntity)

        val activeState = ActiveSessionState(
            sessionId = sessionId,
            isActive = true,
            isPaused = false,
            mode = mode,
            targetDurationMinutes = durationMinutes,
            startTimeMillis = now,
            endTimeMillis = endTime,
            pauseTimestampMillis = 0L,
            totalPausedDurationMillis = 0L,
            restrictedAppsCount = restrictedAppsCount,
            isBreakActive = false,
            breakDurationMinutes = pomodoroBreakMinutes,
            currentPomodoroCycle = 1,
            totalPomodoroCycles = totalPomodoroCycles
        )
        prefsRepository.saveActiveSession(activeState)

        // Launch Foreground Service for reliable background timer & notification
        val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        sessionId
    }

    suspend fun pauseSession() = withContext(Dispatchers.IO) {
        val current = prefsRepository.loadActiveSession()
        if (current.isActive && !current.isPaused) {
            val updated = current.copy(
                isPaused = true,
                pauseTimestampMillis = System.currentTimeMillis()
            )
            prefsRepository.saveActiveSession(updated)

            val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                action = FocusForegroundService.ACTION_PAUSE
            }
            context.startService(serviceIntent)
        }
    }

    suspend fun resumeSession() = withContext(Dispatchers.IO) {
        val current = prefsRepository.loadActiveSession()
        if (current.isActive && current.isPaused && current.pauseTimestampMillis > 0L) {
            val pausedDuration = System.currentTimeMillis() - current.pauseTimestampMillis
            val newEndTime = current.endTimeMillis + pausedDuration
            val updated = current.copy(
                isPaused = false,
                endTimeMillis = newEndTime,
                pauseTimestampMillis = 0L,
                totalPausedDurationMillis = current.totalPausedDurationMillis + pausedDuration
            )
            prefsRepository.saveActiveSession(updated)

            val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                action = FocusForegroundService.ACTION_RESUME
            }
            context.startService(serviceIntent)
        }
    }

    suspend fun startBreak() = withContext(Dispatchers.IO) {
        val current = prefsRepository.loadActiveSession()
        if (current.isActive && current.mode == FocusMode.POMODORO) {
            val breakDurationMillis = current.breakDurationMinutes * 60 * 1000L
            val now = System.currentTimeMillis()
            val updated = current.copy(
                isBreakActive = true,
                startTimeMillis = now,
                endTimeMillis = now + breakDurationMillis
            )
            prefsRepository.saveActiveSession(updated)

            val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                action = FocusForegroundService.ACTION_START_BREAK
            }
            context.startService(serviceIntent)
        }
    }

    suspend fun completeSession(sessionId: Long? = null) = withContext(Dispatchers.IO) {
        val current = prefsRepository.loadActiveSession()
        val targetId = sessionId ?: current.sessionId
        val now = System.currentTimeMillis()
        val today = getTodayDateString()

        val actualFocused = if (current.isActive && current.startTimeMillis > 0) {
            val elapsed = now - current.startTimeMillis - current.totalPausedDurationMillis
            ((elapsed.coerceAtLeast(0L)) / 60000L).toInt().coerceAtMost(current.targetDurationMinutes)
        } else {
            current.targetDurationMinutes
        }

        if (targetId > 0L) {
            focusDao.updateSession(
                FocusSessionEntity(
                    id = targetId,
                    startTime = current.startTimeMillis.takeIf { it > 0 } ?: (now - current.targetDurationMinutes * 60000L),
                    endTime = now,
                    durationMinutes = current.targetDurationMinutes,
                    actualFocusedMinutes = if (actualFocused > 0) actualFocused else current.targetDurationMinutes,
                    mode = current.mode.name,
                    isCompleted = true,
                    isInterrupted = false,
                    restrictedAppsCount = current.restrictedAppsCount,
                    dateString = today
                )
            )
        }

        // Update Daily Goal
        val currentGoal = focusDao.getGoalForDate(today)
        val newMinutes = (currentGoal?.completedMinutes ?: 0) + (if (actualFocused > 0) actualFocused else current.targetDurationMinutes)
        focusDao.insertOrUpdateGoal(
            FocusGoalEntity(
                date = today,
                targetMinutes = currentGoal?.targetMinutes ?: prefsRepository.getDailyGoalMinutes(),
                completedMinutes = newMinutes
            )
        )

        prefsRepository.clearActiveSession()

        val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_STOP
        }
        context.startService(serviceIntent)
    }

    suspend fun endSessionEarly(isInterrupted: Boolean = true) = withContext(Dispatchers.IO) {
        val current = prefsRepository.loadActiveSession()
        if (current.isActive && current.sessionId > 0L) {
            val now = System.currentTimeMillis()
            val today = getTodayDateString()
            val elapsed = now - current.startTimeMillis - current.totalPausedDurationMillis
            val actualFocused = ((elapsed.coerceAtLeast(0L)) / 60000L).toInt()

            focusDao.updateSession(
                FocusSessionEntity(
                    id = current.sessionId,
                    startTime = current.startTimeMillis,
                    endTime = now,
                    durationMinutes = current.targetDurationMinutes,
                    actualFocusedMinutes = actualFocused,
                    mode = current.mode.name,
                    isCompleted = false,
                    isInterrupted = isInterrupted,
                    restrictedAppsCount = current.restrictedAppsCount,
                    dateString = today
                )
            )

            if (actualFocused > 0) {
                val currentGoal = focusDao.getGoalForDate(today)
                val newMinutes = (currentGoal?.completedMinutes ?: 0) + actualFocused
                focusDao.insertOrUpdateGoal(
                    FocusGoalEntity(
                        date = today,
                        targetMinutes = currentGoal?.targetMinutes ?: prefsRepository.getDailyGoalMinutes(),
                        completedMinutes = newMinutes
                    )
                )
            }
        }

        prefsRepository.clearActiveSession()

        val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_STOP
        }
        context.startService(serviceIntent)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        focusDao.clearAllSessions()
    }

    suspend fun deleteSession(id: Long) = withContext(Dispatchers.IO) {
        focusDao.deleteSessionById(id)
    }
}
