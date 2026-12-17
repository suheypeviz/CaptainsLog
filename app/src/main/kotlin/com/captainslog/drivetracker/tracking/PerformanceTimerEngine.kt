package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.PerformanceBenchmarks
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Motorsport drag, roll-on, braking, quarter-mile, and physics-based wheel power engine.
 */
class PerformanceTimerEngine {
    private var best0To60Sec: Double? = null
    private var best0To100Sec: Double? = null
    private var best80To120Sec: Double? = null
    private var best100To0Sec: Double? = null
    private var best100To0Meters: Double? = null
    private var bestQuarterMileSec: Double? = null
    private var bestQuarterMileTrapKmh: Double? = null

    private var currentHp: Int = 0
    private var currentKw: Int = 0
    private var peakHp: Int = 0
    private var peakKw: Int = 0

    // Standing start state
    private var launchArmed: Boolean = true
    private var launchActive: Boolean = false
    private var launchStartMs: Long = 0L
    private var launchDistanceMeters: Double = 0.0
    private var hit60InCurrentLaunch: Boolean = false
    private var hit100InCurrentLaunch: Boolean = false
    private var hitQuarterInCurrentLaunch: Boolean = false

    // 80-120 roll-on state
    private var roll80StartMs: Long? = null

    // 100-0 braking state
    private var armed100Brake: Boolean = false
    private var brake100StartMs: Long? = null
    private var brake100Meters: Double = 0.0

    private var prevSpeedKmh: Double? = null
    private var prevTimestampMs: Long = 0L

    fun reset() {
        best0To60Sec = null
        best0To100Sec = null
        best80To120Sec = null
        best100To0Sec = null
        best100To0Meters = null
        bestQuarterMileSec = null
        bestQuarterMileTrapKmh = null
        currentHp = 0
        currentKw = 0
        peakHp = 0
        peakKw = 0
        clearTransientRuns()
    }

    fun clearTransientRuns() {
        launchArmed = true
        launchActive = false
        launchStartMs = 0L
        launchDistanceMeters = 0.0
        hit60InCurrentLaunch = false
        hit100InCurrentLaunch = false
        hitQuarterInCurrentLaunch = false
        roll80StartMs = null
        armed100Brake = false
        brake100StartMs = null
        brake100Meters = 0.0
        prevSpeedKmh = null
        prevTimestampMs = 0L
    }

