package com.captainslog.drivetracker

import android.app.Application
import com.captainslog.drivetracker.data.DriveSettingsRepository
import com.captainslog.drivetracker.data.SettingsStore
import com.captainslog.drivetracker.data.TripDatabaseHelper
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.service.DriveSessionController

class AppContainer(app: Application) {
    val tripDatabaseHelper = TripDatabaseHelper(app)
    val tripRepository = TripRepository(tripDatabaseHelper)
    val settingsStore: SettingsStore = DriveSettingsRepository(app)
    val sessionController = DriveSessionController(
        appContext = app,
        tripRepository = tripRepository,
        settingsStore = settingsStore,
    )
}

class CaptainsLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
