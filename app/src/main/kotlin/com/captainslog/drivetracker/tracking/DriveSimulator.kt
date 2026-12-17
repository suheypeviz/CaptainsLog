package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.GpsSample
import kotlin.math.sin

/**
 * Generates realistic 1 Hz GPS fixes + synthetic cornering/braking G-forces simulating
 * a city-to-highway drive with DFCO coasting glides, red-light traffic stops, a 0-100 pull,
 * and highway cruising.
 */
class DriveSimulator(
    startLat: Double = 41.0082,
    startLon: Double = 28.9784,
) {
    private var currentLat = startLat
    private var currentLon = startLon
    private var currentBearing = 42.0
    private var stepIndex = 0
    private var currentSpeedKmh = 0.0

    data class SimTick(
        val sample: GpsSample,
        val lateralG: Double,
        val longitudinalG: Double,
    )

    fun nextTick(nowMs: Long): SimTick {
        val cycleTick = stepIndex % 104
        val targetSpeedKmh = when (cycleTick) {
            in 0..5 -> 20.0 + cycleTick * 6.0 // Launch onto avenue
            in 6..15 -> 58.0 + 4.0 * sin(cycleTick * 0.6) // Aero sweet-spot cruise (~54..62 km/h)
            in 16..21 -> maxOf(14.0, currentSpeedKmh - 4.2) // Gentle DFCO coasting glide!
            in 22..29 -> 0.0 // Red-light traffic stop #1
            in 30..37 -> (cycleTick - 29) * 14.5 // Brisk 0-100+ highway ramp pull!
            in 38..56 -> 98.0 + 12.0 * sin((cycleTick - 38) * 0.35) // Highway cruise
            in 57..62 -> 126.0 // Brief highway pass above 120 km/h speed alert (triggers chime!)
            in 63..69 -> maxOf(52.0, currentSpeedKmh - 5.0) // Long DFCO coast down off-ramp
            in 70..73 -> maxOf(4.0, currentSpeedKmh - 18.0) // Firm brake
            in 74..82 -> 0.8 // Congestion crawl / stop #2 in traffic
            else -> 62.0 + 6.0 * sin(cycleTick * 0.4) // Sweet-spot boulevard cruise
        }

        val prevSpeed = currentSpeedKmh
        currentSpeedKmh = when {
            targetSpeedKmh < 2.5 && currentSpeedKmh < 10.0 -> targetSpeedKmh
            targetSpeedKmh > currentSpeedKmh -> minOf(targetSpeedKmh, currentSpeedKmh + 14.8)
            cycleTick in 16..21 || cycleTick in 63..69 -> maxOf(targetSpeedKmh, currentSpeedKmh - 4.4)
            else -> maxOf(targetSpeedKmh, currentSpeedKmh - 15.5)
        }

        val turnRate = when (cycleTick) {
            in 10..14 -> 8.5
            in 30..35 -> -10.0
            in 45..52 -> 5.0
            in 65..70 -> 12.0
            in 84..90 -> -7.5
            else -> 1.4 * sin(stepIndex * 0.2)
        }
        if (currentSpeedKmh >= 3.0) {
            currentBearing = (currentBearing + turnRate + 360.0) % 360.0
        }

        val speedMps = currentSpeedKmh / 3.6
        if (speedMps > 0.25) {
            val (nextLat, nextLon) = GeoMath.offsetCoordinate(
                lat = currentLat,
                lon = currentLon,
                bearingDeg = currentBearing,
                distanceMeters = speedMps * 1.0,
            )
            currentLat = nextLat
            currentLon = nextLon
        }

        val longG = (((currentSpeedKmh - prevSpeed) / 3.6) / 9.80665).coerceIn(-1.1, 0.9)
        val latG = ((speedMps * Math.toRadians(turnRate)) / 9.80665).coerceIn(-0.95, 0.95)

        stepIndex++
        return SimTick(
            sample = GpsSample(
                latitude = currentLat,
                longitude = currentLon,
                timestampMs = nowMs,
                reportedSpeedMps = speedMps.toFloat(),
                accuracyMeters = 4.2f,
                altitudeMeters = 42.0 + 8.0 * sin(stepIndex * 0.07),
                bearingDegrees = currentBearing.toFloat(),
            ),
            lateralG = latG,
            longitudinalG = longG,
        )
    }

    fun nextSample(nowMs: Long): GpsSample = nextTick(nowMs).sample
}
