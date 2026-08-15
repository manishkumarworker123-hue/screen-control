package com.example.data.models

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val totalTimeInForegroundMillis: Long,
    val totalMinutes: Int = (totalTimeInForegroundMillis / 60000L).toInt(),
    val percentageOfTotal: Float = 0f,
    val lastTimeUsed: Long = 0L,
    val isRestricted: Boolean = false,
    val category: AppCategory = AppCategory.OTHER
)
