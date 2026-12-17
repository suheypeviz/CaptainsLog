package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.DriveEvent
import com.captainslog.drivetracker.model.DriveEventType
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /** Great-circle Haversine distance between two coordinates in meters. */
    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0).pow(2) +
            cos(radLat1) * cos(radLat2) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    /** Initial compass bearing (0..360 degrees) from point 1 to point 2. */
    fun bearingDegrees(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = Math.toDegrees(atan2(y, x))
        return (((theta + 360.0) % 360.0)).toFloat()
    }

    /** Projects a coordinate from an origin given bearing (degrees) and distance (meters). */
    fun offsetCoordinate(
        lat: Double,
        lon: Double,
        bearingDeg: Double,
        distanceMeters: Double,
    ): Pair<Double, Double> {
        val angularDist = distanceMeters / EARTH_RADIUS_METERS
        val brng = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(lat)
        val lon1 = Math.toRadians(lon)

        val lat2 = asin(
            (sin(lat1) * cos(angularDist) + cos(lat1) * sin(angularDist) * cos(brng))
                .coerceIn(-1.0, 1.0)
        )
        val lon2 = lon1 + atan2(
            sin(brng) * sin(angularDist) * cos(lat1),
            cos(angularDist) - sin(lat1) * sin(lat2),
        )
        return Math.toDegrees(lat2) to Math.toDegrees(lon2)
    }

    fun cardinalDirection(degrees: Float?): String {
        if (degrees == null || degrees.isNaN()) return "--"
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((degrees % 360f) + 360f) % 360f
        val idx = ((normalized + 22.5f) / 45f).toInt() % 8
        return dirs[idx]
    }
}

/**
 * Deterministic, pure-Kotlin telemetry accumulator for an active drive session.
 *
 * Handles:
 * - Distance accumulation (km) with stationary GPS jitter rejection
 * - Active drive time vs. traffic/stopped time classification
 * - Moving average speed, overall average speed, max speed, and min moving speed
 * - Distinct traffic stop counting with hysteresis so brief threshold wobbles don't double-count
 * - Smoothness events (hard braking, rapid acceleration, overspeed alerts) & fuel estimates
 */
