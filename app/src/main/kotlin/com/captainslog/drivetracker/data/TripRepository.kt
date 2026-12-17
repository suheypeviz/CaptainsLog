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
            val avgEco = trips.map { it.ecoScore }.average().roundToInt()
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
                avgEcoScore = avgEco,
                totalCoastingKm = trips.sumOf { it.coastingDistanceKm },
                allTimeMaxG = trips.maxOf { it.maxCombinedG },
                allTimePeakHp = trips.maxOf { it.peakEstimatedHp },
                allTimeBest0To100Sec = trips.mapNotNull { it.best0To100Sec }.minOrNull(),
                allTimeBestLapMs = trips.mapNotNull { it.bestLapMs }.minOrNull(),
                totalTrackLaps = trips.sumOf { it.completedLapsCount },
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
                28.0, 42.0, 58.0, 54.0, 0.0, 0.0, 34.0, 66.0, 76.0, 72.0,
                64.0, 1.4, 0.0, 29.0, 52.0, 61.0, 46.0, 0.0, 35.0, 44.0,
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
                36.0, 62.0, 82.0, 78.0, 74.0, 80.0, 76.0, 72.0, 68.0,
                79.0, 83.0, 74.0, 64.0, 56.0, 48.0, 52.0,
            ),
            stepDurationMs = 120_000L,
            baseBearing = 112.0,
        )

        val trackStart = referenceNowMs - (2 * dayMs) - (2 * hourMs)
        val trackRoute = buildSyntheticRoute(
            startLat = 40.9517,
            startLon = 29.4050,
            startTimeMs = trackStart,
            speedsKmh = listOf(
                64.0, 118.0, 162.0, 84.0, 134.0, 174.0, 72.0, 128.0, 168.0,
                78.0, 140.0, 176.0, 68.0, 122.0, 96.0,
            ),
            stepDurationMs = 45_000L,
            baseBearing = 195.0,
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
                ecoScore = 88,
                coastingDistanceKm = 3.6,
                maxCombinedG = 0.38,
                peakEstimatedHp = 112,
                estimatedFuelLiters = 1.18,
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
                        detail = "Toll approach congestion",
                    ),
                ),
            ),
            TripRecord(
                id = 2L,
                title = "Coastal Hypermile Glide",
                category = TripCategory.HIGHWAY,
                startTimeMs = highwayStart,
                endTimeMs = highwayStart + 38 * 60_000L,
                distanceKm = 48.7,
                activeDriveDurationMs = 37 * 60_000L + 10_000L,
                trafficStoppedDurationMs = 50_000L,
                movingAvgSpeedKmh = 78.6,
                overallAvgSpeedKmh = 76.9,
                maxSpeedKmh = 86.0,
                minMovingSpeedKmh = 46.2,
                trafficStopCount = 1,
                hardBrakeCount = 0,
                rapidAccelCount = 0,
                smoothnessScore = 98,
                ecoScore = 95,
                coastingDistanceKm = 11.4,
                maxCombinedG = 0.29,
                peakEstimatedHp = 94,
                estimatedFuelLiters = 2.48, // 5.09 L/100km!
                trafficIdleFuelLiters = 0.01,
                isSimulated = true,
                routePoints = highwayRoute,
                events = emptyList(),
            ),
            TripRecord(
                id = 3L,
                title = "Istanbul Park Track Stint",
                category = TripCategory.TRACK_DAY,
                startTimeMs = trackStart,
                endTimeMs = trackStart + 14 * 60_000L,
                distanceKm = 16.2,
                activeDriveDurationMs = 13 * 60_000L + 40_000L,
                trafficStoppedDurationMs = 20_000L,
                movingAvgSpeedKmh = 112.4,
                overallAvgSpeedKmh = 109.2,
                maxSpeedKmh = 176.4,
                minMovingSpeedKmh = 54.0,
                trafficStopCount = 0,
                hardBrakeCount = 4,
                rapidAccelCount = 5,
                overspeedDurationMs = 210_000L,
                smoothnessScore = 76,
                ecoScore = 54,
                coastingDistanceKm = 0.9,
                maxCombinedG = 1.04,
                peakEstimatedHp = 248,
                best0To100Sec = 5.62,
                completedLapsCount = 4,
                bestLapMs = 26_420L,
                estimatedFuelLiters = 2.85,
                trafficIdleFuelLiters = 0.01,
                isSimulated = true,
                routePoints = trackRoute,
                events = listOf(
                    DriveEvent(
                        type = DriveEventType.LAUNCH_0_100,
                        timestampMs = trackStart + 45_000L,
                        speedKmh = 104.0,
                        latitude = trackRoute[1].latitude,
                        longitude = trackRoute[1].longitude,
                        detail = "0–100 km/h in 5.62s",
                    ),
                    DriveEvent(
                        type = DriveEventType.LAP_COMPLETED,
                        timestampMs = trackStart + 4 * 60_000L,
                        speedKmh = 168.0,
                        latitude = trackRoute[6].latitude,
                        longitude = trackRoute[6].longitude,
                        detail = "Best Lap 00:26.420 (1.04G)",
                    ),
                ),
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
            val prevSpeed = if (idx > 0) speedsKmh[idx - 1] else speed
            if (idx > 0 && speed >= 3.5) {
                bearing = (bearing + 16.0 * sin(idx * 0.65) + 360.0) % 360.0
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
                isCoasting = speed >= 20.0 && speed < prevSpeed - 2.5,
            )
        }
    }
}
