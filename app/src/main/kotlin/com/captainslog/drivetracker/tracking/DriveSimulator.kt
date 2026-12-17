package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.GpsSample
import kotlin.math.sin

/**
 * Generates realistic 1 Hz GPS fixes simulating a city-to-highway drive with
 * acceleration phases, red-light traffic stops, highway cruising, and turns.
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

    fun nextSample(nowMs: Long): GpsSample {
        val cycleTick = stepIndex % 96
        val targetSpeedKmh = when (cycleTick) {
            in 0..5 -> 18.0 + cycleTick * 5.5 // Launch onto city avenue (18..45 km/h)
            in 6..15 -> 48.0 + 4.0 * sin(cycleTick * 0.6) // City cruise (~44..52 km/h)
            in 16..24 -> 0.0 // Red-light traffic stop #1 (9 seconds stopped)
            in 25..31 -> 22.0 + (cycleTick - 25) * 9.5 // Merge ramp acceleration
            in 32..54 -> 96.0 + 14.0 * sin((cycleTick - 32) * 0.35) // Highway cruise (82..110 km/h)
            in 55..62 -> 126.0 // Brief highway pass above 120 km/h speed alert
            in 63..66 -> maxOf(8.0, currentSpeedKmh - 26.0) // Brisk off-ramp braking
            in 67..76 -> 1.2 // Congestion crawl / stop #2 in traffic
            else -> 38.0 + 10.0 * sin(cycleTick * 0.4) // Arterial road cruise
        }

        // Smooth speed transition
        currentSpeedKmh = when {
            targetSpeedKmh < 2.5 && currentSpeedKmh < 10.0 -> targetSpeedKmh
            targetSpeedKmh > currentSpeedKmh -> minOf(targetSpeedKmh, currentSpeedKmh + 12.5)
            else -> maxOf(targetSpeedKmh, currentSpeedKmh - 14.0)
        }

        // Curve the road gently so the route map looks natural and scenic
        val turnRate = when (cycleTick) {
            in 10..14 -> 7.5
            in 26..31 -> -9.0
            in 45..52 -> 4.2
            in 63..67 -> 11.0
            in 80..86 -> -6.5
            else -> 1.1 * sin(stepIndex * 0.18)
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

        stepIndex++
        return GpsSample(
            latitude = currentLat,
            longitude = currentLon,
            timestampMs = nowMs,
            reportedSpeedMps = speedMps.toFloat(),
            accuracyMeters = 4.5f,
            altitudeMeters = 42.0 + 8.0 * sin(stepIndex * 0.07),
            bearingDegrees = currentBearing.toFloat(),
        )
    }
}