class DriveMetricsAccumulator(
    private val maxAcceptedAccuracyMeters: Float = 48f,
    private val maxPlausibleSpeedKmh: Double = 320.0,
    private val hardBrakeThresholdKmhPerSec: Double = -10.5,
    private val rapidAccelThresholdKmhPerSec: Double = 10.5,
    private val maxStoredRoutePoints: Int = 2_400,
) {
    private var isActiveSession: Boolean = false
    private var isPaused: Boolean = false
    private var isSimulation: Boolean = false
    private var startTimeMs: Long = 0L
    private var lastClockTickMs: Long = 0L

    private var distanceMeters: Double = 0.0
    private var activeDriveDurationMs: Long = 0L
    private var trafficStoppedDurationMs: Long = 0L
    private var pausedDurationMs: Long = 0L
    private var overspeedDurationMs: Long = 0L

    private var currentSpeedKmh: Double = 0.0
    private var headingDegrees: Float? = null
    private var gpsAccuracyMeters: Float? = null
    private var maxSpeedKmh: Double = 0.0
    private var minMovingSpeedKmh: Double? = null

    private var hasMovedInSession: Boolean = false
    private var currentlyInTrafficStop: Boolean = false
    private var continuousStoppedMs: Long = 0L
    private var continuousMovingMs: Long = 0L
    private var trafficStopCount: Int = 0

    private var hardBrakeCount: Int = 0
    private var rapidAccelCount: Int = 0
    private var lastAccelEventMs: Long = 0L
    private var lastBrakeEventMs: Long = 0L
    private var lastOverspeedEventMs: Long = 0L

    private var lastSample: GpsSample? = null
    private var lastDistanceAnchor: GpsSample? = null
    private var lastSpeedForDeltaKmh: Double? = null
    private var lastSpeedTimestampMs: Long = 0L

    private val routePoints = ArrayList<RoutePoint>()
    private val events = ArrayList<DriveEvent>()

    fun start(nowMs: Long, simulated: Boolean = false) {
        reset()
        isActiveSession = true
        isPaused = false
        isSimulation = simulated
        startTimeMs = nowMs
        lastClockTickMs = nowMs
    }

    fun pause(nowMs: Long, settings: DriveSettings) {
        if (!isActiveSession || isPaused) return
        advanceDurations(nowMs, settings)
        isPaused = true
        currentSpeedKmh = 0.0
        lastSpeedForDeltaKmh = null
    }

    fun resume(nowMs: Long) {
        if (!isActiveSession || !isPaused) return
        advancePausedDuration(nowMs)
        isPaused = false
        lastClockTickMs = nowMs
        lastSample = null
        lastDistanceAnchor = null
        lastSpeedForDeltaKmh = null
    }

    fun reset() {
        isActiveSession = false
        isPaused = false
        isSimulation = false
        startTimeMs = 0L
        lastClockTickMs = 0L
        distanceMeters = 0.0
        activeDriveDurationMs = 0L
        trafficStoppedDurationMs = 0L
        pausedDurationMs = 0L
        overspeedDurationMs = 0L
        currentSpeedKmh = 0.0
        headingDegrees = null
        gpsAccuracyMeters = null
        maxSpeedKmh = 0.0
        minMovingSpeedKmh = null
        hasMovedInSession = false
        currentlyInTrafficStop = false
        continuousStoppedMs = 0L
        continuousMovingMs = 0L
        trafficStopCount = 0
        hardBrakeCount = 0
        rapidAccelCount = 0
        lastAccelEventMs = 0L
        lastBrakeEventMs = 0L
        lastOverspeedEventMs = 0L
        lastSample = null
        lastDistanceAnchor = null
        lastSpeedForDeltaKmh = null
        lastSpeedTimestampMs = 0L
        routePoints.clear()
        events.clear()
    }

    /**
     * Advances live timers between GPS fixes (e.g., from a 1 Hz UI/foreground ticker).
     * If no GPS update has arrived for > 6 seconds while supposedly moving, decays speed safely.
     */
    fun onTick(nowMs: Long, settings: DriveSettings): LiveDriveSnapshot {
        if (!isActiveSession) return LiveDriveSnapshot()
        if (isPaused) {
            advancePausedDuration(nowMs)
            return snapshot(settings)
        }
        val prevSample = lastSample
        if (prevSample != null && nowMs - prevSample.timestampMs > 6_500L && currentSpeedKmh > 0.0) {
            currentSpeedKmh = (currentSpeedKmh * 0.5).let { if (it < 1.0) 0.0 else it }
        }
        advanceDurations(nowMs, settings)
        return snapshot(settings)
    }

    /** Processes a new GPS fix and updates distance, speeds, traffic state, and driving events. */
    fun onGpsSample(sample: GpsSample, settings: DriveSettings): LiveDriveSnapshot {
        if (!isActiveSession) return LiveDriveSnapshot()
        gpsAccuracyMeters = sample.accuracyMeters

        if (isPaused) {
            advancePausedDuration(sample.timestampMs)
            return snapshot(settings)
        }

        // Reject noisy fixes with very poor horizontal accuracy
        if (sample.accuracyMeters != null && sample.accuracyMeters > maxAcceptedAccuracyMeters) {
            advanceDurations(sample.timestampMs, settings)
            return snapshot(settings)
        }

        val prev = lastSample
        if (prev != null && sample.timestampMs < prev.timestampMs) {
            return snapshot(settings)
        }

        var derivedSpeedKmh = sample.reportedSpeedMps?.takeIf { it >= 0f }?.let { it * 3.6 }
        var segmentMetersFromAnchor = 0.0

        val anchor = lastDistanceAnchor
        if (anchor != null && sample.timestampMs > anchor.timestampMs) {
            segmentMetersFromAnchor = GeoMath.haversineMeters(
                anchor.latitude,
                anchor.longitude,
                sample.latitude,
                sample.longitude,
            )
            val dtAnchorSec = (sample.timestampMs - anchor.timestampMs) / 1000.0
            val impliedAnchorSpeedKmh = if (dtAnchorSec > 0.0) {
                (segmentMetersFromAnchor / dtAnchorSec) * 3.6
            } else {
                0.0
            }

            // Reject impossible GPS jump/teleport glitches
            if (impliedAnchorSpeedKmh > maxPlausibleSpeedKmh) {
                return snapshot(settings)
            }

            if (derivedSpeedKmh == null && prev != null && sample.timestampMs > prev.timestampMs) {
                val stepMeters = GeoMath.haversineMeters(
                    prev.latitude,
                    prev.longitude,
                    sample.latitude,
                    sample.longitude,
                )
                val stepSec = (sample.timestampMs - prev.timestampMs) / 1000.0
                derivedSpeedKmh = if (stepSec > 0.0) (stepMeters / stepSec) * 3.6 else 0.0
            }
        }

        val effectiveSpeedKmh = (derivedSpeedKmh ?: 0.0).coerceAtLeast(0.0)

        // Advance time buckets up to sample.timestampMs using the new effective speed
        currentSpeedKmh = effectiveSpeedKmh
        advanceDurations(sample.timestampMs, settings, sample)

        // Update heading from hardware bearing or coordinate movement
        if (sample.bearingDegrees != null && effectiveSpeedKmh >= settings.trafficThresholdKmh) {
            headingDegrees = sample.bearingDegrees
        } else if (anchor != null && segmentMetersFromAnchor >= 4.0) {
            headingDegrees = GeoMath.bearingDegrees(
                anchor.latitude,
                anchor.longitude,
                sample.latitude,
                sample.longitude,
            )
        }

        // Accumulate distance only when moving OR when displacement clearly exceeds stationary GPS jitter
        val jitterFloorMeters = max(12.0, ((sample.accuracyMeters ?: 6f) * 1.5f).toDouble())
        if (anchor == null) {
            lastDistanceAnchor = sample
        } else if (
            effectiveSpeedKmh >= settings.trafficThresholdKmh ||
            segmentMetersFromAnchor >= jitterFloorMeters
        ) {
            distanceMeters += segmentMetersFromAnchor
            lastDistanceAnchor = sample
        }

        // Update max speed and minimum moving speed
        val isMovingNow = effectiveSpeedKmh >= settings.trafficThresholdKmh
        if (isMovingNow) {
            hasMovedInSession = true
            if (effectiveSpeedKmh > maxSpeedKmh) {
                maxSpeedKmh = effectiveSpeedKmh
            }
            // Record min moving speed once vehicle is genuinely underway (avoid single sub-second startup sample)
            if (continuousMovingMs >= 1_000L || minMovingSpeedKmh == null) {
                minMovingSpeedKmh = minMovingSpeedKmh?.let { min(it, effectiveSpeedKmh) } ?: effectiveSpeedKmh
            }
        }

        // Detect acceleration / braking events
        val prevSpeed = lastSpeedForDeltaKmh
        if (prevSpeed != null && sample.timestampMs > lastSpeedTimestampMs) {
            val dtSec = (sample.timestampMs - lastSpeedTimestampMs) / 1000.0
            if (dtSec in 0.4..5.0) {
                val accelKmhPerSec = (effectiveSpeedKmh - prevSpeed) / dtSec
                if (
                    accelKmhPerSec <= hardBrakeThresholdKmhPerSec &&
                    sample.timestampMs - lastBrakeEventMs >= 4_000L
                ) {
                    hardBrakeCount++
                    lastBrakeEventMs = sample.timestampMs
                    recordEvent(
                        DriveEvent(
                            type = DriveEventType.HARD_BRAKE,
                            timestampMs = sample.timestampMs,
                            speedKmh = effectiveSpeedKmh,
                            latitude = sample.latitude,
                            longitude = sample.longitude,
                            detail = "Decelerated ${"%.1f".format(-accelKmhPerSec)} km/h/s",
                        )
                    )
                } else if (
                    accelKmhPerSec >= rapidAccelThresholdKmhPerSec &&
                    sample.timestampMs - lastAccelEventMs >= 4_000L
                ) {
                    rapidAccelCount++
                    lastAccelEventMs = sample.timestampMs
                    recordEvent(
                        DriveEvent(
                            type = DriveEventType.RAPID_ACCEL,
                            timestampMs = sample.timestampMs,
                            speedKmh = effectiveSpeedKmh,
                            latitude = sample.latitude,
                            longitude = sample.longitude,
                            detail = "Accelerated +${"%.1f".format(accelKmhPerSec)} km/h/s",
                        )
                    )
                }
            }
        }
        lastSpeedForDeltaKmh = effectiveSpeedKmh
        lastSpeedTimestampMs = sample.timestampMs

        val isOverspeed = settings.enableSpeedAlerts && effectiveSpeedKmh > settings.speedLimitAlertKmh
        if (isOverspeed && sample.timestampMs - lastOverspeedEventMs >= 15_000L) {
            lastOverspeedEventMs = sample.timestampMs
            recordEvent(
                DriveEvent(
                    type = DriveEventType.OVERSPEED,
                    timestampMs = sample.timestampMs,
                    speedKmh = effectiveSpeedKmh,
                    latitude = sample.latitude,
                    longitude = sample.longitude,
                    detail = "Reached ${"%.0f".format(effectiveSpeedKmh)} km/h (limit ${"%.0f".format(settings.speedLimitAlertKmh)})",
                )
            )
        }

        appendRoutePoint(
            RoutePoint(
                latitude = sample.latitude,
                longitude = sample.longitude,
                speedKmh = effectiveSpeedKmh,
                timestampMs = sample.timestampMs,
                altitudeMeters = sample.altitudeMeters,
                isTrafficStop = !isMovingNow,
                isOverspeed = isOverspeed,
            )
        )

        lastSample = sample
        return snapshot(settings)
    }

    fun finish(
        nowMs: Long,
        title: String,
        category: TripCategory,
        settings: DriveSettings,
    ): TripRecord? {
        if (!isActiveSession) return null
        if (isPaused) {
            advancePausedDuration(nowMs)
        } else {
            advanceDurations(nowMs, settings)
        }
        val snap = snapshot(settings)
        val record = TripRecord(
            title = title.ifBlank { "Drive" },
            category = category,
            startTimeMs = startTimeMs,
            endTimeMs = max(nowMs, startTimeMs),
            distanceKm = snap.distanceKm,
            activeDriveDurationMs = snap.activeDriveDurationMs,
            trafficStoppedDurationMs = snap.trafficStoppedDurationMs,
            pausedDurationMs = snap.pausedDurationMs,
            movingAvgSpeedKmh = snap.movingAvgSpeedKmh,
            overallAvgSpeedKmh = snap.overallAvgSpeedKmh,
            maxSpeedKmh = snap.maxSpeedKmh,
            minMovingSpeedKmh = snap.minMovingSpeedKmh,
            trafficStopCount = snap.trafficStopCount,
            hardBrakeCount = snap.hardBrakeCount,
            rapidAccelCount = snap.rapidAccelCount,
            overspeedDurationMs = snap.overspeedDurationMs,
            smoothnessScore = snap.smoothnessScore,
            estimatedFuelLiters = snap.estimatedFuelLiters,
            trafficIdleFuelLiters = snap.trafficIdleFuelLiters,
            isSimulated = snap.isSimulation,
            routePoints = snap.routePoints,
            events = snap.events,
        )
        reset()
        return record
    }

    fun snapshot(settings: DriveSettings): LiveDriveSnapshot {
        if (!isActiveSession) return LiveDriveSnapshot()
        val distKm = distanceMeters / 1000.0
        val movingHours = activeDriveDurationMs / 3_600_000.0
        val totalHours = (activeDriveDurationMs + trafficStoppedDurationMs) / 3_600_000.0

        val movingAvg = if (movingHours > 0.0001) {
            (distKm / movingHours).coerceAtMost(maxPlausibleSpeedKmh)
        } else {
            0.0
        }
        val overallAvg = if (totalHours > 0.0001) {
            (distKm / totalHours).coerceAtMost(maxPlausibleSpeedKmh)
        } else {
            0.0
        }

        val isMovingNow = currentSpeedKmh >= settings.trafficThresholdKmh
        val status = when {
            isPaused -> DriveStatus.PAUSED
            isMovingNow -> DriveStatus.MOVING
            else -> DriveStatus.IN_TRAFFIC
        }

        val drivingFuel = (distKm / 100.0) * settings.fuelLitersPer100Km
        val idleFuel = (trafficStoppedDurationMs / 3_600_000.0) * settings.idleFuelLitersPerHour
        val totalFuel = drivingFuel + idleFuel

        val overspeedMinutes = overspeedDurationMs / 60_000.0
        val penalty = (hardBrakeCount * 6) + (rapidAccelCount * 4) + (overspeedMinutes * 5.0).roundToInt()
        val smoothness = (100 - penalty).coerceIn(35, 100)

        return LiveDriveSnapshot(
            status = status,
            isSimulation = isSimulation,
            startTimeMs = startTimeMs,
            currentSpeedKmh = if (isPaused) 0.0 else currentSpeedKmh,
            headingDegrees = headingDegrees,
            gpsAccuracyMeters = gpsAccuracyMeters,
            distanceKm = distKm,
            activeDriveDurationMs = activeDriveDurationMs,
            trafficStoppedDurationMs = trafficStoppedDurationMs,
            pausedDurationMs = pausedDurationMs,
            movingAvgSpeedKmh = movingAvg,
            overallAvgSpeedKmh = overallAvg,
            maxSpeedKmh = maxSpeedKmh,
            minMovingSpeedKmh = minMovingSpeedKmh,
            trafficStopCount = trafficStopCount,
            hardBrakeCount = hardBrakeCount,
            rapidAccelCount = rapidAccelCount,
            overspeedDurationMs = overspeedDurationMs,
            isCurrentlyOverspeed = !isPaused && settings.enableSpeedAlerts && currentSpeedKmh > settings.speedLimitAlertKmh,
            smoothnessScore = smoothness,
            estimatedFuelLiters = totalFuel,
            trafficIdleFuelLiters = idleFuel,
            routePoints = routePoints.toList(),
            events = events.toList(),
        )
    }

    private fun advancePausedDuration(nowMs: Long) {
        if (nowMs > lastClockTickMs) {
            pausedDurationMs += (nowMs - lastClockTickMs)
            lastClockTickMs = nowMs
        }
    }

    private fun advanceDurations(
        nowMs: Long,
        settings: DriveSettings,
        sampleForEvent: GpsSample? = null,
    ) {
        val dtMs = nowMs - lastClockTickMs
        if (dtMs <= 0L) return
        lastClockTickMs = nowMs

        val isMovingNow = currentSpeedKmh >= settings.trafficThresholdKmh
        if (isMovingNow) {
            activeDriveDurationMs += dtMs
            continuousMovingMs += dtMs
            continuousStoppedMs = 0L
            if (continuousMovingMs >= 2_500L) {
                currentlyInTrafficStop = false
            }
            if (settings.enableSpeedAlerts && currentSpeedKmh > settings.speedLimitAlertKmh) {
                overspeedDurationMs += dtMs
            }
        } else {
            trafficStoppedDurationMs += dtMs
            continuousStoppedMs += dtMs
            continuousMovingMs = 0L

            // Count a distinct traffic stop once vehicle was moving previously and stops for >= 2.5s
            if (hasMovedInSession && !currentlyInTrafficStop && continuousStoppedMs >= 2_500L) {
                currentlyInTrafficStop = true
                trafficStopCount++
                val anchor = sampleForEvent ?: lastSample
                if (anchor != null) {
                    recordEvent(
                        DriveEvent(
                            type = DriveEventType.TRAFFIC_STOP,
                            timestampMs = nowMs,
                            speedKmh = currentSpeedKmh,
                            latitude = anchor.latitude,
                            longitude = anchor.longitude,
                            detail = "Traffic stop #$trafficStopCount",
                        )
                    )
                }
            }
        }
    }

    private fun appendRoutePoint(point: RoutePoint) {
        val last = routePoints.lastOrNull()
        if (last != null) {
            val dt = point.timestampMs - last.timestampMs
            val movedMeters = GeoMath.haversineMeters(
                last.latitude,
                last.longitude,
                point.latitude,
                point.longitude,
            )
            // Keep state-change points, points >= 2s apart, or >= 5m apart
            if (
                dt < 1_500L &&
                movedMeters < 5.0 &&
                last.isTrafficStop == point.isTrafficStop &&
                last.isOverspeed == point.isOverspeed
            ) {
                return
            }
        }
        if (routePoints.size >= maxStoredRoutePoints) {
            // Downsample older points evenly by removing every second interior point
            val compacted = ArrayList<RoutePoint>(maxStoredRoutePoints / 2 + 2)
            routePoints.forEachIndexed { idx, pt ->
                if (idx == 0 || idx == routePoints.lastIndex || idx % 2 == 0) {
                    compacted.add(pt)
                }
            }
            routePoints.clear()
            routePoints.addAll(compacted)
        }
        routePoints.add(point)
    }

    private fun recordEvent(event: DriveEvent) {
        if (events.size >= 200) {
            events.removeAt(0)
        }
        events.add(event)
    }
}
