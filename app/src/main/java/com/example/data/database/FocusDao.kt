package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {

    // --- Focus Sessions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Update
    suspend fun updateSession(session: FocusSessionEntity)

    @Query("SELECT * FROM focus_sessions ORDER BY startTime DESC")
    fun getAllSessionsFlow(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startTime DESC LIMIT 50")
    suspend fun getRecentSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE dateString = :dateString ORDER BY startTime DESC")
    fun getSessionsForDateFlow(dateString: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE dateString = :dateString")
    suspend fun getSessionsForDate(dateString: String): List<FocusSessionEntity>

    @Query("SELECT SUM(actualFocusedMinutes) FROM focus_sessions WHERE dateString = :dateString AND isCompleted = 1")
    fun getTodayFocusedMinutesFlow(dateString: String): Flow<Int?>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE dateString = :dateString AND isCompleted = 1")
    fun getTodayCompletedSessionsCountFlow(dateString: String): Flow<Int?>

    @Query("SELECT SUM(actualFocusedMinutes) FROM focus_sessions WHERE isCompleted = 1")
    fun getTotalFocusedMinutesFlow(): Flow<Int?>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE isCompleted = 1")
    fun getTotalCompletedSessionsCountFlow(): Flow<Int?>

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllSessions()

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    // --- Focus Goals ---
    @Query("SELECT * FROM focus_goals WHERE date = :dateString")
    fun getGoalForDateFlow(dateString: String): Flow<FocusGoalEntity?>

    @Query("SELECT * FROM focus_goals WHERE date = :dateString")
    suspend fun getGoalForDate(dateString: String): FocusGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateGoal(goal: FocusGoalEntity)

    // --- App Restrictions ---
    @Query("SELECT * FROM app_restrictions")
    fun getAllAppRestrictionsFlow(): Flow<List<AppRestrictionEntity>>

    @Query("SELECT * FROM app_restrictions")
    suspend fun getAllAppRestrictions(): List<AppRestrictionEntity>

    @Query("SELECT * FROM app_restrictions WHERE isRestricted = 1")
    suspend fun getRestrictedApps(): List<AppRestrictionEntity>

    @Query("SELECT * FROM app_restrictions WHERE isRestricted = 1")
    fun getRestrictedAppsFlow(): Flow<List<AppRestrictionEntity>>

    @Query("SELECT * FROM app_restrictions WHERE isStudyAllowed = 1")
    suspend fun getStudyAllowedApps(): List<AppRestrictionEntity>

    @Query("SELECT * FROM app_restrictions WHERE isStudyAllowed = 1")
    fun getStudyAllowedAppsFlow(): Flow<List<AppRestrictionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAppRestrictions(restrictions: List<AppRestrictionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAppRestriction(restriction: AppRestrictionEntity)

    @Query("DELETE FROM app_restrictions WHERE packageName = :packageName")
    suspend fun deleteAppRestriction(packageName: String)

    @Query("DELETE FROM app_restrictions")
    suspend fun clearAppRestrictions()

    // --- Focus Schedules ---
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    fun getAllSchedulesFlow(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules WHERE isEnabled = 1")
    suspend fun getEnabledSchedules(): List<FocusScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: FocusScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: FocusScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: FocusScheduleEntity)

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)
}
