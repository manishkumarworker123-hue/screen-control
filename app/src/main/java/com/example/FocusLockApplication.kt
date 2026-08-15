package com.example

import android.app.Application
import com.example.data.database.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AppRestrictionRepository
import com.example.data.repository.FocusRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.StatsRepository

class FocusLockApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var prefsRepository: UserPreferencesRepository
        private set

    lateinit var focusRepository: FocusRepository
        private set

    lateinit var appRestrictionRepository: AppRestrictionRepository
        private set

    lateinit var statsRepository: StatsRepository
        private set

    lateinit var scheduleRepository: ScheduleRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = AppDatabase.getDatabase(this)
        prefsRepository = UserPreferencesRepository(this)
        focusRepository = FocusRepository(this, database.focusDao(), prefsRepository)
        appRestrictionRepository = AppRestrictionRepository(this, database.focusDao())
        statsRepository = StatsRepository(this, database.focusDao())
        scheduleRepository = ScheduleRepository(this, database.focusDao())
    }

    companion object {
        lateinit var instance: FocusLockApplication
            private set
    }
}
