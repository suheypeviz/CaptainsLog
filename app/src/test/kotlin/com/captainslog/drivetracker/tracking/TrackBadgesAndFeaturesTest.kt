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
    fun lapTimerEngine_autoSavesFirstGpsLocationAndRecordsEachStartPointPass() {
        val engine = LapTimerEngine(minLapDurationMs = 8_000L)
        val startLat = 41.0000
        val startLon = 29.0000
        engine.startSession(simulated = false, autoCaptureStartPoint = true)

        val south12m = startLat - (12.0 / 111_320.0)
        val north15m = startLat + (15.0 / 111_320.0)
        val north95m = startLat + (95.0 / 111_320.0)
        val east65m = startLon + (65.0 / 84_000.0)

        // 1. First GPS fix automatically saves the driver's start location and begins Lap 1 at t=1000ms
        val (initialSnap, initialEv) = engine.onGpsSample(
            GpsSample(startLat, startLon, timestampMs = 1_000L, reportedSpeedMps = 0f),
        )
        assertNull(initialEv)
        assertNotNull(initialSnap.gate)
        assertEquals(startLat, initialSnap.gate!!.latitude, 1e-6)
        assertEquals(startLon, initialSnap.gate!!.longitude, 1e-6)
        assertEquals(1, initialSnap.currentLapNumber)

        // 2. Depart North (+15m aligns heading due North = 0°), then loop around the circuit
        val (departSnap, _) = engine.onGpsSample(
            GpsSample(north15m, startLon, timestampMs = 3_000L, reportedSpeedMps = 18f),
        )
        assertTrue(departSnap.gate!!.isHeadingAligned)
        assertEquals(0f, departSnap.gate!!.headingDegrees, 3f)

        // Drive far side of loop (leaves 32m start zone)
        engine.onGpsSample(GpsSample(north95m, startLon, timestampMs = 8_000L, reportedSpeedMps = 35f), combinedG = 0.88)
        engine.onGpsSample(GpsSample(north95m, east65m, timestampMs = 14_000L, reportedSpeedMps = 34f))
        engine.onGpsSample(GpsSample(south12m, east65m, timestampMs = 19_000L, reportedSpeedMps = 32f))
        engine.onGpsSample(GpsSample(south12m, startLon, timestampMs = 22_500L, reportedSpeedMps = 30f))

        // Pass saved start point again (from -12m South to +15m North between 22,500 and 23,400 -> 4/9 of 900ms = +400ms -> t=22,900ms)
        val (afterLap1, lap1Ev) = engine.onGpsSample(
            GpsSample(north15m, startLon, timestampMs = 23_400L, reportedSpeedMps = 30f),
        )
        assertNotNull(lap1Ev?.completedLap)
        assertEquals(1, afterLap1.laps.size)
        assertEquals(21_900L, lap1Ev!!.completedLap!!.lapDurationMs)
        assertEquals(2, afterLap1.currentLapNumber)

        // Attempt wrong-way (North -> South) crossing -> must NOT trigger a lap
        val (_, reverseEv) = engine.onGpsSample(
            GpsSample(south12m, startLon, timestampMs = 33_000L, reportedSpeedMps = 20f),
        )
        assertNull(reverseEv)

        // Loop around outside perimeter for Lap 2 and pass start point faster at t=43,300ms (Lap 2 = 20,400ms PB!)
        engine.onGpsSample(GpsSample(south12m, east65m, timestampMs = 35_000L, reportedSpeedMps = 34f))
        engine.onGpsSample(GpsSample(north95m, east65m, timestampMs = 38_500L, reportedSpeedMps = 38f))
        engine.onGpsSample(GpsSample(south12m, east65m, timestampMs = 41_000L, reportedSpeedMps = 36f))
        engine.onGpsSample(GpsSample(south12m, startLon, timestampMs = 42_900L, reportedSpeedMps = 34f))
        val (afterLap2, lap2Ev) = engine.onGpsSample(
            GpsSample(north15m, startLon, timestampMs = 43_800L, reportedSpeedMps = 34f),
        )
        assertNotNull(lap2Ev?.completedLap)
        assertEquals(2, afterLap2.laps.size)
        assertTrue(lap2Ev!!.isNewPersonalBest)
        assertEquals(20_400L, afterLap2.bestLapMs)
        assertEquals(-1_500L, lap2Ev.completedLap!!.deltaToBestMs)
    }

    @Test
    fun performanceEngine_records0To60_0To100_RollOnAndBraking() {
        val perf = PerformanceTimerEngine()
        var ts = 1_000_000L
        perf.onSpeedSample(0.0, ts)

        // Accelerate 0 -> 140 km/h at +20 km/h per second
        for (step in 1..7) {
            ts += 1_000L
            perf.onSpeedSample(step * 20.0, ts)
        }
        val afterPull = perf.snapshot()
        assertNotNull(afterPull.best0To60Sec)
        assertNotNull(afterPull.best0To100Sec)
        assertNotNull(afterPull.best80To120Sec)
        assertEquals(4.88, afterPull.best0To100Sec!!, 0.35)
        assertEquals(2.00, afterPull.best80To120Sec!!, 0.15)

        // Hard brake 140 -> 0 km/h at -35 km/h per second
        var speed = 140.0
        while (speed > 0.0) {
            ts += 500L
            speed = (speed - 17.5).coerceAtLeast(0.0)
            perf.onSpeedSample(speed, ts)
        }
        val afterBrake = perf.snapshot()
        assertNotNull(afterBrake.best100To0Sec)
        assertNotNull(afterBrake.best100To0Meters)
        assertTrue(afterBrake.best100To0Meters!! in 25.0..65.0)
    }

    @Test
    fun gMeterProcessor_calibratesMountTiltAndTracksPeaks() {
        val gMeter = GMeterProcessor(smoothingAlpha = 1.0)
        gMeter.onAccelerationG(0.16, -0.21)
        gMeter.calibrateZero()

        val zeroed = gMeter.onAccelerationG(0.16, -0.21)
        assertEquals(0.0, zeroed.lateralG, 0.001)
        assertEquals(0.0, zeroed.longitudinalG, 0.001)
        assertTrue(zeroed.isCalibrated)

        val cornerSnap = gMeter.onAccelerationG(0.16 - 0.80, -0.21 - 0.60)
        assertEquals(0.80, cornerSnap.peakLeftG, 0.02)
        assertEquals(0.60, cornerSnap.peakBrakeG, 0.02)
        assertEquals(1.00, cornerSnap.maxCombinedG, 0.02)
    }

    @Test
    fun hypermilingAndBadges_detectsDfcoGlideAndUnlocksSmoothOperatorAndTrackBadges() {
        val hyper = HypermilingEngine()
        val settings = DriveSettings(fuelLitersPer100Km = 7.0)

        hyper.onStep(prevSpeedKmh = 70.0, currSpeedKmh = 70.0, dtMs = 5_000L, segmentMeters = 97.0, settings = settings)
        val isCoasting = hyper.onStep(prevSpeedKmh = 70.0, currSpeedKmh = 66.0, dtMs = 1_000L, segmentMeters = 19.0, settings = settings)
        assertTrue(isCoasting)
        val snap = hyper.snapshot(totalDistanceMeters = 116.0, trafficSharePercent = 0, hardBrakeCount = 0, rapidAccelCount = 0, isIdleStandby = false)
        assertEquals(EcoState.DFCO_COASTING, snap.ecoState)
        assertEquals(0.0, snap.instantFuelLPer100Km, 0.001)
        assertTrue(snap.coastingDistanceKm > 0.01)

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
        assertFalse(gate.shouldTrigger(118.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 1_000L))
        assertTrue(gate.shouldTrigger(122.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 2_000L))
        assertFalse(gate.shouldTrigger(124.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 4_000L))
        assertFalse(gate.shouldTrigger(116.5, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 8_000L))
        assertTrue(gate.shouldTrigger(121.0, 120.0, alertsEnabled = true, soundEnabled = true, nowMs = 10_000L))

        listOf(AppLanguage.ENGLISH, AppLanguage.TURKISH, AppLanguage.GERMAN, AppLanguage.CHINESE).forEach { lang ->
            val str = AppTranslations.resolve(lang)
            assertTrue(str.navPetrolhead.isNotBlank())
            assertEquals(12, str.badges.size)
            assertTrue(str.badgeCopy("smooth_operator").title.isNotBlank())
        }
    }
}
