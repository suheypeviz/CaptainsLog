package com.captainslog.drivetracker

import android.app.Application
import com.captainslog.drivetracker.data.DriveSettingsRepository
import com.captainslog.drivetracker.data.SettingsStore
import com.captainslog.drivetracker.data.TripDatabaseHelper
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.service.DriveSessionController
import com.captainslog.drivetracker.tracking.GMeterSensorManager

class AppContainer(app: Application) {
    val tripDatabaseHelper = TripDatabaseHelper(app)
    val tripRepository = TripRepository(tripDatabaseHelper)
    val settingsStore: SettingsStore = DriveSettingsRepository(app)
    val gMeterSensorManager = GMeterSensorManager(app)
    val sessionController = DriveSessionController(
        appContext = app,
        tripRepository = tripRepository,
        settingsStore = settingsStore,
        gMeterManager = gMeterSensorManager,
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