    /**
     * Updates acceleration/braking runs and real-time wheel HP/kW estimate.
     * Returns `true` if a new 0-100 km/h benchmark was completed on this sample.
     */
    fun onSpeedSample(
        speedKmh: Double,
        timestampMs: Long,
        vehicleMassKg: Double,
    ): Pair<PerformanceBenchmarks, Boolean> {
        var completedNew0To100 = false
        val lastSpeed = prevSpeedKmh
        val dtSec = if (lastSpeed != null && timestampMs > prevTimestampMs) {
            (timestampMs - prevTimestampMs) / 1000.0
        } else {
            0.0
        }

        if (lastSpeed != null && dtSec in 0.05..5.0) {
            val vPrev = lastSpeed / 3.6
            val vCurr = speedKmh / 3.6
            val vMean = (vPrev + vCurr) * 0.5
            val stepMeters = vMean * dtSec
            val accelMps2 = (vCurr - vPrev) / dtSec

            // Physics power estimate: P = (m*a + F_aero + F_roll) * v
            if (vMean >= 1.5 && accelMps2 > -0.15) {
                val fInertial = vehicleMassKg * accelMps2.coerceAtLeast(0.0)
                val fAero = 0.5 * 1.225 * 0.64 * vMean * vMean
                val fRoll = vehicleMassKg * 9.80665 * 0.012
                val watts = ((fInertial + fAero + fRoll) * vMean).coerceIn(0.0, 900_000.0)
                val kw = (watts / 1000.0).roundToInt()
                val hp = (watts / 745.7).roundToInt()
                currentKw = ((currentKw * 0.45) + (kw * 0.55)).roundToInt()
                currentHp = ((currentHp * 0.45) + (hp * 0.55)).roundToInt()
                if (currentKw > peakKw) peakKw = currentKw
                if (currentHp > peakHp) peakHp = currentHp
            } else {
                currentKw = (currentKw * 0.5).roundToInt()
                currentHp = (currentHp * 0.5).roundToInt()
            }

            // Re-arm standing launch when nearly stopped
            if (speedKmh < 2.2) {
                launchArmed = true
                launchActive = false
            }

            // Start launch clock when accelerating across 2.5 km/h from a stop
            if (launchArmed && !launchActive && lastSpeed < 3.0 && speedKmh >= 2.5) {
                val frac = ((2.5 - lastSpeed) / (speedKmh - lastSpeed).coerceAtLeast(0.1)).coerceIn(0.0, 1.0)
                launchStartMs = prevTimestampMs + (frac * dtSec * 1000.0).toLong()
                launchDistanceMeters = stepMeters * (1.0 - frac)
                launchActive = true
                launchArmed = false
                hit60InCurrentLaunch = false
                hit100InCurrentLaunch = false
                hitQuarterInCurrentLaunch = false
            } else if (launchActive) {
                launchDistanceMeters += stepMeters
                val elapsedSec = (timestampMs - launchStartMs) / 1000.0
                if (elapsedSec > 35.0 || speedKmh < lastSpeed - 8.0) {
                    launchActive = false
                } else {
                    if (!hit60InCurrentLaunch && speedKmh >= 60.0) {
                        val crossMs = interpolateCrossingMs(lastSpeed, speedKmh, 60.0, prevTimestampMs, timestampMs)
                        val runSec = ((crossMs - launchStartMs) / 1000.0).coerceAtLeast(0.5)
                        best0To60Sec = best0To60Sec?.let { min(it, runSec) } ?: runSec
                        hit60InCurrentLaunch = true
                    }
                    if (!hit100InCurrentLaunch && speedKmh >= 100.0) {
                        val crossMs = interpolateCrossingMs(lastSpeed, speedKmh, 100.0, prevTimestampMs, timestampMs)
                        val runSec = ((crossMs - launchStartMs) / 1000.0).coerceAtLeast(1.0)
                        best0To100Sec = best0To100Sec?.let { min(it, runSec) } ?: runSec
                        hit100InCurrentLaunch = true
                        completedNew0To100 = true
                    }
                    if (!hitQuarterInCurrentLaunch && launchDistanceMeters >= 402.336) {
                        val overshoot = launchDistanceMeters - 402.336
                        val fracInStep = if (stepMeters > 0.01) (1.0 - overshoot / stepMeters).coerceIn(0.0, 1.0) else 1.0
                        val crossMs = prevTimestampMs + (fracInStep * (timestampMs - prevTimestampMs)).toLong()
                        val quarterSec = ((crossMs - launchStartMs) / 1000.0).coerceAtLeast(5.0)
                        if (bestQuarterMileSec == null || quarterSec < bestQuarterMileSec!!) {
                            bestQuarterMileSec = quarterSec
                            bestQuarterMileTrapKmh = lastSpeed + fracInStep * (speedKmh - lastSpeed)
                        }
                        hitQuarterInCurrentLaunch = true
                        launchActive = false
                    }
                }
            }

            // 80 -> 120 km/h roll-on
            if (lastSpeed < 80.0 && speedKmh >= 80.0) {
                roll80StartMs = interpolateCrossingMs(lastSpeed, speedKmh, 80.0, prevTimestampMs, timestampMs)
            }
            val rStart = roll80StartMs
            if (rStart != null) {
                if (speedKmh < 76.0 || (timestampMs - rStart) > 25_000L) {
                    roll80StartMs = null
                } else if (speedKmh >= 120.0) {
                    val cross120 = interpolateCrossingMs(lastSpeed, speedKmh, 120.0, prevTimestampMs, timestampMs)
                    val rollSec = ((cross120 - rStart) / 1000.0).coerceAtLeast(0.5)
                    best80To120Sec = best80To120Sec?.let { min(it, rollSec) } ?: rollSec
                    roll80StartMs = null
                }
            }

            // 100 -> 0 km/h braking test
            if (speedKmh >= 100.0) {
                armed100Brake = true
                brake100StartMs = null
                brake100Meters = 0.0
            } else if (armed100Brake && brake100StartMs == null && lastSpeed >= 100.0 && accelMps2 <= -1.8) {
                val cross100 = interpolateCrossingMs(lastSpeed, speedKmh, 100.0, prevTimestampMs, timestampMs)
                val fracAfter = ((timestampMs - cross100).toDouble() / (timestampMs - prevTimestampMs).coerceAtLeast(1L))
                    .coerceIn(0.0, 1.0)
                brake100StartMs = cross100
                brake100Meters = stepMeters * fracAfter
            } else if (brake100StartMs != null) {
                brake100Meters += stepMeters
                val elapsedBrakeSec = (timestampMs - brake100StartMs!!) / 1000.0
                if (speedKmh > lastSpeed + 3.0 || elapsedBrakeSec > 12.0) {
                    armed100Brake = false
                    brake100StartMs = null
                } else if (speedKmh <= 2.0) {
                    if (best100To0Sec == null || elapsedBrakeSec < best100To0Sec!!) {
                        best100To0Sec = elapsedBrakeSec.coerceAtLeast(1.5)
                        best100To0Meters = brake100Meters.coerceAtLeast(20.0)
                    }
                    armed100Brake = false
                    brake100StartMs = null
                }
            }
        }

        prevSpeedKmh = speedKmh
        prevTimestampMs = timestampMs
        return snapshot() to completedNew0To100
    }

    fun snapshot(): PerformanceBenchmarks = PerformanceBenchmarks(
        best0To60Sec = best0To60Sec,
        best0To100Sec = best0To100Sec,
        best80To120Sec = best80To120Sec,
        best100To0Sec = best100To0Sec,
        best100To0Meters = best100To0Meters,
        bestQuarterMileSec = bestQuarterMileSec,
        bestQuarterMileTrapKmh = bestQuarterMileTrapKmh,
        currentEstimatedHp = currentHp,
        currentEstimatedKw = currentKw,
        peakEstimatedHp = peakHp,
        peakEstimatedKw = peakKw,
        isLaunchArmed = launchArmed,
    )

    private fun interpolateCrossingMs(
        v0: Double,
        v1: Double,
        target: Double,
        t0: Long,
        t1: Long,
    ): Long {
        val span = v1 - v0
        if (kotlin.math.abs(span) < 0.001) return t1
        val frac = ((target - v0) / span).coerceIn(0.0, 1.0)
        return t0 + (frac * (t1 - t0)).toLong()
    }
}
