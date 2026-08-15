package com.example.ai

import android.content.Context
import com.example.BuildConfig
import com.example.data.models.StreakInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiFocusCoach(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun getFocusAdvice(
        todayMinutes: Int,
        todayCompletedSessions: Int,
        targetGoalMinutes: Int,
        streakInfo: StreakInfo
    ): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig::class.java.getField("GEMINI_API_KEY").get(null) as? String ?: ""
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val prompt = """
                    You are Focus Coach, a calm, friendly, and non-judgmental productivity companion for Focus Lock.
                    The user's local statistics today:
                    - Today's focused time: $todayMinutes minutes
                    - Completed sessions today: $todayCompletedSessions
                    - Daily goal: $targetGoalMinutes minutes
                    - Current streak: ${streakInfo.currentStreak} days
                    - Total lifetime focus: ${streakInfo.totalFocusMinutes} minutes across ${streakInfo.totalCompletedSessions} sessions.

                    Give 1-2 encouraging, concise, actionable sentences (maximum 35 words).
                    Do not diagnose medical conditions, do not mention ADHD, do not shame, do not use guilt.
                """.trimIndent()

                val jsonBody = JSONObject().apply {
                    val contents = JSONArray().apply {
                        put(JSONObject().apply {
                            val parts = JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", prompt)
                                })
                            }
                            put("parts", parts)
                        })
                    }
                    put("contents", contents)
                }

                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
                    .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                val response = httpClient.newCall(request).execute()
                if (response.isSuccessful) {
                    val respBody = response.body?.string() ?: ""
                    val root = JSONObject(respBody)
                    val candidates = root.optJSONArray("candidates")
                    val firstCandidate = candidates?.optJSONObject(0)
                    val content = firstCandidate?.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    val text = parts?.optJSONObject(0)?.optString("text")?.trim()
                    if (!text.isNullOrBlank()) {
                        return@withContext text
                    }
                }
            } catch (e: Exception) {
                // Fallback to local intelligent rules
            }
        }

        // Offline deterministic smart advice
        getOfflineSmartAdvice(todayMinutes, todayCompletedSessions, targetGoalMinutes, streakInfo)
    }

    private fun getOfflineSmartAdvice(
        todayMinutes: Int,
        todayCompletedSessions: Int,
        targetGoalMinutes: Int,
        streakInfo: StreakInfo
    ): String {
        return when {
            todayCompletedSessions >= 3 && todayMinutes >= targetGoalMinutes ->
                "You have met your daily goal with $todayCompletedSessions completed sessions! Remember to rest your eyes and celebrate your focus."
            todayCompletedSessions >= 3 ->
                "You've completed $todayCompletedSessions focus sessions today. A short restorative walk or hydration break before your next block may help."
            todayCompletedSessions == 1 || todayCompletedSessions == 2 ->
                "Great momentum today! You have accumulated $todayMinutes minutes of locked focus time."
            streakInfo.currentStreak >= 3 ->
                "You are on a ${streakInfo.currentStreak}-day focus streak. Consistent small steps lead to profound work."
            todayCompletedSessions == 0 ->
                "Starting is often the hardest step. Try a gentle 15 or 25-minute session to build initial momentum."
            else ->
                "Focus is a muscle that strengthens with patience. Choose your session duration and protect that time."
        }
    }
}
