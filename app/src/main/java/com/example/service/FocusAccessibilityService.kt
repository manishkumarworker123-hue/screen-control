package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.data.database.AppDatabase
import com.example.data.models.FocusMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.interruption.FocusInterruptionActivity
import kotlinx.coroutines.*

class FocusAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var activeRestrictedPackages: Set<String> = emptySet()

        @Volatile
        var activeStudyAllowedPackages: Set<String> = emptySet()

        @Volatile
        var lastDetectedPackage: String = "None (Waiting for events)"

        fun updateRestrictedPackages(restricted: Set<String>, studyAllowed: Set<String> = emptySet()) {
            activeRestrictedPackages = restricted
            activeStudyAllowedPackages = studyAllowed
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private lateinit var prefsRepository: UserPreferencesRepository
    private lateinit var database: AppDatabase

    private var cachedRestrictedPackages: Set<String> = emptySet()
    private var cachedStudyAllowedPackages: Set<String> = emptySet()
    private var lastCacheRefreshTime = 0L
    private var lastInterceptionTime = 0L

    override fun onCreate() {
        super.onCreate()
        prefsRepository = UserPreferencesRepository(applicationContext)
        database = AppDatabase.getDatabase(applicationContext)
        refreshRestrictedPackages()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        refreshRestrictedPackages()
    }

    private fun refreshRestrictedPackages() {
        serviceScope.launch {
            try {
                val dbRestrictions = database.focusDao().getRestrictedApps()
                val studyAllowed = database.focusDao().getStudyAllowedApps()
                val restrictedSet = dbRestrictions.map { it.packageName }.toSet()
                val allowedSet = studyAllowed.map { it.packageName }.toSet()

                cachedRestrictedPackages = restrictedSet
                cachedStudyAllowedPackages = allowedSet
                activeRestrictedPackages = restrictedSet
                activeStudyAllowedPackages = allowedSet
                lastCacheRefreshTime = System.currentTimeMillis()
            } catch (e: Exception) {
                // Ignore query error
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_CLICKED
        ) {
            return
        }

        val targetPackage = event.packageName?.toString() ?: return
        lastDetectedPackage = targetPackage

        // Skip our own package, system UI, Android OS internals, and launcher
        if (targetPackage == packageName ||
            targetPackage == "android" ||
            targetPackage == "com.android.systemui" ||
            targetPackage.contains("launcher") ||
            targetPackage.contains("inputmethod")
        ) {
            return
        }

        val session = prefsRepository.loadActiveSession()
        if (!session.isActive || session.isPaused || session.isBreakActive) {
            return
        }

        val now = System.currentTimeMillis()
        if (now >= session.endTimeMillis) {
            return
        }

        // Periodically refresh cache or if empty
        if ((cachedRestrictedPackages.isEmpty() && activeRestrictedPackages.isEmpty()) || now - lastCacheRefreshTime > 3000L) {
            refreshRestrictedPackages()
        }

        val effectiveRestricted = if (activeRestrictedPackages.isNotEmpty()) activeRestrictedPackages else cachedRestrictedPackages
        val effectiveAllowed = if (activeStudyAllowedPackages.isNotEmpty()) activeStudyAllowedPackages else cachedStudyAllowedPackages

        val isRestricted = if (session.mode == FocusMode.STUDY) {
            if (effectiveAllowed.contains(targetPackage)) {
                false
            } else {
                effectiveRestricted.contains(targetPackage)
            }
        } else {
            effectiveRestricted.contains(targetPackage)
        }

        if (isRestricted) {
            // Debounce interception triggers by 600ms to avoid re-trigger loops
            if (now - lastInterceptionTime > 600L) {
                lastInterceptionTime = now
                triggerInterruption(targetPackage, session.endTimeMillis - now)
            }
        }
    }

    private fun triggerInterruption(targetPackage: String, remainingMillis: Long) {
        // First, redirect home to remove the restricted app from foreground
        try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (e: Exception) {
            // Ignore if home action fails
        }

        // Then launch the Focus Lock Interruption screen
        val intent = Intent(applicationContext, FocusInterruptionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FocusInterruptionActivity.EXTRA_BLOCKED_PACKAGE, targetPackage)
            putExtra(FocusInterruptionActivity.EXTRA_REMAINING_MILLIS, remainingMillis)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {
        // Accessibility interrupted
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
        serviceScope.cancel()
    }
}
