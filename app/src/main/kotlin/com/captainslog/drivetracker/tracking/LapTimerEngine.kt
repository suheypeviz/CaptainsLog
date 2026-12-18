package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.LapRecord
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.StartFinishGate
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class GateCrossingEvent(
    val completedLap: LapRecord?,
    val isNewPersonalBest: Boolean,
)

/**
 * Petrolhead track lap timer.
 *
 * Automatically saves the initial GPS location as the Start Point when a track session begins
 * (if no gate was pre-locked), aligns the Start/Finish line perpendicular to the vehicle's
 * initial departure vector, and logs a new [LapRecord] with sub-second interpolation every
 * time the vehicle passes the saved Start Point again.
 */
class LapTimerEngine(
    private val minLapDurationMs: Long = 8_000L,
    private val leaveStartZoneMeters: Double = 32.0,
    private val proximityFallbackRadiusMeters: Double = 16.0,
) {
    private var isActive = false
    private var isSimulated = false
    private var autoCaptureStartOnFirstFix = true
    private var gate: StartFinishGate? = null
    private var hasCrossedStartGate = false
    private var hasLeftStartZone = false

    private var lapStartMs: Long = 0L
    private var currentLapNumber: Int = 0
    private var currentLapDistanceMeters: Double = 0.0
    private var totalTrackDistanceMeters: Double = 0.0
    private var currentLapMaxSpeedKmh: Double = 0.0
    private var currentLapPeakG: Double = 0.0

    private var referenceLapMeters: Double? = null
    private var liveSector1Ms: Long? = null
    private var liveSector2Ms: Long? = null

    private var bestLapMs: Long? = null
    private var lastLapMs: Long? = null
    private var bestSector1Ms: Long? = null
    private var bestSector2Ms: Long? = null
    private var bestSector3Ms: Long? = null

    private var bestLapTimeCurve: List<Pair<Double, Long>> = emptyList()
    private val currentLapCurve = ArrayList<Pair<Double, Long>>()

    private var currentSpeedKmh: Double = 0.0
    private var sessionMaxSpeedKmh: Double = 0.0
    private var latestLat: Double? = null
    private var latestLon: Double? = null
    private var latestHeading: Float? = null
    private var prevSample: GpsSample? = null

    private val laps = ArrayList<LapRecord>()
    private val circuitPoints = ArrayList<RoutePoint>()

    /**
     * Starts a Petrolhead track session. When [autoCaptureStartPoint] is true (the default),
     * the driver's initial GPS fix is automatically saved as the Start Point and Lap 1 begins immediately.
     */
    fun startSession(
        simulated: Boolean,
        autoCaptureStartPoint: Boolean = true,
    ) {
        isActive = true
        isSimulated = simulated
        autoCaptureStartOnFirstFix = autoCaptureStartPoint
        if (autoCaptureStartPoint) {
            gate = null
        }
        hasCrossedStartGate = false
        hasLeftStartZone = false
        currentLapNumber = 0
        currentLapDistanceMeters = 0.0
        totalTrackDistanceMeters = 0.0
        currentLapMaxSpeedKmh = 0.0
        currentLapPeakG = 0.0
        sessionMaxSpeedKmh = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
        currentSpeedKmh = 0.0
        prevSample = null
        laps.clear()
        bestLapMs = null
        lastLapMs = null
        bestSector1Ms = null
        bestSector2Ms = null
        bestSector3Ms = null
        referenceLapMeters = null
        bestLapTimeCurve = emptyList()
        currentLapCurve.clear()
        circuitPoints.clear()
    }

    fun stopSession() {
        isActive = false
        isSimulated = false
        currentSpeedKmh = 0.0
        prevSample = null
    }

    /**
     * Explicitly sets (or relocates) the Start Point and restarts Lap 1 timing if already active.
     */
    fun setStartFinishGate(
        latitude: Double,
        longitude: Double,
        headingDegrees: Float,
        nowMs: Long,
        gateWidthMeters: Double = 32.0,
        isHeadingKnown: Boolean = true,
    ) {
        gate = StartFinishGate(
            latitude = latitude,
            longitude = longitude,
            headingDegrees = ((headingDegrees % 360f) + 360f) % 360f,
            isHeadingAligned = isHeadingKnown,
            gateWidthMeters = gateWidthMeters,
            setAtTimestampMs = nowMs,
        )
        autoCaptureStartOnFirstFix = false
        hasLeftStartZone = false
        currentLapDistanceMeters = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
        referenceLapMeters = null
        bestLapTimeCurve = emptyList()
        currentLapCurve.clear()
        if (isActive) {
            hasCrossedStartGate = true
            currentLapNumber = (laps.size + 1)
            lapStartMs = nowMs
            currentLapMaxSpeedKmh = currentSpeedKmh
            currentLapPeakG = 0.0
            currentLapCurve.add(0.0 to 0L)
        } else {
            hasCrossedStartGate = false
            currentLapNumber = 0
        }
    }

    fun relocateStartPointToLatestFix(nowMs: Long): Boolean {
        val lat = latestLat ?: return false
        val lon = latestLon ?: return false
        val heading = latestHeading
        setStartFinishGate(
            latitude = lat,
            longitude = lon,
            headingDegrees = heading ?: 0f,
            nowMs = nowMs,
            isHeadingKnown = heading != null,
        )
        return true
    }

    fun resetLapsAndStartPoint(nowMs: Long = System.currentTimeMillis()) {
        laps.clear()
        bestLapMs = null
        lastLapMs = null
        bestSector1Ms = null
        bestSector2Ms = null
        bestSector3Ms = null
        referenceLapMeters = null
        bestLapTimeCurve = emptyList()
        currentLapCurve.clear()
        totalTrackDistanceMeters = 0.0
        sessionMaxSpeedKmh = 0.0

        val lat = latestLat
        val lon = latestLon
        if (isActive && lat != null && lon != null) {
            setStartFinishGate(
                latitude = lat,
                longitude = lon,
                headingDegrees = latestHeading ?: 0f,
                nowMs = nowMs,
                isHeadingKnown = latestHeading != null,
            )
        } else {
            gate = null
            autoCaptureStartOnFirstFix = true
            hasCrossedStartGate = false
            hasLeftStartZone = false
            currentLapNumber = 0
            currentLapDistanceMeters = 0.0
        }
    }

    fun onGpsSample(
        sample: GpsSample,
        combinedG: Double = 0.0,
    ): Pair<TrackSessionSnapshot, GateCrossingEvent?> {
        // Ignore very inaccurate initial fixes (>45m) while trying to lock a precise track start point
        if (sample.accuracyMeters != null && sample.accuracyMeters > 45f && gate == null) {
            return snapshot(sample.timestampMs) to null
        }

        latestLat = sample.latitude
        latestLon = sample.longitude

        val prev = prevSample
        val derivedSpeed = sample.reportedSpeedMps?.takeIf { it >= 0f }?.let { it * 3.6 }
            ?: if (prev != null && sample.timestampMs > prev.timestampMs) {
                val m = GeoMath.haversineMeters(prev.latitude, prev.longitude, sample.latitude, sample.longitude)
                (m / ((sample.timestampMs - prev.timestampMs) / 1000.0)) * 3.6
            } else {
                0.0
            }

        currentSpeedKmh = derivedSpeed
        if (derivedSpeed > sessionMaxSpeedKmh) sessionMaxSpeedKmh = derivedSpeed

        if (sample.bearingDegrees != null && derivedSpeed >= 2.5) {
            latestHeading = sample.bearingDegrees
        } else if (prev != null) {
            val stepM = GeoMath.haversineMeters(prev.latitude, prev.longitude, sample.latitude, sample.longitude)
            if (stepM >= 2.0) {
                latestHeading = GeoMath.bearingDegrees(prev.latitude, prev.longitude, sample.latitude, sample.longitude)
            }
        }

        if (!isActive) {
            prevSample = sample
            return snapshot(sample.timestampMs) to null
        }

        // 1. Auto-save the first valid GPS fix as the Start Point and begin Lap 1 immediately!
        if (gate == null && autoCaptureStartOnFirstFix) {
            val hasInitialBearing = sample.bearingDegrees != null && derivedSpeed >= 4.0
            gate = StartFinishGate(
                latitude = sample.latitude,
                longitude = sample.longitude,
                headingDegrees = if (hasInitialBearing) sample.bearingDegrees!! else 0f,
                isHeadingAligned = hasInitialBearing,
                gateWidthMeters = 32.0,
                setAtTimestampMs = sample.timestampMs,
            )
            hasCrossedStartGate = true
            hasLeftStartZone = false
            currentLapNumber = 1
            lapStartMs = sample.timestampMs
            currentLapDistanceMeters = 0.0
            currentLapMaxSpeedKmh = derivedSpeed
            currentLapPeakG = combinedG
            liveSector1Ms = null
            liveSector2Ms = null
            currentLapCurve.clear()
            currentLapCurve.add(0.0 to 0L)

            appendCircuitPoint(sample, derivedSpeed, combinedG)
            prevSample = sample
            return snapshot(sample.timestampMs) to null
        }

        appendCircuitPoint(sample, derivedSpeed, combinedG)

        var crossingEvent: GateCrossingEvent? = null
        val currentGate = gate

        if (currentGate != null) {
            val distFromGateMeters = GeoMath.haversineMeters(
                currentGate.latitude,
                currentGate.longitude,
                sample.latitude,
                sample.longitude,
            )

            // Refine gate forward heading from actual departure trajectory once 10m+ out of the start point
            if (!currentGate.isHeadingAligned && distFromGateMeters >= 10.0) {
                val departureBearing = GeoMath.bearingDegrees(
                    currentGate.latitude,
                    currentGate.longitude,
                    sample.latitude,
                    sample.longitude,
                )
                gate = currentGate.copy(
                    headingDegrees = departureBearing,
                    isHeadingAligned = true,
                )
            }

            if (hasCrossedStartGate && distFromGateMeters >= leaveStartZoneMeters) {
                hasLeftStartZone = true
            }
        }

        val activeGate = gate
        if (prev != null && activeGate != null && sample.timestampMs > prev.timestampMs) {
            val stepMeters = GeoMath.haversineMeters(
                prev.latitude,
                prev.longitude,
                sample.latitude,
                sample.longitude,
            )
            if (stepMeters in 0.2..280.0) {
                totalTrackDistanceMeters += stepMeters
            }

            // Detect crossing: either 2D perpendicular gate intersection OR closest-approach pass within radius
            val crossingFraction = if (stepMeters in 0.5..260.0) {
                detectGateIntersectionFraction(activeGate, prev, sample)
                    ?: if (hasLeftStartZone) {
                        detectProximityPassFraction(
                            gate = activeGate,
                            p1 = prev,
                            p2 = sample,
                            radiusMeters = proximityFallbackRadiusMeters,
                        )
                    } else {
                        null
                    }
            } else {
                null
            }

            if (crossingFraction != null) {
                val crossMs = prev.timestampMs +
                    (crossingFraction * (sample.timestampMs - prev.timestampMs)).toLong()

                if (!hasCrossedStartGate) {
                    // Pre-placed gate crossed for the first time -> starts Lap 1!
                    hasCrossedStartGate = true
                    hasLeftStartZone = false
                    currentLapNumber = 1
                    lapStartMs = crossMs
                    currentLapDistanceMeters = stepMeters * (1.0 - crossingFraction)
                    currentLapMaxSpeedKmh = derivedSpeed
                    currentLapPeakG = combinedG
                    liveSector1Ms = null
                    liveSector2Ms = null
                    currentLapCurve.clear()
                    currentLapCurve.add(0.0 to 0L)
                    crossingEvent = GateCrossingEvent(completedLap = null, isNewPersonalBest = false)
                } else if (hasLeftStartZone && crossMs - lapStartMs >= minLapDurationMs) {
                    // Passed the saved Start Point again after driving a lap -> record completed lap!
                    val lapDurationMs = crossMs - lapStartMs
                    val totalLapMeters = currentLapDistanceMeters + (stepMeters * crossingFraction)
                    val totalLapKm = totalLapMeters / 1000.0
                    currentLapMaxSpeedKmh = max(currentLapMaxSpeedKmh, derivedSpeed)
                    currentLapPeakG = max(currentLapPeakG, combinedG)

                    val s1 = liveSector1Ms ?: (lapDurationMs / 3L)
                    val s2Cumulative = liveSector2Ms ?: ((lapDurationMs * 2L) / 3L)
                    val s2 = (s2Cumulative - s1).coerceAtLeast(100L)
                    val s3 = (lapDurationMs - s2Cumulative).coerceAtLeast(100L)

                    val prevBest = bestLapMs
                    val isPb = prevBest == null || lapDurationMs < prevBest
                    val delta = prevBest?.let { lapDurationMs - it }

                    if (isPb) {
                        bestLapMs = lapDurationMs
                        val denom = totalLapMeters.coerceAtLeast(10.0)
                        val normalized = ArrayList<Pair<Double, Long>>(currentLapCurve.size + 1)
                        for ((distM, elapsed) in currentLapCurve) {
                            normalized.add((distM / denom).coerceIn(0.0, 1.0) to elapsed)
                        }
                        normalized.add(1.0 to lapDurationMs)
                        bestLapTimeCurve = normalized
                    }
                    if (referenceLapMeters == null || isPb) {
                        referenceLapMeters = totalLapMeters.coerceAtLeast(50.0)
                    }

                    bestSector1Ms = bestSector1Ms?.let { min(it, s1) } ?: s1
                    bestSector2Ms = bestSector2Ms?.let { min(it, s2) } ?: s2
                    bestSector3Ms = bestSector3Ms?.let { min(it, s3) } ?: s3
                    lastLapMs = lapDurationMs

                    val avgKmh = if (lapDurationMs > 0L) {
                        totalLapKm / (lapDurationMs / 3_600_000.0)
                    } else {
                        0.0
                    }

                    val completed = LapRecord(
                        lapNumber = currentLapNumber,
                        lapDurationMs = lapDurationMs,
                        deltaToBestMs = delta,
                        sector1Ms = s1,
                        sector2Ms = s2,
                        sector3Ms = s3,
                        maxSpeedKmh = currentLapMaxSpeedKmh,
                        avgSpeedKmh = avgKmh,
                        peakG = currentLapPeakG,
                        distanceKm = totalLapKm,
                        isPersonalBest = isPb,
                    )
                    laps.add(0, completed)

                    // Roll immediately into the next lap
                    currentLapNumber++
                    lapStartMs = crossMs
                    hasLeftStartZone = false
                    currentLapDistanceMeters = stepMeters * (1.0 - crossingFraction)
                    currentLapMaxSpeedKmh = derivedSpeed
                    currentLapPeakG = combinedG
                    liveSector1Ms = null
                    liveSector2Ms = null
                    currentLapCurve.clear()
                    currentLapCurve.add(0.0 to 0L)
                    crossingEvent = GateCrossingEvent(completedLap = completed, isNewPersonalBest = isPb)
                } else {
                    accumulateCurrentLapProgress(sample.timestampMs, stepMeters, derivedSpeed, combinedG)
                }
            } else if (hasCrossedStartGate) {
                accumulateCurrentLapProgress(sample.timestampMs, stepMeters, derivedSpeed, combinedG)
            }
        }

        prevSample = sample
        return snapshot(sample.timestampMs) to crossingEvent
    }

    private fun appendCircuitPoint(sample: GpsSample, speedKmh: Double, combinedG: Double) {
        if (circuitPoints.size >= 900) {
            circuitPoints.removeAt(0)
        }
        circuitPoints.add(
            RoutePoint(
                latitude = sample.latitude,
                longitude = sample.longitude,
                speedKmh = speedKmh,
                timestampMs = sample.timestampMs,
                isTrafficStop = false,
                combinedG = combinedG,
            )
        )
    }

    private fun accumulateCurrentLapProgress(
        nowMs: Long,
        stepMeters: Double,
        speedKmh: Double,
        combinedG: Double,
    ) {
        currentLapDistanceMeters += stepMeters
        currentLapMaxSpeedKmh = max(currentLapMaxSpeedKmh, speedKmh)
        currentLapPeakG = max(currentLapPeakG, combinedG)
        val elapsed = (nowMs - lapStartMs).coerceAtLeast(0L)
        currentLapCurve.add(currentLapDistanceMeters to elapsed)

        val refMeters = referenceLapMeters
        if (refMeters != null && refMeters > 30.0) {
            val frac = currentLapDistanceMeters / refMeters
            if (liveSector1Ms == null && frac >= 0.333) {
                liveSector1Ms = elapsed
            }
            if (liveSector2Ms == null && frac >= 0.667) {
                liveSector2Ms = elapsed
            }
        }
    }

    fun snapshot(nowMs: Long = System.currentTimeMillis()): TrackSessionSnapshot {
        val elapsed = if (isActive && hasCrossedStartGate && lapStartMs > 0L) {
            (nowMs - lapStartMs).coerceAtLeast(0L)
        } else {
            0L
        }

        val refMeters = referenceLapMeters
        val sector = when {
            !hasCrossedStartGate || refMeters == null -> 1
            currentLapDistanceMeters < refMeters * 0.333 -> 1
            currentLapDistanceMeters < refMeters * 0.667 -> 2
            else -> 3
        }

        val liveDelta = if (hasCrossedStartGate && refMeters != null && bestLapTimeCurve.size >= 2) {
            val frac = (currentLapDistanceMeters / refMeters).coerceIn(0.0, 1.0)
            if (frac >= 0.03) {
                val expectedBestMs = interpolateBestTimeAtFraction(frac)
                elapsed - expectedBestMs
            } else {
                null
            }
        } else {
            null
        }

        return TrackSessionSnapshot(
            isActive = isActive,
            isSimulated = isSimulated,
            waitingForGpsStartPoint = isActive && gate == null,
            gate = gate,
            hasCrossedStartGate = hasCrossedStartGate,
            currentLapNumber = currentLapNumber,
            currentLapElapsedMs = elapsed,
            currentLapDistanceKm = currentLapDistanceMeters / 1000.0,
            totalTrackDistanceKm = totalTrackDistanceMeters / 1000.0,
            liveDeltaMs = liveDelta,
            currentSector = sector,
            liveSector1Ms = liveSector1Ms,
            liveSector2Ms = liveSector2Ms?.let { s2Cum ->
                (s2Cum - (liveSector1Ms ?: 0L)).coerceAtLeast(0L)
            },
            bestLapMs = bestLapMs,
            lastLapMs = lastLapMs,
            bestSector1Ms = bestSector1Ms,
            bestSector2Ms = bestSector2Ms,
            bestSector3Ms = bestSector3Ms,
            currentSpeedKmh = currentSpeedKmh,
            sessionMaxSpeedKmh = sessionMaxSpeedKmh,
            latestLatitude = latestLat,
            latestLongitude = latestLon,
            latestHeadingDegrees = latestHeading,
            laps = laps.toList(),
            circuitPoints = circuitPoints.toList(),
        )
    }

    private fun interpolateBestTimeAtFraction(fraction: Double): Long {
        val curve = bestLapTimeCurve
        if (curve.isEmpty()) return 0L
        if (fraction <= curve.first().first) return curve.first().second
        for (i in 0 until curve.lastIndex) {
            val (f0, t0) = curve[i]
            val (f1, t1) = curve[i + 1]
            if (fraction in f0..f1) {
                val span = (f1 - f0).coerceAtLeast(0.0001)
                val alpha = (fraction - f0) / span
                return t0 + (alpha * (t1 - t0)).toLong()
            }
        }
        return curve.last().second
    }

    companion object {
        fun detectGateIntersectionFraction(
            gate: StartFinishGate,
            p1: GpsSample,
            p2: GpsSample,
        ): Double? {
            val metersPerDegLat = 111_320.0
            val metersPerDegLon = 111_320.0 * cos(Math.toRadians(gate.latitude)).coerceAtLeast(0.1)

            val x1 = (p1.longitude - gate.longitude) * metersPerDegLon
            val y1 = (p1.latitude - gate.latitude) * metersPerDegLat
            val x2 = (p2.longitude - gate.longitude) * metersPerDegLon
            val y2 = (p2.latitude - gate.latitude) * metersPerDegLat

            val rad = Math.toRadians(gate.headingDegrees.toDouble())
            val fwdX = sin(rad)
            val fwdY = cos(rad)

            val moveX = x2 - x1
            val moveY = y2 - y1
            val moveLen = hypot(moveX, moveY)
            if (moveLen < 0.25) return null

            if (gate.isHeadingAligned) {
                val cosHeading = (moveX * fwdX + moveY * fwdY) / moveLen
                if (cosHeading < 0.30) return null
            }

            val halfW = gate.gateWidthMeters / 2.0
            val perpX = cos(rad)
            val perpY = -sin(rad)

            val gx1 = -perpX * halfW
            val gy1 = -perpY * halfW
            val gx2 = perpX * halfW
            val gy2 = perpY * halfW

            val rx = x2 - x1
            val ry = y2 - y1
            val sx = gx2 - gx1
            val sy = gy2 - gy1

            val rCrossS = rx * sy - ry * sx
            if (abs(rCrossS) < 1e-7) return null

            val qpx = gx1 - x1
            val qpy = gy1 - y1
            val t = (qpx * sy - qpy * sx) / rCrossS
            val u = (qpx * ry - qpy * rx) / rCrossS

            return if (t in 0.0..1.0 && u in 0.0..1.0) t else null
        }

        /**
         * Fallback detector when passing within [radiusMeters] of the saved Start Point
         * (e.g., if the start point was captured on a curved track section). Triggers at the
         * step where the vehicle crosses the perpendicular plane (`dot(pos, fwd) == 0`) within radius.
         */
        fun detectProximityPassFraction(
            gate: StartFinishGate,
            p1: GpsSample,
            p2: GpsSample,
            radiusMeters: Double,
        ): Double? {
            val metersPerDegLat = 111_320.0
            val metersPerDegLon = 111_320.0 * cos(Math.toRadians(gate.latitude)).coerceAtLeast(0.1)

            val x1 = (p1.longitude - gate.longitude) * metersPerDegLon
            val y1 = (p1.latitude - gate.latitude) * metersPerDegLat
            val x2 = (p2.longitude - gate.longitude) * metersPerDegLon
            val y2 = (p2.latitude - gate.latitude) * metersPerDegLat

            val dx = x2 - x1
            val dy = y2 - y1
            val segLenSq = dx * dx + dy * dy
            if (segLenSq < 0.05) return null

            // Closest approach parameter t along p1 -> p2 to origin (0,0)
            val tClosest = (-(x1 * dx + y1 * dy) / segLenSq).coerceIn(0.0, 1.0)
            val cx = x1 + tClosest * dx
            val cy = y1 + tClosest * dy
            if (hypot(cx, cy) > radiusMeters) return null

            if (gate.isHeadingAligned) {
                val rad = Math.toRadians(gate.headingDegrees.toDouble())
                val fwdX = sin(rad)
                val fwdY = cos(rad)
                val proj1 = x1 * fwdX + y1 * fwdY
                val proj2 = x2 * fwdX + y2 * fwdY
                // Must cross from behind start point (proj1 <= 0) to ahead of start point (proj2 > 0)
                if (proj1 <= 0.0 && proj2 > 0.0) {
                    return (-proj1 / (proj2 - proj1).coerceAtLeast(0.01)).coerceIn(0.0, 1.0)
                }
                return null
            }

            // If heading wasn't aligned yet, trigger when p2 starts moving away after entering radius
            val d1 = hypot(x1, y1)
            val d2 = hypot(x2, y2)
            return if (d1 <= radiusMeters && d2 > d1) tClosest else null
        }
    }
}

