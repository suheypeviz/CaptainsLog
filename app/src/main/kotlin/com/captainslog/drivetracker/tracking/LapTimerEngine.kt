package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.GpsSample
import com.captainslog.drivetracker.model.LapRecord
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.StartFinishGate
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class GateCrossingEvent(
    val completedLap: LapRecord?,
    val isNewPersonalBest: Boolean,
)

/**
 * Sub-second 2D line-segment intersection lap timer with S1/S2/S3 sector splits and live delta.
 */
class LapTimerEngine(
    private val minLapDurationMs: Long = 10_000L,
) {
    private var isActive = false
    private var isSimulated = false
    private var gate: StartFinishGate? = null
    private var hasCrossedStartGate = false

    private var lapStartMs: Long = 0L
    private var currentLapNumber: Int = 0
    private var currentLapDistanceMeters: Double = 0.0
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

    // Normalized distance (0..1) -> elapsed ms along personal best lap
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

    fun startSession(simulated: Boolean) {
        isActive = true
        isSimulated = simulated
        hasCrossedStartGate = false
        currentLapNumber = 0
        currentLapDistanceMeters = 0.0
        currentLapMaxSpeedKmh = 0.0
        currentLapPeakG = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
        currentSpeedKmh = 0.0
        prevSample = null
        currentLapCurve.clear()
        circuitPoints.clear()
    }

    fun stopSession() {
        isActive = false
        isSimulated = false
        currentSpeedKmh = 0.0
        prevSample = null
    }

    fun setStartFinishGate(
        latitude: Double,
        longitude: Double,
        headingDegrees: Float,
        nowMs: Long,
        gateWidthMeters: Double = 28.0,
    ) {
        gate = StartFinishGate(
            latitude = latitude,
            longitude = longitude,
            headingDegrees = ((headingDegrees % 360f) + 360f) % 360f,
            gateWidthMeters = gateWidthMeters,
            setAtTimestampMs = nowMs,
        )
        // Reset active lap timing cleanly for the new gate
        hasCrossedStartGate = false
        currentLapNumber = 0
        currentLapDistanceMeters = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
        referenceLapMeters = null
        bestLapTimeCurve = emptyList()
        currentLapCurve.clear()
    }

    fun setGateFromLatestPosition(nowMs: Long): Boolean {
        val lat = latestLat ?: return false
        val lon = latestLon ?: return false
        val heading = latestHeading ?: 0f
        setStartFinishGate(lat, lon, heading, nowMs)
        return true
    }

    fun clearGate() {
        gate = null
        hasCrossedStartGate = false
        currentLapNumber = 0
        currentLapDistanceMeters = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
    }

    fun resetLaps() {
        laps.clear()
        bestLapMs = null
        lastLapMs = null
        bestSector1Ms = null
        bestSector2Ms = null
        bestSector3Ms = null
        referenceLapMeters = null
        bestLapTimeCurve = emptyList()
        hasCrossedStartGate = false
        currentLapNumber = 0
        currentLapDistanceMeters = 0.0
        liveSector1Ms = null
        liveSector2Ms = null
    }

    fun onGpsSample(
        sample: GpsSample,
        combinedG: Double = 0.0,
    ): Pair<TrackSessionSnapshot, GateCrossingEvent?> {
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

        if (sample.bearingDegrees != null && derivedSpeed >= 2.0) {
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

        if (circuitPoints.size >= 900) {
            circuitPoints.removeAt(0)
        }
        circuitPoints.add(
            RoutePoint(
                latitude = sample.latitude,
                longitude = sample.longitude,
                speedKmh = derivedSpeed,
                timestampMs = sample.timestampMs,
                isTrafficStop = derivedSpeed < 3.0,
                combinedG = combinedG,
            )
        )

        var crossingEvent: GateCrossingEvent? = null
        val activeGate = gate

        if (prev != null && sample.timestampMs > prev.timestampMs) {
            val stepMeters = GeoMath.haversineMeters(
                prev.latitude,
                prev.longitude,
                sample.latitude,
                sample.longitude,
            )

            // Check 2D line-segment intersection with the Start/Finish gate
            val crossingFraction = if (activeGate != null && stepMeters in 0.5..250.0) {
                detectGateIntersectionFraction(activeGate, prev, sample)
            } else {
                null
            }

            if (crossingFraction != null) {
                val crossMs = prev.timestampMs +
                    (crossingFraction * (sample.timestampMs - prev.timestampMs)).toLong()

                if (!hasCrossedStartGate) {
                    // Initial crossing starts Lap 1!
                    hasCrossedStartGate = true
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
                } else if (crossMs - lapStartMs >= minLapDurationMs) {
                    // Completed a full timed lap!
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
                        // Normalize recorded distance curve to 0..1 for live delta on subsequent laps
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

                    // Immediately roll over into next lap
                    currentLapNumber++
                    lapStartMs = crossMs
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
            gate = gate,
            hasCrossedStartGate = hasCrossedStartGate,
            currentLapNumber = currentLapNumber,
            currentLapElapsedMs = elapsed,
            currentLapDistanceKm = currentLapDistanceMeters / 1000.0,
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
        /**
         * Projects [p1] and [p2] onto local East-North meters relative to [gate] and returns
         * the fractional crossing point `t in 0.0..1.0` if the trajectory crosses the gate
         * segment in the gate's forward heading direction.
         */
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

            // Heading 0° = North (+Y), 90° = East (+X)
            val rad = Math.toRadians(gate.headingDegrees.toDouble())
            val fwdX = sin(rad)
            val fwdY = cos(rad)

            val moveX = x2 - x1
            val moveY = y2 - y1
            val moveLen = kotlin.math.hypot(moveX, moveY)
            if (moveLen < 0.25) return null
            // Require crossing within ~70 degrees of the gate's forward heading direction
            val cosHeading = (moveX * fwdX + moveY * fwdY) / moveLen
            if (cosHeading < 0.35) return null

            // Gate line runs perpendicular to forward vector: (-perp * halfW) -> (+perp * halfW)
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
            if (kotlin.math.abs(rCrossS) < 1e-7) return null

            val qpx = gx1 - x1
            val qpy = gy1 - y1
            val t = (qpx * sy - qpy * sx) / rCrossS
            val u = (qpx * ry - qpy * rx) / rCrossS

            return if (t in 0.0..1.0 && u in 0.0..1.0) t else null
        }
    }
}

/**
 * Closed-loop GP circuit simulator (~1.1 km technical loop, ~26s laps) producing realistic
 * 5 Hz GPS fixes plus lateral & braking G-forces so Track Mode can be tested live anywhere.
 */
class CircuitTrackSimulator(
    private val centerLat: Double = 40.9517,
    private val centerLon: Double = 29.4050, // Istanbul Park inspired coordinates!
) {
    private var lapPhaseRad: Double = -0.18 // Starts just before Start/Finish gate!
    private var completedLoops: Int = 0
    private var prevSpeedMps: Double = 28.0
    private var prevBearingDeg: Float = 0f

    val defaultStartGate: StartFinishGate by lazy {
        val (lat, lon) = pointAtPhase(0.0)
        val (latAhead, lonAhead) = pointAtPhase(0.04)
        val heading = GeoMath.bearingDegrees(lat, lon, latAhead, lonAhead)
        StartFinishGate(
            latitude = lat,
            longitude = lon,
            headingDegrees = heading,
            gateWidthMeters = 32.0,
        )
    }

    data class CircuitSimTick(
        val sample: GpsSample,
        val lateralG: Double,
        val longitudinalG: Double,
    )

    fun nextTick(nowMs: Long, dtSec: Double = 0.25): CircuitSimTick {
        val (lat0, lon0) = pointAtPhase(lapPhaseRad)

        // Vary speed realistically around the circuit: fast main straight, hard braking into T1/T3, quick S-bends
        // Each subsequent lap is slightly sharper (+1.5%) so the driver sees Purple Personal Best deltas!
        val paceBoost = (1.0 + (completedLoops.coerceAtMost(4) * 0.018))
        val targetKmh = ((116.0 + 48.0 * cos(lapPhaseRad) + 22.0 * sin(2.0 * lapPhaseRad)) * paceBoost)
            .coerceIn(48.0, 184.0)
        val targetMps = targetKmh / 3.6
        val speedMps = prevSpeedMps + 0.38 * (targetMps - prevSpeedMps)

        // Circuit circumference ~ 1,120 meters -> angular step = distance / effectiveRadius
        val stepMeters = speedMps * dtSec
        val nextPhase = lapPhaseRad + (stepMeters / 178.0)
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
        // Technical GP figure-contour in meters around center
        val eastMeters = 210.0 * sin(theta) + 48.0 * sin(2.0 * theta)
        val northMeters = 145.0 * cos(theta) - 36.0 * cos(3.0 * theta)
        val dLat = northMeters / 111_320.0
        val dLon = eastMeters / (111_320.0 * cos(Math.toRadians(centerLat)))
        return (centerLat + dLat) to (centerLon + dLon)
    }
}
