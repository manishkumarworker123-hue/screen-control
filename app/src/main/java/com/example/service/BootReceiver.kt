package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.database.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = UserPreferencesRepository(context)
            val active = prefs.loadActiveSession()

            // If an active session was running before reboot, check if still within time
            if (active.isActive) {
                val now = System.currentTimeMillis()
                if (now < active.endTimeMillis) {
                    val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                        action = FocusForegroundService.ACTION_START
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                } else {
                    prefs.clearActiveSession()
                }
            }

            // Reschedule any enabled schedules
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getDatabase(context)
                val scheduleRepo = ScheduleRepository(context, db.focusDao())
                val enabled = db.focusDao().getEnabledSchedules()
                for (s in enabled) {
                    scheduleRepo.updateSchedule(s)
                }
            }
        }
    }
}
