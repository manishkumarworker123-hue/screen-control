package com.example.util

import java.util.Locale

object ShareContentBuilder {

    fun formatDuration(minutes: Int): String {
        return if (minutes >= 60) {
            val h = minutes / 60
            val m = minutes % 60
            if (m > 0) "${h}h ${m}m" else if (h == 1) "1 hour" else "$h hours"
        } else {
            "$minutes minutes"
        }
    }

    fun buildSessionCompleteShareText(
        durationMinutes: Int,
        modeName: String = "Deep Focus",
        restrictedAppsCount: Int = 0
    ): String {
        val durationStr = formatDuration(durationMinutes)
        val modeDisplay = modeName.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        
        return StringBuilder().apply {
            append("🎯 Focus Lock\n\n")
            append("I just completed a $durationStr focus session with Focus Lock! 🔒\n\n")
            append("⏱️ Focus time: $durationStr\n")
            append("🎯 Session: $modeDisplay\n")
            if (restrictedAppsCount > 0) {
                append("📱 Apps restricted: $restrictedAppsCount\n")
            }
            append("\nProtect your focus. Get more done.")
        }.toString()
    }

    fun buildDailyProgressShareText(
        todayFocusedMinutes: Int,
        goalMinutes: Int,
        completedSessions: Int,
        streakDays: Int
    ): String {
        val todayStr = if (todayFocusedMinutes >= 60) {
            val h = todayFocusedMinutes / 60
            val m = todayFocusedMinutes % 60
            if (m > 0) "${h}h ${m}m" else "${h}h"
        } else {
            "${todayFocusedMinutes}m"
        }

        val goalStr = if (goalMinutes >= 60) {
            val h = goalMinutes / 60
            val m = goalMinutes % 60
            if (m > 0) "${h}h ${m}m" else "${h}h"
        } else {
            "${goalMinutes}m"
        }

        return StringBuilder().apply {
            append("🎯 My Focus Lock Progress\n\n")
            append("Today's focus:\n$todayStr\n\n")
            append("Goal:\n$goalStr\n\n")
            append("Sessions completed:\n$completedSessions\n\n")
            if (streakDays > 0) {
                append("🔥 Focus streak:\n$streakDays ${if (streakDays == 1) "day" else "days"}\n\n")
            }
            append("I'm protecting my focus time with Focus Lock.")
        }.toString()
    }

    fun buildStreakShareText(streakDays: Int): String {
        val dayLabel = if (streakDays == 1) "1 Day" else "$streakDays Day"
        return StringBuilder().apply {
            append("🔥 $dayLabel Focus Streak!\n\n")
            append("I've completed my focus sessions consistently for $streakDays ${if (streakDays == 1) "day" else "days"} using Focus Lock.\n\n")
            append("🎯 Protect your focus.\n")
            append("🔒 Focus Lock")
        }.toString()
    }

    fun buildAchievementShareText(title: String, description: String): String {
        return StringBuilder().apply {
            append("🏆 Achievement Unlocked: $title\n\n")
            append("$description 🎯\n\n")
            append("Protect your focus with Focus Lock.")
        }.toString()
    }

    fun buildSingleSessionShareText(
        focusedMinutes: Int,
        dateFormatted: String,
        modeName: String,
        restrictedAppsCount: Int
    ): String {
        val durationStr = formatDuration(focusedMinutes)
        val modeDisplay = modeName.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        return StringBuilder().apply {
            append("🎯 Focus Lock Session\n\n")
            append("I focused for $durationStr on $dateFormatted! 🔒\n\n")
            append("⏱️ Duration: $durationStr\n")
            append("🎯 Mode: $modeDisplay\n")
            if (restrictedAppsCount > 0) {
                append("📱 Apps restricted: $restrictedAppsCount\n")
            }
            append("\nProtect your focus. Get more done.")
        }.toString()
    }
}
