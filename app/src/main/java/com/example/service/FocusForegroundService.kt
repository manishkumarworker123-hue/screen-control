package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.database.AppDatabase
import com.example.data.models.ActiveSessionState
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FocusRepository
import com.example.ui.interruption.FocusInterruptionActivity
import kotlinx.coroutines.*
import java.util.Locale

class FocusForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var tickerJob: Job? = null
    private var lastWatchdogInterceptionTime = 0L

    private lateinit var prefsRepository: UserPreferencesRepository
    private lateinit var focusRepository: FocusRepository
    private lateinit var notificationManager: NotificationManager

    companion object {
        const val CHANNEL_ID_ACTIVE = "focus_lock_active_session_channel"
        const val CHANNEL_ID_REMINDER = "focus_lock_reminders_channel"
        const val NOTIFICATION_ID_ACTIVE = 1001
        const val NOTIFICATION_ID_COMPLETE = 1002

        const val ACTION_START = "com.example.focuslock.ACTION_START"
        const val ACTION_PAUSE = "com.example.focuslock.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.focuslock.ACTION_RESUME"
        const val ACTION_START_BREAK = "com.example.focuslock.ACTION_START_BREAK"
        const val ACTION_STOP = "com.example.focuslock.ACTION_STOP"
    }

    override fun onCreate() {
        super.onCreate()
        prefsRepository = UserPreferencesRepository(applicationContext)
        val database = AppDatabase.getDatabase(applicationContext)
        focusRepository = FocusRepository(applicationContext, database.focusDao(), prefsRepository)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START, ACTION_RESUME, ACTION_START_BREAK -> {
                startForeground(NOTIFICATION_ID_ACTIVE, buildActiveNotification("Starting focus session...", 0L))
                startTicker()
            }
            ACTION_PAUSE -> {
                val current = prefsRepository.loadActiveSession()
                val remaining = (current.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                updateNotification("Session Paused", remaining)
                stopTicker()
            }
            ACTION_STOP -> {
                stopTicker()
                stopForeground(true)
                stopSelf()
            }
            else -> {
                val current = prefsRepository.loadActiveSession()
                if (current.isActive) {
                    startForeground(NOTIFICATION_ID_ACTIVE, buildActiveNotification("Focus Lock Active", 0L))
                    startTicker()
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val session = prefsRepository.loadActiveSession()
                if (!session.isActive) {
                    stopForeground(true)
                    stopSelf()
                    break
                }

                if (session.isPaused) {
                    delay(1000L)
                    continue
                }

                val now = System.currentTimeMillis()
                val remainingMillis = session.endTimeMillis - now

                if (remainingMillis <= 0) {
                    // Session Completed!
                    handleSessionComplete(session.isBreakActive)
                    break
                } else {
                    val statusText = if (session.isBreakActive) {
                        "Break Time (${formatTime(remainingMillis)} remaining)"
                    } else {
                        "Focus Active • ${session.restrictedAppsCount} apps restricted"
                    }
                    updateNotification(statusText, remainingMillis)

                    // Dual-layer watchdog: check top foreground app via UsageStats if permission granted
                    checkForegroundAppRestrictions(session, now)
                }

                delay(1000L)
            }
        }
    }

    private fun checkForegroundAppRestrictions(session: ActiveSessionState, now: Long) {
        if (session.isPaused || session.isBreakActive || !session.isActive) return
        if (now >= session.endTimeMillis) return
        if (!PermissionHelper.isUsageAccessGranted(applicationContext)) return

        try {
            val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
            val endTime = System.currentTimeMillis()
            val beginTime = endTime - 4000L
            val usageEvents = usageStatsManager.queryEvents(beginTime, endTime)
            val event = UsageEvents.Event()
            var topPackage: String? = null

            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                ) {
                    topPackage = event.packageName
                }
            }

            if (topPackage != null &&
                topPackage != packageName &&
                topPackage != "android" &&
                topPackage != "com.android.systemui" &&
                !topPackage.contains("launcher") &&
                !topPackage.contains("inputmethod")
            ) {
                FocusAccessibilityService.lastDetectedPackage = topPackage
                val isRestricted = FocusAccessibilityService.activeRestrictedPackages.contains(topPackage)
                if (isRestricted) {
                    if (now - lastWatchdogInterceptionTime > 1500L) {
                        lastWatchdogInterceptionTime = now
                        val remainingMillis = (session.endTimeMillis - now).coerceAtLeast(0L)
                        val intent = Intent(applicationContext, FocusInterruptionActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(FocusInterruptionActivity.EXTRA_BLOCKED_PACKAGE, topPackage)
                            putExtra(FocusInterruptionActivity.EXTRA_REMAINING_MILLIS, remainingMillis)
                        }
                        startActivity(intent)
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore usage stats query errors
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private suspend fun handleSessionComplete(wasBreak: Boolean) {
        val session = prefsRepository.loadActiveSession()
        focusRepository.completeSession()

        // Notification Chime & Vibration
        if (prefsRepository.getSoundEnabled()) {
            try {
                val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(applicationContext, notificationUri)
                ringtone.play()
            } catch (e: Exception) {
                // Ignore ringtone error
            }
        }

        if (prefsRepository.getVibrationEnabled()) {
            try {
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 300), -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(500)
                }
            } catch (e: Exception) {
                // Ignore vibration error
            }
        }

        // Show completion notification
        showCompletionNotification(wasBreak, session.targetDurationMinutes)

        stopForeground(true)
        stopSelf()
    }

    private fun updateNotification(statusText: String, remainingMillis: Long) {
        val notification = buildActiveNotification(statusText, remainingMillis)
        notificationManager.notify(NOTIFICATION_ID_ACTIVE, notification)
    }

    private fun buildActiveNotification(statusText: String, remainingMillis: Long): Notification {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endIntent = Intent(this, FocusForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val endPendingIntent = PendingIntent.getService(
            this,
            1,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedTime = formatTime(remainingMillis)

        return NotificationCompat.Builder(this, CHANNEL_ID_ACTIVE)
            .setSmallIcon(R.drawable.ic_focus_lock_logo)
            .setContentTitle(if (remainingMillis > 0) "$formattedTime Remaining" else "Focus Lock Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "End Session", endPendingIntent)
            .build()
    }

    private fun showCompletionNotification(wasBreak: Boolean, durationMinutes: Int) {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            2,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (wasBreak) "🎉 Break Complete!" else "🎉 Focus Session Complete!"
        val message = if (wasBreak) "Ready to resume your next focus session?" else "You focused for $durationMinutes minutes. Great work protecting your time!"

        val notification = NotificationCompat.Builder(this, CHANNEL_ID_REMINDER)
            .setSmallIcon(R.drawable.ic_focus_lock_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID_COMPLETE, notification)
    }

    private fun formatTime(millis: Long): String {
        val totalSecs = (millis.coerceAtLeast(0L)) / 1000L
        val hours = totalSecs / 3600
        val minutes = (totalSecs % 3600) / 60
        val seconds = totalSecs % 60

        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val activeChannel = NotificationChannel(
                CHANNEL_ID_ACTIVE,
                getString(R.string.notification_channel_active_session),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_active_session_desc)
                setShowBadge(false)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_ID_REMINDER,
                getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_reminders_desc)
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(activeChannel)
            notificationManager.createNotificationChannel(reminderChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopTicker()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
