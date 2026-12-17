package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.EcoState
import com.captainslog.drivetracker.model.HypermilingSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Physics-informed hypermiling & fuel-economy analyzer tracking DFCO zero-fuel coasting,
 * aerodynamic drag load, braking kinetic heat loss, and a 0-100 Eco Score.
 */
class HypermilingEngine {
    private var totalFuelLiters: Double = 0.0
    private var idleFuelLiters: Double = 0.0
    private var coastingMeters: Double = 0.0
    private var sweetSpotMeters: Double = 0.0
    private var highAeroMeters: Double = 0.0
    private var brakingEnergyLostWh: Double = 0.0
    private var instantLPer100Km: Double = 0.0
    private var currentEcoState: EcoState = EcoState.STANDBY

    fun reset() {
        totalFuelLiters = 0.0
        idleFuelLiters = 0.0
        coastingMeters = 0.0
        sweetSpotMeters = 0.0
        highAeroMeters = 0.0
        brakingEnergyLostWh = 0.0
        instantLPer100Km = 0.0
        currentEcoState = EcoState.STANDBY
    }

    /**
     * Processes one kinematic step and returns whether the vehicle is currently in DFCO zero-fuel glide.
     */
    fun onStep(
        prevSpeedKmh: Double,
        currSpeedKmh: Double,
        dtMs: Long,
        segmentMeters: Double,
        settings: DriveSettings,
    ): Boolean {
        if (dtMs <= 0L) return false
        val dtHours = dtMs / 3_600_000.0
        val dtSec = dtMs / 1000.0
        val baseRate = settings.fuelLitersPer100Km.coerceAtLeast(2.0)

        if (currSpeedKmh < settings.trafficThresholdKmh) {
            val idleBurn = dtHours * settings.idleFuelLitersPerHour
            idleFuelLiters += idleBurn
            totalFuelLiters += idleBurn
            instantLPer100Km = 0.0
            currentEcoState = EcoState.TRAFFIC_IDLE
            return false
        }

        val accelKmhPerSec = if (dtSec > 0.05) (currSpeedKmh - prevSpeedKmh) / dtSec else 0.0
        val accelMps2 = accelKmhPerSec / 3.6

        // Deceleration Fuel Cut-Off (DFCO): gentle engine-braking glide >= 18 km/h
        val isDfcoGlide = currSpeedKmh >= 18.0 && accelKmhPerSec in -7.8..-0.40
        if (isDfcoGlide) {
            coastingMeters += segmentMeters
            instantLPer100Km = 0.0
            currentEcoState = EcoState.DFCO_COASTING
            return true
        }

        // Kinetic energy lost to friction brakes during sharp braking
        if (accelMps2 < -1.55 && prevSpeedKmh > currSpeedKmh) {
            val v0 = prevSpeedKmh / 3.6
            val v1 = currSpeedKmh / 3.6
            val deltaJoules = 0.5 * settings.vehicleMassKg * max(0.0, v0 * v0 - v1 * v1)
            // Assume ~75% goes into brake heat rather than aero/rolling drag
            brakingEnergyLostWh += (deltaJoules * 0.75) / 3600.0
        }

        // Speed & throttle load multiplier around vehicle baseline L/100km
        val aeroFactor = when {
            currSpeedKmh in 48.0..86.0 -> 0.84
            currSpeedKmh < 48.0 -> 1.08 + ((48.0 - currSpeedKmh) * 0.008)
            else -> 0.88 + 0.00016 * (currSpeedKmh - 82.0).pow(2)
        }
        val loadFactor = if (accelKmhPerSec > 0.3) {
            (1.0 + accelKmhPerSec * 0.16).coerceAtMost(2.55)
        } else {
            0.94
        }

        val stepRateLPer100 = (baseRate * aeroFactor * loadFactor).coerceIn(1.2, 32.0)
        instantLPer100Km = (instantLPer100Km * 0.35) + (stepRateLPer100 * 0.65)

        val stepKm = segmentMeters / 1000.0
        totalFuelLiters += (stepKm / 100.0) * stepRateLPer100

        currentEcoState = when {
            accelKmhPerSec >= 3.8 -> EcoState.HEAVY_LOAD
            currSpeedKmh > 105.0 -> {
                highAeroMeters += segmentMeters
                EcoState.HIGH_AERO_DRAG
            }
            currSpeedKmh in 48.0..86.0 && abs(accelKmhPerSec) <= 2.4 -> {
                sweetSpotMeters += segmentMeters
                EcoState.AERO_SWEET_SPOT
            }
            else -> EcoState.CRUISING
        }
        return false
    }

    fun onIdleTick(dtMs: Long, settings: DriveSettings) {
        if (dtMs <= 0L) return
        val idleBurn = (dtMs / 3_600_000.0) * settings.idleFuelLitersPerHour
        idleFuelLiters += idleBurn
        totalFuelLiters += idleBurn
        currentEcoState = EcoState.TRAFFIC_IDLE
        instantLPer100Km = 0.0
    }

    fun totalFuelLiters(): Double = totalFuelLiters
    fun idleFuelLiters(): Double = idleFuelLiters

    fun snapshot(
        totalDistanceMeters: Double,
        trafficSharePercent: Int,
        hardBrakeCount: Int,
        rapidAccelCount: Int,
        isIdleStandby: Boolean,
    ): HypermilingSnapshot {
        val distKm = totalDistanceMeters / 1000.0
        val coastKm = coastingMeters / 1000.0
        val coastPct = if (totalDistanceMeters > 20.0) {
            ((coastingMeters * 100.0) / totalDistanceMeters).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        val avgEffective = if (distKm >= 0.05) {
            ((totalFuelLiters / distKm) * 100.0).coerceAtMost(39.9)
        } else {
            0.0
        }
        val kmPerL = if (totalFuelLiters >= 0.005 && distKm >= 0.05) {
            (distKm / totalFuelLiters).coerceAtMost(60.0)
        } else {
            0.0
        }

        val sweetPct = if (totalDistanceMeters > 20.0) {
            (sweetSpotMeters / totalDistanceMeters) * 100.0
        } else {
            40.0
        }
        val highAeroPct = if (totalDistanceMeters > 20.0) {
            (highAeroMeters / totalDistanceMeters) * 100.0
        } else {
            0.0
        }

        // Eco Score (0..100): rewards coasting & sweet-spot driving, penalizes braking heat & idle
        val bonus = (coastPct * 0.35) + (sweetPct * 0.14)
        val penalty = (hardBrakeCount * 4.5) +
            (rapidAccelCount * 4.0) +
            (highAeroPct * 0.22) +
            (trafficSharePercent * 0.18) +
            ((brakingEnergyLostWh / 85.0).coerceAtMost(14.0))
        val rawEco = if (totalDistanceMeters < 15.0 && isIdleStandby) {
            100
        } else {
            (84.0 + bonus - penalty).roundToInt().coerceIn(30, 100)
        }

        return HypermilingSnapshot(
            instantFuelLPer100Km = if (isIdleStandby) 0.0 else instantLPer100Km,
            averageEffectiveLPer100Km = avgEffective,
            rangePerLiterKm = kmPerL,
            coastingDistanceKm = coastKm,
            coastingPercent = coastPct,
            brakingEnergyLostWh = brakingEnergyLostWh,
            ecoScore = rawEco,
            ecoState = if (isIdleStandby) EcoState.STANDBY else currentEcoState,
        )
    }
}
