package com.captainslog.drivetracker.model

import kotlinx.serialization.Serializable

@Serializable
enum class DriveStatus {
    IDLE,
    MOVING,
    IN_TRAFFIC,
    PAUSED,
}

@Serializable
enum class TripCategory(val label: String) {
    COMMUTE("Commute"),
    CITY("City"),
    HIGHWAY("Highway"),
    ROAD_TRIP("Road Trip"),
    WORK("Work"),
}

@Serializable
enum class DriveEventType(val label: String) {
    TRAFFIC_STOP("Traffic Stop"),
    HARD_BRAKE("Hard Brake"),
    RAPID_ACCEL("Rapid Accel"),
    OVERSPEED("Speed Alert"),
}

@Serializable
data class GpsSample(
    val latitude: Double,
    val longitude: Double,
    val timestampMs: Long,
    val reportedSpeedMps: Float? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val bearingDegrees: Float? = null,
)

@Serializable
data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val timestampMs: Long,
    val altitudeMeters: Double? = null,
    val isTrafficStop: Boolean = false,
    val isOverspeed: Boolean = false,
)

@Serializable
data class DriveEvent(
    val type: DriveEventType,
    val timestampMs: Long,
    val speedKmh: Double,
    val latitude: Double,
    val longitude: Double,
    val detail: String,
)

@Serializable
data class DriveSettings(
    val trafficThresholdKmh: Double = 3.5,
    val speedLimitAlertKmh: Double = 120.0,
    val enableSpeedAlerts: Boolean = true,
    val fuelLitersPer100Km: Double = 7.2,
    val idleFuelLitersPerHour: Double = 0.85,
    val keepScreenOnDuringDrive: Boolean = true,
)

@Serializable
data class LiveDriveSnapshot(
    val status: DriveStatus = DriveStatus.IDLE,
    val isSimulation: Boolean = false,
    val startTimeMs: Long = 0L,
    val currentSpeedKmh: Double = 0.0,
    val headingDegrees: Float? = null,
    val gpsAccuracyMeters: Float? = null,
    val distanceKm: Double = 0.0,
    val activeDriveDurationMs: Long = 0L,
    val trafficStoppedDurationMs: Long = 0L,
    val pausedDurationMs: Long = 0L,
    val movingAvgSpeedKmh: Double = 0.0,
    val overallAvgSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val minMovingSpeedKmh: Double? = null,
    val trafficStopCount: Int = 0,
    val hardBrakeCount: Int = 0,
    val rapidAccelCount: Int = 0,
    val overspeedDurationMs: Long = 0L,
    val isCurrentlyOverspeed: Boolean = false,
    val smoothnessScore: Int = 100,
    val estimatedFuelLiters: Double = 0.0,
    val trafficIdleFuelLiters: Double = 0.0,
    val routePoints: List<RoutePoint> = emptyList(),
    val events: List<DriveEvent> = emptyList(),
) {
    val totalTrackedDurationMs: Long
        get() = activeDriveDurationMs + trafficStoppedDurationMs

    val trafficSharePercent: Int
        get() {
            val total = totalTrackedDurationMs
            return if (total <= 0L) 0 else ((trafficStoppedDurationMs * 100.0) / total).toInt().coerceIn(0, 100)
        }

    val isRecordingOrPaused: Boolean
        get() = status != DriveStatus.IDLE
}

@Serializable
data class TripRecord(
    val id: Long = 0L,
    val title: String,
    val category: TripCategory = TripCategory.COMMUTE,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val distanceKm: Double,
    val activeDriveDurationMs: Long,
    val trafficStoppedDurationMs: Long,
    val pausedDurationMs: Long = 0L,
    val movingAvgSpeedKmh: Double,
    val overallAvgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val minMovingSpeedKmh: Double?,
    val trafficStopCount: Int,
    val hardBrakeCount: Int,
    val rapidAccelCount: Int,
    val overspeedDurationMs: Long = 0L,
    val smoothnessScore: Int = 100,
    val estimatedFuelLiters: Double = 0.0,
    val trafficIdleFuelLiters: Double = 0.0,
    val isSimulated: Boolean = false,
    val routePoints: List<RoutePoint> = emptyList(),
    val events: List<DriveEvent> = emptyList(),
) {
    val totalTrackedDurationMs: Long
        get() = activeDriveDurationMs + trafficStoppedDurationMs

    val trafficSharePercent: Int
        get() {
            val total = totalTrackedDurationMs
            return if (total <= 0L) 0 else ((trafficStoppedDurationMs * 100.0) / total).toInt().coerceIn(0, 100)
        }
}

data class LifetimeInsights(
    val tripCount: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val totalActiveDriveMs: Long = 0L,
    val totalTrafficMs: Long = 0L,
    val totalTrafficStops: Int = 0,
    val avgMovingSpeedKmh: Double = 0.0,
    val avgOverallSpeedKmh: Double = 0.0,
    val allTimeMaxSpeedKmh: Double = 0.0,
    val lowestMovingSpeedKmh: Double? = null,
    val avgSmoothnessScore: Int = 100,
    val totalFuelLiters: Double = 0.0,
    val totalTrafficFuelLiters: Double = 0.0,
    val distanceByCategory: Map<TripCategory, Double> = emptyMap(),
) {
    val trafficSharePercent: Int
        get() {
            val total = totalActiveDriveMs + totalTrafficMs
            return if (total <= 0L) 0 else ((totalTrafficMs * 100.0) / total).toInt().coerceIn(0, 100)
        }
}
