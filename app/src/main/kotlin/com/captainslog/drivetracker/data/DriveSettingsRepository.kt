package com.captainslog.drivetracker.data

import android.content.Context
import com.captainslog.drivetracker.model.DriveSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SettingsStore {
    val settings: StateFlow<DriveSettings>
    fun update(transform: (DriveSettings) -> DriveSettings)
}

class InMemorySettingsStore(initial: DriveSettings = DriveSettings()) : SettingsStore {
    private val _settings = MutableStateFlow(initial)
    override val settings: StateFlow<DriveSettings> = _settings.asStateFlow()

    override fun update(transform: (DriveSettings) -> DriveSettings) {
        _settings.value = transform(_settings.value)
    }
}

class DriveSettingsRepository(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("captains_log_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readFromPrefs())
    override val settings: StateFlow<DriveSettings> = _settings.asStateFlow()

    override fun update(transform: (DriveSettings) -> DriveSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putFloat(KEY_TRAFFIC_THRESHOLD, next.trafficThresholdKmh.toFloat())
            .putFloat(KEY_SPEED_ALERT, next.speedLimitAlertKmh.toFloat())
            .putBoolean(KEY_ENABLE_ALERTS, next.enableSpeedAlerts)
            .putFloat(KEY_FUEL_PER_100, next.fuelLitersPer100Km.toFloat())
            .putFloat(KEY_IDLE_FUEL_HR, next.idleFuelLitersPerHour.toFloat())
            .putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOnDuringDrive)
            .apply()
        _settings.value = next
    }

    private fun readFromPrefs(): DriveSettings = DriveSettings(
        trafficThresholdKmh = prefs.getFloat(KEY_TRAFFIC_THRESHOLD, 3.5f).toDouble(),
        speedLimitAlertKmh = prefs.getFloat(KEY_SPEED_ALERT, 120.0f).toDouble(),
        enableSpeedAlerts = prefs.getBoolean(KEY_ENABLE_ALERTS, true),
        fuelLitersPer100Km = prefs.getFloat(KEY_FUEL_PER_100, 7.2f).toDouble(),
        idleFuelLitersPerHour = prefs.getFloat(KEY_IDLE_FUEL_HR, 0.85f).toDouble(),
        keepScreenOnDuringDrive = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
    )

    companion object {
        private const val KEY_TRAFFIC_THRESHOLD = "traffic_threshold_kmh"
        private const val KEY_SPEED_ALERT = "speed_alert_kmh"
        private const val KEY_ENABLE_ALERTS = "enable_speed_alerts"
        private const val KEY_FUEL_PER_100 = "fuel_l_per_100km"
        private const val KEY_IDLE_FUEL_HR = "idle_fuel_l_per_hr"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    }
}
