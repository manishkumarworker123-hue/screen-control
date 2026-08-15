package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.database.AppDatabase
import com.example.data.models.FocusMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SCHEDULED_START = "com.example.focuslock.ACTION_SCHEDULED_START"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_SCHEDULE_NAME = "extra_schedule_name"
        const val EXTRA_DURATION_MINS = "extra_duration_mins"
        const val EXTRA_MODE = "extra_mode"
        const val NOTIFICATION_ID_SCHEDULE = 2001
    }

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleName = intent.getStringExtra(EXTRA_SCHEDULE_NAME) ?: "Scheduled Focus"
        val durationMins = intent.getIntExtra(EXTRA_DURATION_MINS, 25)
        val modeStr = intent.getStringExtra(EXTRA_MODE) ?: FocusMode.STANDARD.name
        val mode = try { FocusMode.valueOf(modeStr) } catch (e: Exception) { FocusMode.STANDARD }

        val prefsRepo = UserPreferencesRepository(context)
        val active = prefsRepo.loadActiveSession()

        if (!active.isActive) {
            // Post reminder notification allowing user to immediately start or view
            val mainIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("NAV_START_SCHEDULED", true)
                putExtra("SCHEDULE_DURATION", durationMins)
                putExtra("SCHEDULE_MODE", mode.name)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                scheduleName.hashCode(),
                mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, FocusForegroundService.CHANNEL_ID_REMINDER)
                .setSmallIcon(R.drawable.ic_focus_lock_logo)
                .setContentTitle("⏰ Focus Schedule: $scheduleName")
                .setContentText("It's time for your $durationMins-minute ${mode.title} session. Tap to begin!")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .build()

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_SCHEDULE, notification)
        }
    }
}
