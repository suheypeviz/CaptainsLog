package com.captainslog.drivetracker.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class AppLanguage(val tag: String, val nativeName: String) {
    SYSTEM("", "System"),
    ENGLISH("en", "English"),
    TURKISH("tr", "Türkçe"),
    GERMAN("de", "Deutsch"),
    CHINESE("zh", "中文"),
}

@Serializable
enum class CockpitTelemetryLens {
    BALANCED,
    HYPERMILING,
    PETROLHEAD,
}

@Serializable
enum class DriveStatus {
    IDLE,
    MOVING,
    IN_TRAFFIC,
    PAUSED,
}

@Serializable
enum class TripCategory {
    COMMUTE,
    CITY,
    HIGHWAY,
    ROAD_TRIP,
    WORK,
    TRACK_DAY,
}

@Serializable
enum class DriveEventType {
    TRAFFIC_STOP,
    HARD_BRAKE,
    RAPID_ACCEL,
    OVERSPEED,
    LAP_COMPLETED,
    LAUNCH_0_100,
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
    val isCoasting: Boolean = false,
    val combinedG: Double = 0.0,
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val trafficThresholdKmh: Double = 3.5,
    val speedLimitAlertKmh: Double = 120.0,
    val enableSpeedAlerts: Boolean = true,
    val enableSpeedAlertSound: Boolean = true,
    val fuelLitersPer100Km: Double = 7.2,
    val idleFuelLitersPerHour: Double = 0.85,
    val vehicleMassKg: Double = 1450.0,
    val keepScreenOnDuringDrive: Boolean = true,
)

@Serializable
data class GForcePoint(
    val lateralG: Float,
    val longitudinalG: Float,
)

@Serializable
data class GForceSnapshot(
    val lateralG: Double = 0.0,       // +Right, -Left
    val longitudinalG: Double = 0.0,  // +Acceleration, -Braking
    val combinedG: Double = 0.0,
    val peakLeftG: Double = 0.0,
    val peakRightG: Double = 0.0,
    val peakAccelG: Double = 0.0,
    val peakBrakeG: Double = 0.0,
    val maxCombinedG: Double = 0.0,
    val isCalibrated: Boolean = false,
    val hasHardwareSensor: Boolean = true,
    val trail: List<GForcePoint> = emptyList(),
)

@Serializable
enum class EcoState {
    STANDBY,
    DFCO_COASTING,
    AERO_SWEET_SPOT,
    CRUISING,
    HEAVY_LOAD,
    HIGH_AERO_DRAG,
    TRAFFIC_IDLE,
}

@Serializable
data class HypermilingSnapshot(
    val instantFuelLPer100Km: Double = 0.0,
    val averageEffectiveLPer100Km: Double = 0.0,
    val rangePerLiterKm: Double = 0.0,
    val coastingDistanceKm: Double = 0.0,
    val coastingPercent: Int = 0,
    val brakingEnergyLostWh: Double = 0.0,
    val ecoScore: Int = 100,
    val ecoState: EcoState = EcoState.STANDBY,
)

@Serializable
data class PerformanceBenchmarks(
    val best0To60Sec: Double? = null,
    val best0To100Sec: Double? = null,
    val best80To120Sec: Double? = null,
    val best100To0Sec: Double? = null,
    val best100To0Meters: Double? = null,
    val bestQuarterMileSec: Double? = null,
    val bestQuarterMileTrapKmh: Double? = null,
    val currentEstimatedHp: Int = 0,
    val currentEstimatedKw: Int = 0,
    val peakEstimatedHp: Int = 0,
    val peakEstimatedKw: Int = 0,
    val isLaunchArmed: Boolean = true,
)

@Serializable
data class StartFinishGate(
    val latitude: Double,
    val longitude: Double,
    val headingDegrees: Float,
    val gateWidthMeters: Double = 28.0,
    val setAtTimestampMs: Long = 0L,
)

@Serializable
data class LapRecord(
    val lapNumber: Int,
    val lapDurationMs: Long,
    val deltaToBestMs: Long?,
    val sector1Ms: Long?,
    val sector2Ms: Long?,
    val sector3Ms: Long?,
    val maxSpeedKmh: Double,
    val avgSpeedKmh: Double,
    val peakG: Double,
    val distanceKm: Double,
    val isPersonalBest: Boolean = false,
)

@Serializable
data class TrackSessionSnapshot(
    val isActive: Boolean = false,
    val isSimulated: Boolean = false,
    val gate: StartFinishGate? = null,
    val hasCrossedStartGate: Boolean = false,
    val currentLapNumber: Int = 0,
    val currentLapElapsedMs: Long = 0L,
    val currentLapDistanceKm: Double = 0.0,
    val liveDeltaMs: Long? = null,
    val currentSector: Int = 1,
    val liveSector1Ms: Long? = null,
    val liveSector2Ms: Long? = null,
    val bestLapMs: Long? = null,
    val lastLapMs: Long? = null,
    val bestSector1Ms: Long? = null,
    val bestSector2Ms: Long? = null,
    val bestSector3Ms: Long? = null,
    val currentSpeedKmh: Double = 0.0,
    val sessionMaxSpeedKmh: Double = 0.0,
    val latestLatitude: Double? = null,
    val latestLongitude: Double? = null,
    val latestHeadingDegrees: Float? = null,
    val laps: List<LapRecord> = emptyList(),
    val circuitPoints: List<RoutePoint> = emptyList(),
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
    val hypermiling: HypermilingSnapshot = HypermilingSnapshot(),
    val performance: PerformanceBenchmarks = PerformanceBenchmarks(),
    val gForce: GForceSnapshot = GForceSnapshot(),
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
    val ecoScore: Int = 88,
    val coastingDistanceKm: Double = 0.0,
    val maxCombinedG: Double = 0.0,
    val peakEstimatedHp: Int = 0,
    val best0To100Sec: Double? = null,
    val completedLapsCount: Int = 0,
    val bestLapMs: Long? = null,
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

    val effectiveLitersPer100Km: Double
        get() = if (distanceKm >= 0.1) (estimatedFuelLiters / distanceKm) * 100.0 else 0.0
}

enum class BadgeTier {
    BRONZE,
    SILVER,
    GOLD,
    PLATINUM,
}

enum class BadgeCategory {
    SMOOTHNESS,
    HYPERMILING,
    ENDURANCE,
    PETROLHEAD,
}

data class DriverBadgeStatus(
    val id: String,
    val tier: BadgeTier,
    val category: BadgeCategory,
    val isUnlocked: Boolean,
    val progressFraction: Float,
    val progressLabel: String,
)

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
    val avgEcoScore: Int = 100,
    val totalCoastingKm: Double = 0.0,
    val allTimeMaxG: Double = 0.0,
    val allTimePeakHp: Int = 0,
    val allTimeBest0To100Sec: Double? = null,
    val allTimeBestLapMs: Long? = null,
    val totalTrackLaps: Int = 0,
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
