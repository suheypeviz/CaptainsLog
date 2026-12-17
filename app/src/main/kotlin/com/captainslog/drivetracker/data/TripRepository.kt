package com.captainslog.drivetracker.data

import com.captainslog.drivetracker.model.DriveEvent
import com.captainslog.drivetracker.model.DriveEventType
import com.captainslog.drivetracker.model.LifetimeInsights
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.tracking.GeoMath
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sin

class TripRepository(
    private val store: TripStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val _trips = MutableStateFlow<List<TripRecord>>(emptyList())
    val trips: StateFlow<List<TripRecord>> = _trips.asStateFlow()

    val insights: StateFlow<LifetimeInsights> = _trips
        .map { computeInsights(it) }
        .stateIn(scope, SharingStarted.Eagerly, LifetimeInsights())

    init {
        scope.launch {
            _trips.value = store.loadAllTrips()
        }
    }

    suspend fun saveTrip(trip: TripRecord): TripRecord = withContext(ioDispatcher) {
        val id = store.insertTrip(trip)
        val updated = store.loadAllTrips()
        _trips.value = updated
        updated.firstOrNull { it.id == id } ?: trip.copy(id = id)
    }

    suspend fun renameOrRecategorize(id: Long, title: String, category: TripCategory) =
        withContext(ioDispatcher) {
            store.updateTripMeta(id, title, category)
            _trips.value = store.loadAllTrips()
        }

    suspend fun deleteTrip(id: Long) = withContext(ioDispatcher) {
        store.deleteTrip(id)
        _trips.value = store.loadAllTrips()
    }

    suspend fun clearAllTrips() = withContext(ioDispatcher) {
        store.deleteAllTrips()
        _trips.value = emptyList()
    }

    suspend fun seedSampleTrips(nowMs: Long = System.currentTimeMillis()) =
        withContext(ioDispatcher) {
            SampleTripsFactory.createSampleTrips(nowMs).forEach { sample ->
                store.insertTrip(sample)
            }
            _trips.value = store.loadAllTrips()
        }

    companion object {
        fun computeInsights(trips: List<TripRecord>): LifetimeInsights {
            if (trips.isEmpty()) return LifetimeInsights()
            val totalDistanceKm = trips.sumOf { it.distanceKm }
            val totalActiveMs = trips.sumOf { it.activeDriveDurationMs }
            val totalTrafficMs = trips.sumOf { it.trafficStoppedDurationMs }
            val movingHours = totalActiveMs / 3_600_000.0
            val overallHours = (totalActiveMs + totalTrafficMs) / 3_600_000.0

            val movingAvg = if (movingHours > 0.0001) totalDistanceKm / movingHours else 0.0
            val overallAvg = if (overallHours > 0.0001) totalDistanceKm / overallHours else 0.0
            val maxSpeed = trips.maxOf { it.maxSpeedKmh }
            val minMoving = trips.mapNotNull { it.minMovingSpeedKmh }.minOrNull()
            val avgSmoothness = trips.map { it.smoothnessScore }.average().roundToInt()
            val byCategory = trips.groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.distanceKm } }

            return LifetimeInsights(
                tripCount = trips.size,
                totalDistanceKm = totalDistanceKm,
                totalActiveDriveMs = totalActiveMs,
                totalTrafficMs = totalTrafficMs,
                totalTrafficStops = trips.sumOf { it.trafficStopCount },
                avgMovingSpeedKmh = movingAvg,
                avgOverallSpeedKmh = overallAvg,
                allTimeMaxSpeedKmh = maxSpeed,
                lowestMovingSpeedKmh = minMoving,
                avgSmoothnessScore = avgSmoothness,
                totalFuelLiters = trips.sumOf { it.estimatedFuelLiters },
                totalTrafficFuelLiters = trips.sumOf { it.trafficIdleFuelLiters },
                distanceByCategory = byCategory,
            )
        }
    }
}

