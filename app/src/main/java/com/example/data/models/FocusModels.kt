package com.example.data.models

enum class FocusMode(val title: String, val description: String) {
    STANDARD("Standard Focus", "Blocks your chosen distracting apps during the session."),
    DEEP("Deep Focus", "Strict lockdown mode for maximum productivity."),
    STUDY("Study Mode", "Allows educational and productivity tools, restricts all entertainment."),
    POMODORO("Pomodoro", "Focused sprint followed by a short restorative break.")
}

enum class AppCategory(val displayName: String) {
    SOCIAL("Social Media"),
    GAMES("Games"),
    ENTERTAINMENT("Video & Entertainment"),
    COMMUNICATION("Chat & Messaging"),
    PRODUCTIVITY("Productivity & Study"),
    UTILITY("System & Utilities"),
    OTHER("Other Apps")
}

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val category: AppCategory = AppCategory.OTHER,
    val isRestricted: Boolean = false,
    val isStudyAllowed: Boolean = false,
    val isEssential: Boolean = false,
    val isSystemApp: Boolean = false
)

data class ActiveSessionState(
    val sessionId: Long = 0L,
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: FocusMode = FocusMode.STANDARD,
    val targetDurationMinutes: Int = 25,
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val pauseTimestampMillis: Long = 0L,
    val totalPausedDurationMillis: Long = 0L,
    val restrictedAppsCount: Int = 0,
    val isBreakActive: Boolean = false,
    val breakDurationMinutes: Int = 5,
    val currentPomodoroCycle: Int = 1,
    val totalPomodoroCycles: Int = 4
)

data class DayFocusStats(
    val dayOfWeek: String, // "Mon", "Tue", etc.
    val dateString: String, // "2026-08-15"
    val totalMinutes: Int,
    val completedSessions: Int
)

data class StreakInfo(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalCompletedSessions: Int = 0,
    val totalFocusMinutes: Int = 0
)

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val iconName: String,
    val isUnlocked: Boolean,
    val progress: Float = 0f
)
