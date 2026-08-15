package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "focus_sessions",
    indices = [Index(value = ["startTime"]), Index(value = ["isCompleted"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startTime: Long,
    val endTime: Long,
    val durationMinutes: Int,
    val actualFocusedMinutes: Int,
    val mode: String, // "STANDARD", "DEEP", "STUDY", "POMODORO"
    val isCompleted: Boolean,
    val isInterrupted: Boolean,
    val restrictedAppsCount: Int,
    val dateString: String // "YYYY-MM-DD" for fast querying
)

@Entity(tableName = "focus_goals")
data class FocusGoalEntity(
    @PrimaryKey val date: String, // "YYYY-MM-DD"
    val targetMinutes: Int = 180, // Default 3h
    val completedMinutes: Int = 0
)

@Entity(tableName = "app_restrictions")
data class AppRestrictionEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isRestricted: Boolean = true,
    val isStudyAllowed: Boolean = false,
    val category: String = "OTHER"
)

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val daysOfWeekCsv: String, // e.g. "1,2,3,4,5" (1=Mon..7=Sun)
    val startHour: Int, // 0..23
    val startMinute: Int, // 0..59
    val durationMinutes: Int, // e.g. 120
    val mode: String = "STANDARD",
    val isEnabled: Boolean = true,
    val restrictedAppsCsv: String = "" // Empty string means default restricted apps
)