object SampleTripsFactory {
    fun createSampleTrips(referenceNowMs: Long = 1_765_960_000_000L): List<TripRecord> {
        val hourMs = 3_600_000L
        val dayMs = 24 * hourMs

        val morningStart = referenceNowMs - (3 * hourMs)
        val morningRoute = buildSyntheticRoute(
            startLat = 41.0125,
            startLon = 28.9750,
            startTimeMs = morningStart,
            speedsKmh = listOf(
                28.0, 42.0, 54.0, 48.0, 0.0, 0.0, 34.0, 66.0, 78.0, 82.0,
                74.0, 1.4, 0.0, 29.0, 52.0, 61.0, 46.0, 0.0, 35.0, 44.0,
            ),
            stepDurationMs = 75_000L,
            baseBearing = 58.0,
        )

        val highwayStart = referenceNowMs - dayMs - (5 * hourMs)
        val highwayRoute = buildSyntheticRoute(
            startLat = 40.9910,
            startLon = 29.0280,
            startTimeMs = highwayStart,
            speedsKmh = listOf(
                36.0, 62.0, 88.0, 104.0, 114.0, 124.0, 118.0, 110.0, 98.0,
                108.0, 115.0, 92.0, 64.0, 0.0, 42.0, 55.0,
            ),
            stepDurationMs = 120_000L,
            baseBearing = 112.0,
        )

        val cityStart = referenceNowMs - (2 * dayMs) - (2 * hourMs)
        val cityRoute = buildSyntheticRoute(
            startLat = 41.0430,
            startLon = 29.0020,
            startTimeMs = cityStart,
            speedsKmh = listOf(
                22.0, 34.0, 0.0, 0.0, 19.0, 38.0, 41.0, 0.0, 14.0,
                29.0, 0.0, 0.0, 26.0, 33.0, 18.0,
            ),
            stepDurationMs = 68_000L,
            baseBearing = 215.0,
        )

        return listOf(
            TripRecord(
                id = 1L,
                title = "Morning Bridge Commute",
                category = TripCategory.COMMUTE,
                startTimeMs = morningStart,
                endTimeMs = morningStart + 29 * 60_000L,
                distanceKm = 18.4,
                activeDriveDurationMs = 21 * 60_000L + 15_000L,
                trafficStoppedDurationMs = 7 * 60_000L + 45_000L,
                movingAvgSpeedKmh = 51.9,
                overallAvgSpeedKmh = 38.1,
                maxSpeedKmh = 84.6,
                minMovingSpeedKmh = 12.4,
                trafficStopCount = 5,
                hardBrakeCount = 1,
                rapidAccelCount = 0,
                smoothnessScore = 94,
                estimatedFuelLiters = 1.43,
                trafficIdleFuelLiters = 0.11,
                isSimulated = true,
                routePoints = morningRoute,
                events = listOf(
                    DriveEvent(
                        type = DriveEventType.TRAFFIC_STOP,
                        timestampMs = morningStart + 6 * 60_000L,
                        speedKmh = 0.0,
                        latitude = morningRoute[4].latitude,
                        longitude = morningRoute[4].longitude,
                        detail = "Toll approach congestion (3m 10s)",
                    ),
                    DriveEvent(
                        type = DriveEventType.HARD_BRAKE,
                        timestampMs = morningStart + 16 * 60_000L,
                        speedKmh = 24.0,
                        latitude = morningRoute[11].latitude,
                        longitude = morningRoute[11].longitude,
                        detail = "Decelerated 11.4 km/h/s before merge",
                    ),
                ),
            ),
            TripRecord(
                id = 2L,
                title = "Coastal Highway Run",
                category = TripCategory.HIGHWAY,
                startTimeMs = highwayStart,
                endTimeMs = highwayStart + 34 * 60_000L,
                distanceKm = 48.7,
                activeDriveDurationMs = 31 * 60_000L + 40_000L,
                trafficStoppedDurationMs = 2 * 60_000L + 20_000L,
                movingAvgSpeedKmh = 92.3,
                overallAvgSpeedKmh = 85.9,
                maxSpeedKmh = 124.5,
                minMovingSpeedKmh = 34.8,
                trafficStopCount = 1,
                hardBrakeCount = 0,
                rapidAccelCount = 1,
                overspeedDurationMs = 95_000L,
                smoothnessScore = 89,
                estimatedFuelLiters = 3.54,
                trafficIdleFuelLiters = 0.03,
                isSimulated = true,
                routePoints = highwayRoute,
                events = listOf(
                    DriveEvent(
                        type = DriveEventType.OVERSPEED,
                        timestampMs = highwayStart + 12 * 60_000L,
                        speedKmh = 124.5,
                        latitude = highwayRoute[5].latitude,
                        longitude = highwayRoute[5].longitude,
                        detail = "Reached 125 km/h (limit 120)",
                    )
                ),
            ),
            TripRecord(
                id = 3L,
                title = "Downtown Evening Rush",
                category = TripCategory.CITY,
                startTimeMs = cityStart,
                endTimeMs = cityStart + 24 * 60_000L,
                distanceKm = 7.9,
                activeDriveDurationMs = 13 * 60_000L + 10_000L,
                trafficStoppedDurationMs = 10 * 60_000L + 50_000L,
                movingAvgSpeedKmh = 36.0,
                overallAvgSpeedKmh = 19.8,
                maxSpeedKmh = 43.2,
                minMovingSpeedKmh = 8.6,
                trafficStopCount = 8,
                hardBrakeCount = 0,
                rapidAccelCount = 0,
                smoothnessScore = 98,
                estimatedFuelLiters = 0.72,
                trafficIdleFuelLiters = 0.15,
                isSimulated = true,
                routePoints = cityRoute,
                events = emptyList(),
            ),
        )
    }

    private fun buildSyntheticRoute(
        startLat: Double,
        startLon: Double,
        startTimeMs: Long,
        speedsKmh: List<Double>,
        stepDurationMs: Long,
        baseBearing: Double,
    ): List<RoutePoint> {
        var lat = startLat
        var lon = startLon
        var bearing = baseBearing
        return speedsKmh.mapIndexed { idx, speed ->
            if (idx > 0 && speed >= 3.5) {
                bearing = (bearing + 14.0 * sin(idx * 0.65) + 360.0) % 360.0
                val meters = (speed / 3.6) * (stepDurationMs / 1000.0) * 0.25
                val next = GeoMath.offsetCoordinate(lat, lon, bearing, meters)
                lat = next.first
                lon = next.second
            }
            RoutePoint(
                latitude = lat,
                longitude = lon,
                speedKmh = speed,
                timestampMs = startTimeMs + idx * stepDurationMs,
                altitudeMeters = 35.0 + idx * 1.2,
                isTrafficStop = speed < 3.5,
                isOverspeed = speed > 120.0,
            )
        }
    }
}