/**
 * Closed-loop GP circuit simulator (~1.1 km technical loop, ~24s laps) starting right at the
 * Start Point (phase = 0.0) so the very first simulated GPS fix is saved as the Start Point,
 * and every subsequent pass logs a new lap time!
 */
class CircuitTrackSimulator(
    private val centerLat: Double = 40.9517,
    private val centerLon: Double = 29.4050,
) {
    private var lapPhaseRad: Double = 0.0
    private var isFirstSample: Boolean = true
    private var completedLoops: Int = 0
    private var prevSpeedMps: Double = 0.5
    private var prevBearingDeg: Float = 0f

    data class CircuitSimTick(
        val sample: GpsSample,
        val lateralG: Double,
        val longitudinalG: Double,
    )

    fun nextTick(nowMs: Long, dtSec: Double = 0.25): CircuitSimTick {
        if (isFirstSample) {
            isFirstSample = false
            val (lat0, lon0) = pointAtPhase(0.0)
            val (latAhead, lonAhead) = pointAtPhase(0.03)
            val initialBearing = GeoMath.bearingDegrees(lat0, lon0, latAhead, lonAhead)
            prevBearingDeg = initialBearing
            prevSpeedMps = 0.4
            return CircuitSimTick(
                sample = GpsSample(
                    latitude = lat0,
                    longitude = lon0,
                    timestampMs = nowMs,
                    reportedSpeedMps = 0.4f,
                    accuracyMeters = 3.0f,
                    altitudeMeters = 125.0,
                    bearingDegrees = initialBearing,
                ),
                lateralG = 0.0,
                longitudinalG = 0.0,
            )
        }

        val (lat0, lon0) = pointAtPhase(lapPhaseRad)

        val paceBoost = 1.0 + (completedLoops.coerceAtMost(4) * 0.02)
        val targetKmh = ((122.0 + 48.0 * cos(lapPhaseRad) + 22.0 * sin(2.0 * lapPhaseRad)) * paceBoost)
            .coerceIn(52.0, 188.0)
        val targetMps = targetKmh / 3.6
        // Standing launch acceleration from rest on Lap 1!
        val accelAlpha = if (prevSpeedMps < 28.0 && completedLoops == 0) 0.22 else 0.38
        val speedMps = prevSpeedMps + accelAlpha * (targetMps - prevSpeedMps)

        val stepMeters = speedMps * dtSec
        val nextPhase = lapPhaseRad + (stepMeters / 172.0)
        if (lapPhaseRad < 2.0 * PI && nextPhase >= 2.0 * PI) {
            completedLoops++
        }
        lapPhaseRad = nextPhase % (2.0 * PI)

        val (lat1, lon1) = pointAtPhase(lapPhaseRad)
        val bearing = GeoMath.bearingDegrees(lat0, lon0, lat1, lon1)

        val longG = ((speedMps - prevSpeedMps) / dtSec / 9.80665).coerceIn(-1.25, 0.95)
        var dYawDeg = (bearing - prevBearingDeg).toDouble()
        if (dYawDeg > 180.0) dYawDeg -= 360.0
        if (dYawDeg < -180.0) dYawDeg += 360.0
        val yawRateRadPerSec = Math.toRadians(dYawDeg) / dtSec
        val latG = ((speedMps * yawRateRadPerSec) / 9.80665).coerceIn(-1.25, 1.25)

        prevSpeedMps = speedMps
        prevBearingDeg = bearing

        return CircuitSimTick(
            sample = GpsSample(
                latitude = lat1,
                longitude = lon1,
                timestampMs = nowMs,
                reportedSpeedMps = speedMps.toFloat(),
                accuracyMeters = 3.0f,
                altitudeMeters = 125.0 + 9.0 * sin(lapPhaseRad * 2.0),
                bearingDegrees = bearing,
            ),
            lateralG = latG,
            longitudinalG = longG,
        )
    }

    private fun pointAtPhase(theta: Double): Pair<Double, Double> {
        val eastMeters = 205.0 * sin(theta) + 46.0 * sin(2.0 * theta)
        val northMeters = 140.0 * cos(theta) - 34.0 * cos(3.0 * theta)
        val dLat = northMeters / 111_320.0
        val dLon = eastMeters / (111_320.0 * cos(Math.toRadians(centerLat)))
        return (centerLat + dLat) to (centerLon + dLon)
    }
}
