package com.captainslog.drivetracker.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.captainslog.drivetracker.data.SettingsStore
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.tracking.DriveMetricsAccumulator
import com.captainslog.drivetracker.tracking.DriveSimulator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class DriveSessionController(
    private val appContext: Context,
    private val tripRepository: TripRepository,
    private val settingsStore: SettingsStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val accumulator = DriveMetricsAccumulator()
    private val lock = Any()

    private val _liveSnapshot = MutableStateFlow(LiveDriveSnapshot())
    val liveSnapshot: StateFlow<LiveDriveSnapshot> = _liveSnapshot.asStateFlow()

    private val _lastCompletedTrip = MutableStateFlow<TripRecord?>(null)
    val lastCompletedTrip: StateFlow<TripRecord?> = _lastCompletedTrip.asStateFlow()

    private var tickerJob: Job? = null
    private var simulator: DriveSimulator? = null
    private var activeLocationListener: LocationListener? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun startRealDrive(): Boolean {
        if (!hasLocationPermission()) return false
        startSessionInternal(simulated = false)
        startForegroundServiceIfPermitted()
        return true
    }

    fun startSimulatedDrive() {
        startSessionInternal(simulated = true)
        if (hasLocationPermission()) {
            startForegroundServiceIfPermitted()
        }
    }

    fun pauseDrive() {
        synchronized(lock) {
            accumulator.pause(System.currentTimeMillis(), settingsStore.settings.value)
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value)
        }
    }

    fun resumeDrive() {
        synchronized(lock) {
            accumulator.resume(System.currentTimeMillis())
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value)
        }
    }

    fun finishDrive(
        customTitle: String? = null,
        category: TripCategory = TripCategory.COMMUTE,
    ) {
        stopLocationUpdates()
        tickerJob?.cancel()
        tickerJob = null
        simulator = null
        stopForegroundServiceSafe()

        val nowMs = System.currentTimeMillis()
        val defaultTitle = customTitle?.takeIf { it.isNotBlank() } ?: buildDefaultTripTitle(nowMs)
        val completed = synchronized(lock) {
            val trip = accumulator.finish(
                nowMs = nowMs,
                title = defaultTitle,
                category = category,
                settings = settingsStore.settings.value,
            )
            _liveSnapshot.value = LiveDriveSnapshot()
            trip
        }

        if (completed != null && (completed.totalTrackedDurationMs >= 2_000L || completed.distanceKm > 0.01)) {
            scope.launch {
                val saved = tripRepository.saveTrip(completed)
                _lastCompletedTrip.value = saved
            }
        }
    }

    fun clearCompletedTripBanner() {
        _lastCompletedTrip.value = null
    }

    private fun startSessionInternal(simulated: Boolean) {
        stopLocationUpdates()
        tickerJob?.cancel()

        val nowMs = System.currentTimeMillis()
        synchronized(lock) {
            accumulator.start(nowMs = nowMs, simulated = simulated)
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value)
        }

        if (simulated) {
            val sim = DriveSimulator()
            simulator = sim
            tickerJob = scope.launch {
                while (isActive) {
                    val now = System.currentTimeMillis()
                    val currentStatus = _liveSnapshot.value.status
                    val snap = synchronized(lock) {
                        if (currentStatus == DriveStatus.PAUSED) {
                            accumulator.onTick(now, settingsStore.settings.value)
                        } else {
                            val sample = sim.nextSample(now)
                            accumulator.onGpsSample(sample, settingsStore.settings.value)
                        }
                    }
                    _liveSnapshot.value = snap
                    delay(1_000L)
                }
            }
        } else {
            simulator = null
            registerHardwareLocationUpdates()
            tickerJob = scope.launch {
                while (isActive) {
                    delay(1_000L)
                    val snap = synchronized(lock) {
                        accumulator.onTick(System.currentTimeMillis(), settingsStore.settings.value)
                    }
                    _liveSnapshot.value = snap
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerHardwareLocationUpdates() {
        if (!hasLocationPermission()) return
        val locationManager =
            appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return

        var lastTimestampMs = 0L
        val listener = LocationListener { location: Location ->
            val ts = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
            if (ts <= lastTimestampMs) return@LocationListener
            lastTimestampMs = ts

            val sample = GpsSample(
                latitude = location.latitude,
                longitude = location.longitude,
                timestampMs = ts,
                reportedSpeedMps = if (location.hasSpeed()) location.speed else null,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                bearingDegrees = if (location.hasBearing()) location.bearing else null,
            )
            val snap = synchronized(lock) {
                accumulator.onGpsSample(sample, settingsStore.settings.value)
            }
            _liveSnapshot.value = snap
        }

        val providers = buildList {
            if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (isEmpty() && runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        for (provider in providers) {
            runCatching {
                locationManager.requestLocationUpdates(
                    provider,
                    1_000L,
                    0f,
                    listener,
                    Looper.getMainLooper(),
                )
            }
        }
        activeLocationListener = listener
    }

    private fun stopLocationUpdates() {
        val listener = activeLocationListener ?: return
        val locationManager =
            appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        runCatching { locationManager?.removeUpdates(listener) }
        activeLocationListener = null
    }

    private fun startForegroundServiceIfPermitted() {
        runCatching {
            val intent = Intent(appContext, DriveTrackingService::class.java).apply {
                action = DriveTrackingService.ACTION_START
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    private fun stopForegroundServiceSafe() {
        runCatching {
            appContext.stopService(Intent(appContext, DriveTrackingService::class.java))
        }
    }

    private fun buildDefaultTripTitle(timestampMs: Long): String {
        val zoned = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault())
        val period = when (zoned.hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..21 -> "Evening"
            else -> "Night"
        }
        val dayFmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())
        return "$period Drive (${dayFmt.format(zoned)})"
    }
}
