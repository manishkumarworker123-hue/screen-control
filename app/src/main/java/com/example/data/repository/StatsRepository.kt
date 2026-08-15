package com.example.data.repository

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.data.database.FocusDao
import com.example.data.database.FocusSessionEntity
import com.example.data.models.AchievementBadge
import com.example.data.models.AppCategory
import com.example.data.models.AppUsageItem
import com.example.data.models.DayFocusStats
import com.example.data.models.StreakInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StatsRepository(
    private val context: Context,
    private val focusDao: FocusDao
) {
    private val packageManager: PackageManager = context.packageManager
    val allSessionsFlow: Flow<List<FocusSessionEntity>> = focusDao.getAllSessionsFlow()

    suspend fun getDailyAppUsage(): List<AppUsageItem> = withContext(Dispatchers.IO) {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext emptyList()

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = calendar.timeInMillis
        val endTime = System.currentTimeMillis()

        val usageStatsList = try {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
        } catch (e: Exception) {
            emptyList()
        }

        if (usageStatsList.isNullOrEmpty()) {
            return@withContext emptyList()
        }

        val dbRestrictions = try {
            focusDao.getAllAppRestrictions().associateBy { it.packageName }
        } catch (e: Exception) {
            emptyMap()
        }

        // Aggregate usage by package name
        val aggregatedMap = mutableMapOf<String, Long>()
        val lastUsedMap = mutableMapOf<String, Long>()

        for (stat in usageStatsList) {
            val pkg = stat.packageName
            val foregroundTime = stat.totalTimeInForeground
            if (foregroundTime > 0) {
                aggregatedMap[pkg] = (aggregatedMap[pkg] ?: 0L) + foregroundTime
                lastUsedMap[pkg] = maxOf(lastUsedMap[pkg] ?: 0L, stat.lastTimeUsed)
            }
        }

        val result = mutableListOf<AppUsageItem>()
        val myPkg = context.packageName

        for ((pkg, timeMillis) in aggregatedMap) {
            // Filter out system ui, android framework, launcher, and our own app
            if (pkg == myPkg || pkg == "android" || pkg == "com.android.systemui" || pkg.contains("launcher")) {
                continue
            }
            // Only include apps with at least 1 minute or significant foreground usage
            if (timeMillis < 30_000L) continue

            val appName = try {
                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            } catch (e: Exception) {
                pkg.substringAfterLast('.')
            }

            val isRestricted = dbRestrictions[pkg]?.isRestricted ?: false
            val category = try {
                val catStr = dbRestrictions[pkg]?.category ?: "OTHER"
                AppCategory.valueOf(catStr)
            } catch (e: Exception) {
                AppCategory.OTHER
            }

            result.add(
                AppUsageItem(
                    packageName = pkg,
                    appName = appName,
                    totalTimeInForegroundMillis = timeMillis,
                    lastTimeUsed = lastUsedMap[pkg] ?: 0L,
                    isRestricted = isRestricted,
                    category = category
                )
            )
        }

        val totalTime = result.sumOf { it.totalTimeInForegroundMillis }.coerceAtLeast(1L).toFloat()
        val calculated = result.map { item ->
            item.copy(percentageOfTotal = (item.totalTimeInForegroundMillis.toFloat() / totalTime).coerceIn(0f, 1f))
        }

        calculated.sortedByDescending { it.totalTimeInForegroundMillis }
    }

    suspend fun getWeeklyStats(): List<DayFocusStats> = withContext(Dispatchers.IO) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dayNameFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val calendar = Calendar.getInstance()

        // Set to start of current week (Monday)
        calendar.firstDayOfWeek = Calendar.MONDAY
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        val result = mutableListOf<DayFocusStats>()
        for (i in 0 until 7) {
            val date = calendar.time
            val dateStr = dateFormat.format(date)
            val dayName = dayNameFormat.format(date)

            val sessions = focusDao.getSessionsForDate(dateStr)
            val completed = sessions.filter { it.isCompleted }
            val minutes = completed.sumOf { it.actualFocusedMinutes }

            result.add(
                DayFocusStats(
                    dayOfWeek = dayName,
                    dateString = dateStr,
                    totalMinutes = minutes,
                    completedSessions = completed.size
                )
            )

            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        result
    }

    suspend fun calculateStreakInfo(): StreakInfo = withContext(Dispatchers.IO) {
        val sessions = focusDao.getRecentSessions().filter { it.isCompleted }
        if (sessions.isEmpty()) {
            return@withContext StreakInfo(0, 0, 0, 0)
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val daysWithFocus = sessions.map { it.dateString }.toSortedSet(reverseOrder())

        var currentStreak = 0
        val calendar = Calendar.getInstance()
        var checkDate = dateFormat.format(calendar.time)

        // If today has focus, streak includes today; otherwise check if yesterday had focus
        if (daysWithFocus.contains(checkDate)) {
            currentStreak++
            calendar.add(Calendar.DAY_OF_MONTH, -1)
        } else {
            calendar.add(Calendar.DAY_OF_MONTH, -1)
            val yesterdayStr = dateFormat.format(calendar.time)
            if (daysWithFocus.contains(yesterdayStr)) {
                // Streak is intact from yesterday
            } else {
                // Streak broken
                currentStreak = 0
            }
        }

        if (currentStreak > 0 || (currentStreak == 0 && daysWithFocus.contains(dateFormat.format(calendar.time)))) {
            while (true) {
                checkDate = dateFormat.format(calendar.time)
                if (daysWithFocus.contains(checkDate)) {
                    if (!daysWithFocus.contains(dateFormat.format(Calendar.getInstance().time)) && currentStreak == 0) {
                        currentStreak = 1
                    } else if (currentStreak > 0 && checkDate != dateFormat.format(Calendar.getInstance().time)) {
                        currentStreak++
                    }
                    calendar.add(Calendar.DAY_OF_MONTH, -1)
                } else {
                    break
                }
            }
        }

        val totalMinutes = sessions.sumOf { it.actualFocusedMinutes }
        val completedCount = sessions.size
        val longest = maxOf(currentStreak, daysWithFocus.size)

        StreakInfo(
            currentStreak = currentStreak,
            longestStreak = longest,
            totalCompletedSessions = completedCount,
            totalFocusMinutes = totalMinutes
        )
    }

    suspend fun getAchievements(streakInfo: StreakInfo): List<AchievementBadge> = withContext(Dispatchers.IO) {
        listOf(
            AchievementBadge(
                id = "first_session",
                title = "First Focus Session",
                description = "Complete your first focus block.",
                iconName = "flag",
                isUnlocked = streakInfo.totalCompletedSessions >= 1,
                progress = (streakInfo.totalCompletedSessions.toFloat() / 1f).coerceIn(0f, 1f)
            ),
            AchievementBadge(
                id = "one_hour",
                title = "1 Hour Focus",
                description = "Accumulate 60 minutes of locked focus time.",
                iconName = "hourglass",
                isUnlocked = streakInfo.totalFocusMinutes >= 60,
                progress = (streakInfo.totalFocusMinutes.toFloat() / 60f).coerceIn(0f, 1f)
            ),
            AchievementBadge(
                id = "five_sessions",
                title = "5 Sessions",
                description = "Complete 5 distraction-free sessions.",
                iconName = "star",
                isUnlocked = streakInfo.totalCompletedSessions >= 5,
                progress = (streakInfo.totalCompletedSessions.toFloat() / 5f).coerceIn(0f, 1f)
            ),
            AchievementBadge(
                id = "ten_hours",
                title = "10 Hours Focus",
                description = "Accumulate 600 minutes of deep work.",
                iconName = "trophy",
                isUnlocked = streakInfo.totalFocusMinutes >= 600,
                progress = (streakInfo.totalFocusMinutes.toFloat() / 600f).coerceIn(0f, 1f)
            ),
            AchievementBadge(
                id = "seven_day_streak",
                title = "7 Day Consistency",
                description = "Focus for 7 consecutive days.",
                iconName = "fire",
                isUnlocked = streakInfo.currentStreak >= 7 || streakInfo.longestStreak >= 7,
                progress = (streakInfo.currentStreak.toFloat() / 7f).coerceIn(0f, 1f)
            ),
            AchievementBadge(
                id = "thirty_day_streak",
                title = "30 Day Consistency",
                description = "Build a formidable 30-day focus habit.",
                iconName = "medal",
                isUnlocked = streakInfo.currentStreak >= 30 || streakInfo.longestStreak >= 30,
                progress = (streakInfo.currentStreak.toFloat() / 30f).coerceIn(0f, 1f)
            )
        )
    }
}
