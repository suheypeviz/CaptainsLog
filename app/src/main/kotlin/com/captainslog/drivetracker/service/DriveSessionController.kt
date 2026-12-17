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
import com.captainslog.drivetracker.audio.ChimeSynthesizer
import com.captainslog.drivetracker.audio.SpeedAlertSoundGate
import com.captainslog.drivetracker.data.SettingsStore
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.PerformanceBenchmarks
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.tracking.CircuitTrackSimulator
import com.captainslog.drivetracker.tracking.DriveMetricsAccumulator
import com.captainslog.drivetracker.tracking.DriveSimulator
import com.captainslog.drivetracker.tracking.GMeterSensorManager
import com.captainslog.drivetracker.tracking.LapTimerEngine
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
    val gMeterManager: GMeterSensorManager = GMeterSensorManager(appContext),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val accumulator = DriveMetricsAccumulator()
    private val lapTimerEngine = LapTimerEngine()
    private val speedSoundGate = SpeedAlertSoundGate()
    private val lock = Any()

    private val _liveSnapshot = MutableStateFlow(LiveDriveSnapshot())
    val liveSnapshot: StateFlow<LiveDriveSnapshot> = _liveSnapshot.asStateFlow()

    private val _trackSnapshot = MutableStateFlow(TrackSessionSnapshot())
    val trackSnapshot: StateFlow<TrackSessionSnapshot> = _trackSnapshot.asStateFlow()

    val gForce: StateFlow<GForceSnapshot> = gMeterManager.gForce

    private val _lastCompletedTrip = MutableStateFlow<TripRecord?>(null)
    val lastCompletedTrip: StateFlow<TripRecord?> = _lastCompletedTrip.asStateFlow()

    private var driveTickerJob: Job? = null
    private var trackTickerJob: Job? = null
    private var trackClockJob: Job? = null
    private var simulator: DriveSimulator? = null
    private var circuitSimulator: CircuitTrackSimulator? = null
    private var activeLocationListener: LocationListener? = null

    init {
        gMeterManager.startHardwareListening()
    }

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

    fun calibrateGMeter() {
        gMeterManager.calibrateMount()
    }

    fun resetPerformanceRuns() {
        synchronized(lock) {
            accumulator.resetPerformanceRuns()
            gMeterManager.resetPeaks()
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }
    }

    fun playTestSpeedChime() {
        ChimeSynthesizer.playSpeedLimitChime()
    }

    fun startRealDrive(): Boolean {
        if (!hasLocationPermission()) return false
        stopTrackSessionInternal(saveTrip = false)
        startSessionInternal(simulated = false)
        startForegroundServiceIfPermitted()
        return true
    }

    fun startSimulatedDrive() {
        stopTrackSessionInternal(saveTrip = false)
        startSessionInternal(simulated = true)
        if (hasLocationPermission()) {
            startForegroundServiceIfPermitted()
        }
    }

    fun pauseDrive() {
        synchronized(lock) {
            accumulator.pause(System.currentTimeMillis(), settingsStore.settings.value)
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }
    }

    fun resumeDrive() {
        synchronized(lock) {
            accumulator.resume(System.currentTimeMillis())
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }
    }

    fun finishDrive(
        customTitle: String? = null,
        category: TripCategory = TripCategory.COMMUTE,
    ) {
        stopLocationUpdates()
        driveTickerJob?.cancel()
        driveTickerJob = null
        simulator = null
        speedSoundGate.reset()
        gMeterManager.setSimulationMode(false)
        gMeterManager.startHardwareListening()
        stopForegroundServiceSafe()

        val nowMs = System.currentTimeMillis()
        val defaultTitle = customTitle?.takeIf { it.isNotBlank() } ?: buildDefaultTripTitle(nowMs)
        val completed = synchronized(lock) {
            val trip = accumulator.finish(
                nowMs = nowMs,
                title = defaultTitle,
                category = category,
                settings = settingsStore.settings.value,
                gForce = gForce.value,
            )
            _liveSnapshot.value = LiveDriveSnapshot(gForce = gForce.value)
            trip
        }

        if (completed != null && (completed.totalTrackedDurationMs >= 2_000L || completed.distanceKm > 0.01)) {
            scope.launch {
                val saved = tripRepository.saveTrip(completed)
                _lastCompletedTrip.value = saved
            }
        }
    }

    // --- Track Mode & Start/Finish Lap Gate ---

    @SuppressLint("MissingPermission")
    fun setTrackStartGateHere(): Boolean {
        val nowMs = System.currentTimeMillis()
        synchronized(lock) {
            if (lapTimerEngine.setGateFromLatestPosition(nowMs)) {
                _trackSnapshot.value = lapTimerEngine.snapshot(nowMs)
                return true
            }
        }
        // Try last known hardware location if available
        if (hasLocationPermission()) {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
            ).firstNotNullOfOrNull { p -> runCatching { lm?.getLastKnownLocation(p) }.getOrNull() }
            if (loc != null) {
                synchronized(lock) {
                    lapTimerEngine.setStartFinishGate(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        headingDegrees = if (loc.hasBearing()) loc.bearing else 0f,
                        nowMs = nowMs,
                    )
                    _trackSnapshot.value = lapTimerEngine.snapshot(nowMs)
                }
                return true
            }
        }
        return false
    }

    fun clearTrackGate() {
        synchronized(lock) {
            lapTimerEngine.clearGate()
            _trackSnapshot.value = lapTimerEngine.snapshot()
        }
    }

    fun resetTrackLaps() {
        synchronized(lock) {
            lapTimerEngine.resetLaps()
            accumulator.resetPerformanceRuns()
            gMeterManager.resetPeaks()
            _trackSnapshot.value = lapTimerEngine.snapshot()
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }
    }

    fun startRealTrackSession(): Boolean {
        if (!hasLocationPermission()) return false
        if (_liveSnapshot.value.isRecordingOrPaused) {
            finishDrive()
        }
        stopTrackJobs()
        gMeterManager.setSimulationMode(false)
        gMeterManager.resetPeaks()
        gMeterManager.startHardwareListening()

        val nowMs = System.currentTimeMillis()
        synchronized(lock) {
            accumulator.start(nowMs, simulated = false)
            lapTimerEngine.startSession(simulated = false)
            _trackSnapshot.value = lapTimerEngine.snapshot(nowMs)
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }

        registerHardwareLocationUpdates(forwardToTrackEngine = true)
        startHighFrequencyLapClock()
        startForegroundServiceIfPermitted()
        return true
    }

    fun startSimulatedTrackSession() {
        if (_liveSnapshot.value.isRecordingOrPaused) {
            finishDrive()
        }
        stopLocationUpdates()
        stopTrackJobs()

        val sim = CircuitTrackSimulator()
        circuitSimulator = sim
        gMeterManager.setSimulationMode(true)
        gMeterManager.resetPeaks()

        val nowMs = System.currentTimeMillis()
        synchronized(lock) {
            accumulator.start(nowMs, simulated = true)
            if (lapTimerEngine.snapshot(nowMs).gate == null) {
                val g = sim.defaultStartGate
                lapTimerEngine.setStartFinishGate(
                    latitude = g.latitude,
                    longitude = g.longitude,
                    headingDegrees = g.headingDegrees,
                    nowMs = nowMs,
                    gateWidthMeters = g.gateWidthMeters,
                )
            }
            lapTimerEngine.startSession(simulated = true)
            _trackSnapshot.value = lapTimerEngine.snapshot(nowMs)
        }

        // First perform a brief standing 0-100 launch into the circuit entry!
        trackTickerJob = scope.launch {
            var launchPhaseStep = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val settings = settingsStore.settings.value
                if (launchPhaseStep < 14) {
                    // 14 * 250ms = 3.5s launch from 0 -> 118 km/h!
                    val launchKmh = (launchPhaseStep * 9.2).coerceAtMost(120.0)
                    val gLong = if (launchPhaseStep == 0) 0.0 else 0.68
                    gMeterManager.feedSimulatedG(0.04, gLong)
                    val gate = sim.defaultStartGate
                    val sample = GpsSample(
                        latitude = gate.latitude - 0.0012 + (launchPhaseStep * 0.00007),
                        longitude = gate.longitude - 0.0006,
                        timestampMs = now,
                        reportedSpeedMps = (launchKmh / 3.6).toFloat(),
                        accuracyMeters = 3f,
                        bearingDegrees = gate.headingDegrees,
                    )
                    synchronized(lock) {
                        val live = accumulator.onGpsSample(sample, settings, gForce.value)
                        _liveSnapshot.value = live
                    }
                    launchPhaseStep++
                } else {
                    val tick = sim.nextTick(now, dtSec = 0.25)
                    gMeterManager.feedSimulatedG(tick.lateralG, tick.longitudinalG)
                    val crossing = synchronized(lock) {
                        val live = accumulator.onGpsSample(tick.sample, settings, gForce.value)
                        _liveSnapshot.value = live
                        val (trackSnap, crossEv) = lapTimerEngine.onGpsSample(
                            sample = tick.sample,
                            combinedG = gForce.value.combinedG,
                        )
                        _trackSnapshot.value = trackSnap
                        checkSpeedLimitChime(live.currentSpeedKmh, now)
                        crossEv
                    }
                    if (crossing != null && settings.enableSpeedAlertSound) {
                        ChimeSynthesizer.playLapChime(crossing.isNewPersonalBest)
                    }
                }
                delay(250L)
            }
        }
        startHighFrequencyLapClock()
    }

    fun stopTrackSession(saveToLogbook: Boolean = true) {
        stopTrackSessionInternal(saveTrip = saveToLogbook)
    }

    private fun stopTrackSessionInternal(saveTrip: Boolean) {
        val wasTrackActive = _trackSnapshot.value.isActive
        if (!wasTrackActive) return

        stopLocationUpdates()
        stopTrackJobs()
        circuitSimulator = null
        gMeterManager.setSimulationMode(false)
        gMeterManager.startHardwareListening()
        stopForegroundServiceSafe()

        val nowMs = System.currentTimeMillis()
        val trackSummary = synchronized(lock) {
            lapTimerEngine.stopSession()
            val tSnap = lapTimerEngine.snapshot(nowMs)
            _trackSnapshot.value = tSnap
            val trip = accumulator.finish(
                nowMs = nowMs,
                title = "Track Session (${tSnap.laps.size} laps)",
                category = TripCategory.TRACK_DAY,
                settings = settingsStore.settings.value,
                gForce = gForce.value,
                completedLapsCount = tSnap.laps.size,
                bestLapMs = tSnap.bestLapMs,
            )
            _liveSnapshot.value = LiveDriveSnapshot(gForce = gForce.value)
            trip
        }

        if (saveTrip && trackSummary != null && (trackSummary.distanceKm >= 0.1 || trackSummary.completedLapsCount > 0)) {
            scope.launch {
                val saved = tripRepository.saveTrip(trackSummary)
                _lastCompletedTrip.value = saved
            }
        }
    }

    private fun startHighFrequencyLapClock() {
        trackClockJob?.cancel()
        trackClockJob = scope.launch {
            while (isActive) {
                delay(80L)
                val now = System.currentTimeMillis()
                synchronized(lock) {
                    if (_trackSnapshot.value.isActive) {
                        _trackSnapshot.value = lapTimerEngine.snapshot(now)
                    }
                }
            }
        }
    }

    private fun stopTrackJobs() {
        trackTickerJob?.cancel()
        trackTickerJob = null
        trackClockJob?.cancel()
        trackClockJob = null
    }

    fun clearCompletedTripBanner() {
        _lastCompletedTrip.value = null
    }

    val livePerformance: PerformanceBenchmarks
        get() = _liveSnapshot.value.performance

    private fun startSessionInternal(simulated: Boolean) {
        stopLocationUpdates()
        driveTickerJob?.cancel()
        speedSoundGate.reset()
        gMeterManager.resetPeaks()

        val nowMs = System.currentTimeMillis()
        synchronized(lock) {
            accumulator.start(nowMs = nowMs, simulated = simulated)
            _liveSnapshot.value = accumulator.snapshot(settingsStore.settings.value, gForce.value)
        }

        if (simulated) {
            gMeterManager.setSimulationMode(true)
            val sim = DriveSimulator()
            simulator = sim
            driveTickerJob = scope.launch {
                while (isActive) {
                    val now = System.currentTimeMillis()
                    val settings = settingsStore.settings.value
                    val currentStatus = _liveSnapshot.value.status
                    val snap = synchronized(lock) {
                        if (currentStatus == DriveStatus.PAUSED) {
                            gMeterManager.feedSimulatedG(0.0, 0.0)
                            accumulator.onTick(now, settings, gForce.value)
                        } else {
                            val tick = sim.nextTick(now)
                            gMeterManager.feedSimulatedG(tick.lateralG, tick.longitudinalG)
                            val updated = accumulator.onGpsSample(tick.sample, settings, gForce.value)
                            checkSpeedLimitChime(updated.currentSpeedKmh, now)
                            updated
                        }
                    }
                    _liveSnapshot.value = snap
                    delay(1_000L)
                }
            }
        } else {
            simulator = null
            gMeterManager.setSimulationMode(false)
            gMeterManager.startHardwareListening()
            registerHardwareLocationUpdates(forwardToTrackEngine = false)
            driveTickerJob = scope.launch {
                while (isActive) {
                    delay(1_000L)
                    val snap = synchronized(lock) {
                        accumulator.onTick(
                            System.currentTimeMillis(),
                            settingsStore.settings.value,
                            gForce.value,
                        )
                    }
                    _liveSnapshot.value = snap
                }
            }
        }
    }

    private fun checkSpeedLimitChime(speedKmh: Double, nowMs: Long) {
        val s = settingsStore.settings.value
        val trigger = speedSoundGate.shouldTrigger(
            speedKmh = speedKmh,
            limitKmh = s.speedLimitAlertKmh,
            alertsEnabled = s.enableSpeedAlerts,
            soundEnabled = s.enableSpeedAlertSound,
            nowMs = nowMs,
        )
        if (trigger) {
            ChimeSynthesizer.playSpeedLimitChime()
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerHardwareLocationUpdates(forwardToTrackEngine: Boolean) {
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

            val settings = settingsStore.settings.value
            val crossing = synchronized(lock) {
                val snap = accumulator.onGpsSample(sample, settings, gForce.value)
                _liveSnapshot.value = snap
                checkSpeedLimitChime(snap.currentSpeedKmh, ts)
                if (forwardToTrackEngine) {
                    val (tSnap, crossEv) = lapTimerEngine.onGpsSample(sample, gForce.value.combinedG)
                    _trackSnapshot.value = tSnap
                    crossEv
                } else {
                    null
                }
            }
            if (crossing != null && settings.enableSpeedAlertSound) {
                ChimeSynthesizer.playLapChime(crossing.isNewPersonalBest)
            }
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

        val minTimeMs = if (forwardToTrackEngine) 200L else 1_000L
        for (provider in providers) {
            runCatching {
                locationManager.requestLocationUpdates(
                    provider,
                    minTimeMs,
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
