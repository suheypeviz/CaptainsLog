package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.audio.SpeedAlertSoundGate
import com.captainslog.drivetracker.data.SampleTripsFactory
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.AppLanguage
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.EcoState
import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.ui.i18n.AppTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackBadgesAndFeaturesTest {

    @Test
    fun lapTimerEngine_subSecondGateIntersectionAndReverseRejection() {
        val engine = LapTimerEngine(minLapDurationMs = 10_000L)
        val gateLat = 41.0000
        val gateLon = 29.0000
        // Gate faces due North (0 degrees)
        engine.setStartFinishGate(gateLat, gateLon, headingDegrees = 0f, nowMs = 0L, gateWidthMeters = 30.0)
        engine.startSession(simulated = true)

        val south10m = gateLat - (10.0 / 111_320.0)
        val north10m = gateLat + (10.0 / 111_320.0)
        val north90m = gateLat + (90.0 / 111_320.0)
        val east60m = gateLon + (60.0 / 84_000.0)

        // Approach from South, cross North exactly halfway between t=1000 and t=2000 -> cross at t=1500ms!
        engine.onGpsSample(GpsSample(south10m, gateLon, timestampMs = 1_000L, reportedSpeedMps = 20f))
        val (afterStart, startEv) = engine.onGpsSample(
            GpsSample(north10m, gateLon, timestampMs = 2_000L, reportedSpeedMps = 20f),
            combinedG = 0.72,
        )
        assertTrue(afterStart.hasCrossedStartGate)
        assertEquals(1, afterStart.currentLapNumber)
        assertNotNull(startEv)
        assertNull(startEv?.completedLap)

        // Attempt wrong-way (North -> South) crossing at t=14,000ms -> must NOT trigger a lap!
        engine.onGpsSample(GpsSample(north10m, gateLon, timestampMs = 13_500L, reportedSpeedMps = 20f))
        val (_, reverseEv) = engine.onGpsSample(
            GpsSample(south10m, gateLon, timestampMs = 14_500L, reportedSpeedMps = 20f),
        )
        assertNull(reverseEv)

        // Loop around outside of gate (east60m) and cross South -> North halfway between t=26,000 and t=27,000 -> cross at 26,500ms!
        // Expected Lap 1 time = 26,500 - 1,500 = 25,000 ms!
        engine.onGpsSample(GpsSample(south10m, east60m, timestampMs = 17_000L, reportedSpeedMps = 32f))
        engine.onGpsSample(GpsSample(north90m, east60m, timestampMs = 21_000L, reportedSpeedMps = 35f), combinedG = 0.91)
        engine.onGpsSample(GpsSample(south10m, east60m, timestampMs = 24_000L, reportedSpeedMps = 32f))
        engine.onGpsSample(GpsSample(south10m, gateLon, timestampMs = 26_000L, reportedSpeedMps = 30f))
        val (afterLap1, lap1Ev) = engine.onGpsSample(
            GpsSample(north10m, gateLon, timestampMs = 27_000L, reportedSpeedMps = 30f),
        )
        assertNotNull(lap1Ev?.completedLap)
        assertEquals(25_000L, lap1Ev!!.completedLap!!.lapDurationMs)
        assertTrue(lap1Ev.isNewPersonalBest)
        assertEquals(2, afterLap1.currentLapNumber)

        // Faster Lap 2 around the outside perimeter: cross South -> North halfway between t=49,500 and t=50,500 -> cross at 50,000ms!
        // Lap 2 time = 50,000 - 26,500 = 23,500 ms (-1,500 ms Purple PB!)
        engine.onGpsSample(GpsSample(north90m, east60m, timestampMs = 36_000L, reportedSpeedMps = 38f))
        engine.onGpsSample(GpsSample(south10m, east60m, timestampMs = 44_000L, reportedSpeedMps = 36f))
        engine.onGpsSample(GpsSample(south10m, gateLon, timestampMs = 49_500L, reportedSpeedMps = 34f))
        val (afterLap2, lap2Ev) = engine.onGpsSample(
            GpsSample(north10m, gateLon, timestampMs = 50_500L, reportedSpeedMps = 34f),
        )
        assertTrue(lap2Ev!!.isNewPersonalBest)
        assertEquals(23_500L, afterLap2.bestLapMs)
        assertEquals(-1_500L, lap2Ev.completedLap!!.deltaToBestMs)
    }

    @Test
    fun performanceEngine_records0To60_0To100_RollOn_BrakingAndHorsepower() {
        val perf = PerformanceTimerEngine()
        var ts = 1_000_000L
        perf.onSpeedSample(0.0, ts, vehicleMassKg = 1500.0)

        // Accelerate 0 -> 130 km/h at +20 km/h per second (5.0s for 0-100!)
        for (step in 1..7) {
            ts += 1_000L
            perf.onSpeedSample(step * 20.0, ts, vehicleMassKg = 1500.0)
        }
        val afterPull = perf.snapshot()
        assertNotNull(afterPull.best0To60Sec)
        assertNotNull(afterPull.best0To100Sec)
        assertNotNull(afterPull.best80To120Sec)
        assertEquals(4.88, afterPull.best0To100Sec!!, 0.35)
        assertEquals(2.00, afterPull.best80To120Sec!!, 0.15)
        assertTrue("Expected realistic wheel HP > 150, got ${afterPull.peakEstimatedHp}", afterPull.peakEstimatedHp > 150)

        // Now hard brake 140 -> 0 km/h at -35 km/h per second
        var speed = 140.0
        while (speed > 0.0) {
            ts += 500L
            speed = (speed - 17.5).coerceAtLeast(0.0)
            perf.onSpeedSample(speed, ts, vehicleMassKg = 1500.0)
        }
        val afterBrake = perf.snapshot()
        assertNotNull(afterBrake.best100To0Sec)
        assertNotNull(afterBrake.best100To0Meters)
        assertTrue(afterBrake.best100To0Meters!! in 25.0..65.0)
    }

    @Test
    fun gMeterProcessor_calibratesMountTiltAndTracksPeaks() {
        val gMeter = GMeterProcessor(smoothingAlpha = 1.0)
        // Phone mounted at slight angle showing 0.16G lateral & -0.21G fore/aft at rest
        gMeter.onAccelerationG(0.16, -0.21)
        gMeter.calibrateZero()

        val zeroed = gMeter.onAccelerationG(0.16, -0.21)
        assertEquals(0.0, zeroed.lateralG, 0.001)
        assertEquals(0.0, zeroed.longitudinalG, 0.001)
        assertTrue(zeroed.isCalibrated)

        // Pull 0.80G left cornering + 0.60G braking relative to mount -> 1.00G combined!
        val cornerSnap = gMeter.onAccelerationG(0.16 - 0.80, -0.21 - 0.60)
        assertEquals(0.80, cornerSnap.peakLeftG, 0.02)
        assertEquals(0.60, cornerSnap.peakBrakeG, 0.02)
        assertEquals(1.00, cornerSnap.maxCombinedG, 0.02)
    }

    @Test
    fun hypermilingAndBadges_detectsDfcoGlideAndUnlocksSmoothOperatorAndTrackBadges() {
        val hyper = HypermilingEngine()
        val settings = DriveSettings(fuelLitersPer100Km = 7.0)

        // Cruise at 70 km/h (aero sweet spot), then gentle DFCO coast 70 -> 66 km/h over 1s (-4 km/h/s)
        hyper.onStep(prevSpeedKmh = 70.0, currSpeedKmh = 70.0, dtMs = 5_000L, segmentMeters = 97.0, settings = settings)
        val isCoasting = hyper.onStep(prevSpeedKmh = 70.0, currSpeedKmh = 66.0, dtMs = 1_000L, segmentMeters = 19.0, settings = settings)
        assertTrue(isCoasting)
        val snap = hyper.snapshot(totalDistanceMeters = 116.0, trafficSharePercent = 0, hardBrakeCount = 0, rapidAccelCount = 0, isIdleStandby = false)
        assertEquals(EcoState.DFCO_COASTING, snap.ecoState)
        assertEquals(0.0, snap.instantFuelLPer100Km, 0.001)
        assertTrue(snap.coastingDistanceKm > 0.01)

        // Evaluate badges on sample trips (which include Smoothness 94 & 98, Eco 95, 11.4km coast, 1.04G, 4 laps, 0-100 5.62s)
        val samples = SampleTripsFactory.createSampleTrips()
        val insights = TripRepository.computeInsights(samples)
        val badges = BadgeEngine.evaluateBadges(samples, insights).associateBy { it.id }

        assertTrue(badges.getValue("smooth_operator").isUnlocked)
        assertTrue(badges.getValue("velvet_foot").isUnlocked)
        assertTrue(badges.getValue("hypermiler").isUnlocked)
        assertTrue(badges.getValue("feather_sipper").isUnlocked)
        assertTrue(badges.getValue("coast_master").isUnlocked)
        assertTrue(badges.getValue("zero_idle_hero").isUnlocked)
        assertTrue(badges.getValue("apex_predator").isUnlocked)
        assertTrue(badges.getValue("launch_control").isUnlocked)
        assertTrue(badges.getValue("track_regular").isUnlocked)
        assertTrue(badges.getValue("purple_sector").isUnlocked)

        // Verify Smooth Operator requires > 80 smoothness
        val roughTrip = TripRecord(
            id = 99L,
            title = "Rough Drive",
            category = TripCategory.CITY,
            startTimeMs = 0L,
            endTimeMs = 600_000L,
            distanceKm = 5.0,
            activeDriveDurationMs = 500_000L,
            trafficStoppedDurationMs = 100_000L,
            movingAvgSpeedKmh = 36.0,
            overallAvgSpeedKmh = 30.0,
            maxSpeedKmh = 70.0,
            minMovingSpeedKmh = 12.0,
            trafficStopCount = 2,
            hardBrakeCount = 4,
            rapidAccelCount = 2,
            smoothnessScore = 78,
        )
        val roughBadges = BadgeEngine.evaluateBadges(
            listOf(roughTrip),
            TripRepository.computeInsights(listOf(roughTrip)),
        ).associateBy { it.id }
        assertFalse(roughBadges.getValue("smooth_operator").isUnlocked)
    }

    @Test
    fun speedChimeHysteresisAndFourLanguages_workCleanly() {
        val gate = SpeedAlertSoundGate(resetMarginKmh = 3.0, reminderIntervalMs = 30_000L)
        // Below limit -> silent
        assertFalse(gate.shouldTrigger(118.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 1_000L))
        // Cross above 120 -> chime plays once!
        assertTrue(gate.shouldTrigger(122.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 2_000L))
        // Stay at 124 two seconds later -> no spam!
        assertFalse(gate.shouldTrigger(124.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 4_000L))
        // Drop to 116.5 (<= 120 - 3) -> re-arms!
        assertFalse(gate.shouldTrigger(116.5, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 8_000L))
        // Cross above 120 again -> chimes!
        assertTrue(gate.shouldTrigger(121.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 10_000L))

        // Verify all 4 languages resolve complete badge & navigation strings
        listOf(AppLanguage.ENGLISH, AppLanguage.TURKISH, AppLanguage.GERMAN, AppLanguage.CHINESE).forEach { lang ->
            val str = AppTranslations.resolve(lang)
            assertTrue(str.navTrack.isNotBlank())
            assertEquals(12, str.badges.size)
            assertTrue(str.badgeCopy("smooth_operator").title.isNotBlank())
        }
    }
}
