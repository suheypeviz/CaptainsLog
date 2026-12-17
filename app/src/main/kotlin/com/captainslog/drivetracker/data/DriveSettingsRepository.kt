package com.captainslog.drivetracker.data

import android.content.Context
import com.captainslog.drivetracker.model.AppLanguage
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.ThemeMode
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
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putString(KEY_LANGUAGE, next.language.name)
            .putFloat(KEY_TRAFFIC_THRESHOLD, next.trafficThresholdKmh.toFloat())
            .putFloat(KEY_SPEED_ALERT, next.speedLimitAlertKmh.toFloat())
            .putBoolean(KEY_ENABLE_ALERTS, next.enableSpeedAlerts)
            .putBoolean(KEY_ENABLE_ALERT_SOUND, next.enableSpeedAlertSound)
            .putFloat(KEY_FUEL_PER_100, next.fuelLitersPer100Km.toFloat())
            .putFloat(KEY_IDLE_FUEL_HR, next.idleFuelLitersPerHour.toFloat())
            .putFloat(KEY_VEHICLE_MASS_KG, next.vehicleMassKg.toFloat())
            .putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOnDuringDrive)
            .apply()
        _settings.value = next
    }

    private fun readFromPrefs(): DriveSettings {
        val themeRaw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val langRaw = prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name) ?: AppLanguage.SYSTEM.name
        return DriveSettings(
            themeMode = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.SYSTEM),
            language = runCatching { AppLanguage.valueOf(langRaw) }.getOrDefault(AppLanguage.SYSTEM),
            trafficThresholdKmh = prefs.getFloat(KEY_TRAFFIC_THRESHOLD, 3.5f).toDouble(),
            speedLimitAlertKmh = prefs.getFloat(KEY_SPEED_ALERT, 120.0f).toDouble(),
            enableSpeedAlerts = prefs.getBoolean(KEY_ENABLE_ALERTS, true),
            enableSpeedAlertSound = prefs.getBoolean(KEY_ENABLE_ALERT_SOUND, true),
            fuelLitersPer100Km = prefs.getFloat(KEY_FUEL_PER_100, 7.2f).toDouble(),
            idleFuelLitersPerHour = prefs.getFloat(KEY_IDLE_FUEL_HR, 0.85f).toDouble(),
            vehicleMassKg = prefs.getFloat(KEY_VEHICLE_MASS_KG, 1450.0f).toDouble(),
            keepScreenOnDuringDrive = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        )
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_TRAFFIC_THRESHOLD = "traffic_threshold_kmh"
        private const val KEY_SPEED_ALERT = "speed_alert_kmh"
        private const val KEY_ENABLE_ALERTS = "enable_speed_alerts"
        private const val KEY_ENABLE_ALERT_SOUND = "enable_speed_alert_sound"
        private const val KEY_FUEL_PER_100 = "fuel_l_per_100km"
        private const val KEY_IDLE_FUEL_HR = "idle_fuel_l_per_hr"
        private const val KEY_VEHICLE_MASS_KG = "vehicle_mass_kg"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    }
}
