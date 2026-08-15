package com.example.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.database.FocusDao
import com.example.data.database.FocusScheduleEntity
import com.example.service.FocusAlarmReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar

class ScheduleRepository(
    private val context: Context,
    private val focusDao: FocusDao
) {
    val allSchedulesFlow: Flow<List<FocusScheduleEntity>> = focusDao.getAllSchedulesFlow()

    suspend fun addSchedule(
        name: String,
        daysOfWeekCsv: String,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        mode: String = "STANDARD",
        restrictedAppsCsv: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val schedule = FocusScheduleEntity(
            name = name,
            daysOfWeekCsv = daysOfWeekCsv,
            startHour = startHour,
            startMinute = startMinute,
            durationMinutes = durationMinutes,
            mode = mode,
            isEnabled = true,
            restrictedAppsCsv = restrictedAppsCsv
        )
        val id = focusDao.insertSchedule(schedule)
        scheduleAlarm(schedule.copy(id = id))
        id
    }

    suspend fun updateSchedule(schedule: FocusScheduleEntity) = withContext(Dispatchers.IO) {
        focusDao.updateSchedule(schedule)
        if (schedule.isEnabled) {
            scheduleAlarm(schedule)
        } else {
            cancelAlarm(schedule.id)
        }
    }

    suspend fun toggleSchedule(schedule: FocusScheduleEntity, isEnabled: Boolean) = withContext(Dispatchers.IO) {
        val updated = schedule.copy(isEnabled = isEnabled)
        focusDao.updateSchedule(updated)
        if (isEnabled) {
            scheduleAlarm(updated)
        } else {
            cancelAlarm(updated.id)
        }
    }

    suspend fun deleteSchedule(schedule: FocusScheduleEntity) = withContext(Dispatchers.IO) {
        cancelAlarm(schedule.id)
        focusDao.deleteSchedule(schedule)
    }

    private fun scheduleAlarm(schedule: FocusScheduleEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val daysList = schedule.daysOfWeekCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
        if (daysList.isEmpty()) return

        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_WEEK)
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(Calendar.MINUTE)

        var daysToAdd = -1
        for (i in 0..7) {
            val targetCal = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
            val dayOfWeek = targetCal.get(Calendar.DAY_OF_WEEK)
            // In Android Calendar: Sunday = 1, Monday = 2, Tuesday = 3, Wednesday = 4, Thursday = 5, Friday = 6, Saturday = 7
            // Convert to 1..7 (Mon..Sun)
            val mappedDay = if (dayOfWeek == Calendar.SUNDAY) 7 else dayOfWeek - 1
            if (daysList.contains(mappedDay)) {
                if (i == 0) {
                    if (schedule.startHour > currentHour || (schedule.startHour == currentHour && schedule.startMinute > currentMinute)) {
                        daysToAdd = 0
                        break
                    }
                } else {
                    daysToAdd = i
                    break
                }
            }
        }

        if (daysToAdd >= 0) {
            val triggerCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, daysToAdd)
                set(Calendar.HOUR_OF_DAY, schedule.startHour)
                set(Calendar.MINUTE, schedule.startMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val intent = Intent(context, FocusAlarmReceiver::class.java).apply {
                action = FocusAlarmReceiver.ACTION_SCHEDULED_START
                putExtra(FocusAlarmReceiver.EXTRA_SCHEDULE_ID, schedule.id)
                putExtra(FocusAlarmReceiver.EXTRA_SCHEDULE_NAME, schedule.name)
                putExtra(FocusAlarmReceiver.EXTRA_DURATION_MINS, schedule.durationMinutes)
                putExtra(FocusAlarmReceiver.EXTRA_MODE, schedule.mode)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                schedule.id.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerCal.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        triggerCal.timeInMillis,
                        pendingIntent
                    )
                }
            } catch (e: SecurityException) {
                // If exact alarm permission not granted, fallback to set()
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerCal.timeInMillis, pendingIntent)
            }
        }
    }

    private fun cancelAlarm(scheduleId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, FocusAlarmReceiver::class.java).apply {
            action = FocusAlarmReceiver.ACTION_SCHEDULED_START
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
