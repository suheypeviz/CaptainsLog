package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.data.InMemoryTripStore
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.export.TripExporter
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.TripCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveMetricsAccumulatorTest {

    @Test
    fun geoMath_haversineOffsetAndBearingsAreAccurate() {
        val startLat = 41.0082
        val startLon = 28.9784
        val (endLat, endLon) = GeoMath.offsetCoordinate(startLat, startLon, 90.0, 1_000.0)
        val measured = GeoMath.haversineMeters(startLat, startLon, endLat, endLon)

        assertEquals(1_000.0, measured, 2.0)
        assertEquals("N", GeoMath.cardinalDirection(2f))
        assertEquals("NE", GeoMath.cardinalDirection(45f))
        assertEquals("E", GeoMath.cardinalDirection(90f))
        assertEquals("S", GeoMath.cardinalDirection(180f))
        assertEquals("W", GeoMath.cardinalDirection(270f))
    }

    @Test
    fun driveWithTrafficStop_splitsDistanceDriveTimeTrafficTimeAndSpeeds() {
        val settings = DriveSettings(trafficThresholdKmh = 3.5, speedLimitAlertKmh = 120.0)
        val acc = DriveMetricsAccumulator()
        val t0 = 1_700_000_000_000L
        var lat = 41.0000
        var lon = 29.0000

        acc.start(nowMs = t0)
        // Initial moving fix at t0 so segment 1 starts moving immediately
        acc.onGpsSample(
            GpsSample(
                latitude = lat,
                longitude = lon,
                timestampMs = t0,
                reportedSpeedMps = 20f, // 72 km/h
                accuracyMeters = 4f,
            ),
            settings,
        )

        // Phase 1: 60 seconds at 20 m/s (72 km/h) -> 1,200 meters
        var now = t0
        repeat(60) {
            now += 1_000L
            val next = GeoMath.offsetCoordinate(lat, lon, 45.0, 20.0)
            lat = next.first
            lon = next.second
            acc.onGpsSample(
                GpsSample(
                    latitude = lat,
                    longitude = lon,
                    timestampMs = now,
                    reportedSpeedMps = 20f,
                    accuracyMeters = 4f,
                ),
                settings,
            )
        }

        // Phase 2: 30 seconds stopped at red light (0 m/s) with small 1.5m GPS jitter
        repeat(30) { idx ->
            now += 1_000L
            val (jLat, jLon) = GeoMath.offsetCoordinate(
                lat,
                lon,
                bearingDeg = (idx * 37.0) % 360.0,
                distanceMeters = 1.5,
            )
            val snap = acc.onGpsSample(
                GpsSample(
                    latitude = jLat,
                    longitude = jLon,
                    timestampMs = now,
                    reportedSpeedMps = 0f,
                    accuracyMeters = 5f,
                ),
                settings,
            )
            assertEquals(DriveStatus.IN_TRAFFIC, snap.status)
        }

        // Phase 3: 60 seconds cruising at 10 m/s (36 km/h) -> 600 meters
        repeat(60) {
            now += 1_000L
            val next = GeoMath.offsetCoordinate(lat, lon, 45.0, 10.0)
            lat = next.first
            lon = next.second
            acc.onGpsSample(
                GpsSample(
                    latitude = lat,
                    longitude = lon,
                    timestampMs = now,
                    reportedSpeedMps = 10f,
                    accuracyMeters = 4f,
                ),
                settings,
            )
        }

        val trip = acc.finish(
            nowMs = now,
            title = "Test Commute",
            category = TripCategory.COMMUTE,
            settings = settings,
        )
        assertNotNull(trip)
        trip!!

        // Total distance = ~1.80 km (stationary jitter rejected)
        assertEquals(1.80, trip.distanceKm, 0.03)
        // Active drive time = ~120s, Traffic stopped time = ~30s
        assertEquals(120_000L, trip.activeDriveDurationMs)
        assertEquals(30_000L, trip.trafficStoppedDurationMs)
        assertEquals(1, trip.trafficStopCount)

        // Moving avg = 1.8 km / (120/3600 h) = 54.0 km/h
        assertEquals(54.0, trip.movingAvgSpeedKmh, 1.0)
        // Overall avg = 1.8 km / (150/3600 h) = 43.2 km/h
        assertEquals(43.2, trip.overallAvgSpeedKmh, 1.0)

        // Max speed = 72 km/h, Min moving speed = 36 km/h (excludes 0 km/h stop!)
        assertEquals(72.0, trip.maxSpeedKmh, 0.5)
        assertNotNull(trip.minMovingSpeedKmh)
        assertEquals(36.0, trip.minMovingSpeedKmh!!, 0.5)
    }

    @Test
    fun pauseAndResume_doesNotCountPauseAsTrafficTime() {
        val settings = DriveSettings()
        val acc = DriveMetricsAccumulator()
        val t0 = 1_700_000_000_000L
        var lat = 41.0
        var lon = 29.0

        acc.start(t0)
        acc.onGpsSample(GpsSample(lat, lon, t0, reportedSpeedMps = 15f, accuracyMeters = 4f), settings)

        // Drive for 10 seconds at 15 m/s (54 km/h)
        val t1 = t0 + 10_000L
        val moved = GeoMath.offsetCoordinate(lat, lon, 90.0, 150.0)
        lat = moved.first
        lon = moved.second
        acc.onGpsSample(GpsSample(lat, lon, t1, reportedSpeedMps = 15f, accuracyMeters = 4f), settings)

        // Pause for 5 minutes (300,000 ms)
        acc.pause(t1, settings)
        val t2 = t1 + 300_000L
        val pausedSnap = acc.onTick(t2, settings)
        assertEquals(DriveStatus.PAUSED, pausedSnap.status)
        assertEquals(300_000L, pausedSnap.pausedDurationMs)
        assertEquals(0L, pausedSnap.trafficStoppedDurationMs)

        // Resume and finish
        acc.resume(t2)
        val trip = acc.finish(t2, "Coffee Run", TripCategory.CITY, settings)!!
        assertEquals(10_000L, trip.activeDriveDurationMs)
        assertEquals(0L, trip.trafficStoppedDurationMs)
        assertEquals(300_000L, trip.pausedDurationMs)
    }

    @Test
    fun harshDynamicsAndOverspeed_detectedAndPenalizeSmoothness() {
        val settings = DriveSettings(speedLimitAlertKmh = 110.0, enableSpeedAlerts = true)
        val acc = DriveMetricsAccumulator()
        val t0 = 1_700_000_000_000L

        acc.start(t0)
        acc.onGpsSample(GpsSample(41.0, 29.0, t0, reportedSpeedMps = 10f, accuracyMeters = 4f), settings)
        // Rapid acceleration: 36 km/h -> 90 km/h in 2s (+27 km/h/s)
        acc.onGpsSample(GpsSample(41.0004, 29.0, t0 + 2_000L, reportedSpeedMps = 25f, accuracyMeters = 4f), settings)
        // Overspeed: 126 km/h (> 110 km/h)
        acc.onGpsSample(GpsSample(41.0014, 29.0, t0 + 7_000L, reportedSpeedMps = 35f, accuracyMeters = 4f), settings)
        // Hard brake: 126 km/h -> 54 km/h in 2s (-36 km/h/s)
        val snap = acc.onGpsSample(GpsSample(41.0018, 29.0, t0 + 9_000L, reportedSpeedMps = 15f, accuracyMeters = 4f), settings)

        assertEquals(1, snap.rapidAccelCount)
        assertEquals(1, snap.hardBrakeCount)
        assertTrue(snap.overspeedDurationMs > 0L)
        assertTrue(snap.smoothnessScore < 100)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun repositoryInsightsAndExporters_roundTripProperly() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repo = TripRepository(InMemoryTripStore(), dispatcher)
        repo.seedSampleTrips(1_765_960_000_000L)

        val trips = repo.trips.value
        assertEquals(3, trips.size)

        val insights = TripRepository.computeInsights(trips)
        assertEquals(3, insights.tripCount)
        assertEquals(83.3, insights.totalDistanceKm, 0.2)
        assertEquals(176.4, insights.allTimeMaxSpeedKmh, 0.1)
        assertEquals(12.4, insights.lowestMovingSpeedKmh!!, 0.1)
        assertEquals(6, insights.totalTrafficStops)

        val gpx = TripExporter.toGpx(trips.first())
        assertTrue(gpx.contains("<gpx version=\"1.1\""))
        assertTrue(gpx.contains("<trkpt"))
        assertTrue(gpx.contains("<speedKmh>"))

        val csv = TripExporter.toCsv(trips.first())
        assertTrue(csv.contains("DistanceKm,18.400"))
        assertTrue(csv.contains("TrafficStoppedSeconds,"))
        assertTrue(csv.contains("timestamp_utc,latitude,longitude,speed_kmh,in_traffic,overspeed,coasting,combined_g"))
    }
}
