package com.captainslog.drivetracker.tracking

import com.captainslog.drivetracker.model.BadgeCategory
import com.captainslog.drivetracker.model.BadgeTier
import com.captainslog.drivetracker.model.DriverBadgeStatus
import com.captainslog.drivetracker.model.LifetimeInsights
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import com.captainslog.drivetracker.model.TripRecord
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object BadgeEngine {

    fun evaluateBadges(
        trips: List<TripRecord>,
        insights: LifetimeInsights,
        liveDrive: LiveDriveSnapshot = LiveDriveSnapshot(),
        trackSession: TrackSessionSnapshot = TrackSessionSnapshot(),
    ): List<DriverBadgeStatus> {
        val qualifyingSmoothTrips = trips.filter { it.distanceKm >= 2.0 }
        val bestSmoothOver2Km = qualifyingSmoothTrips.maxOfOrNull { it.smoothnessScore } ?: 0
        val smoothOpUnlocked = qualifyingSmoothTrips.any { it.smoothnessScore > 80 }

        val velvetTrips = trips.filter { it.distanceKm >= 5.0 && it.hardBrakeCount == 0 }
        val bestVelvet = velvetTrips.maxOfOrNull { it.smoothnessScore } ?: 0
        val velvetUnlocked = velvetTrips.any { it.smoothnessScore >= 95 }

        val qualifyingEcoTrips = trips.filter { it.distanceKm >= 5.0 }
        val bestEco = qualifyingEcoTrips.maxOfOrNull { it.ecoScore } ?: 0
        val hypermilerUnlocked = qualifyingEcoTrips.any { it.ecoScore >= 85 }

        val bestBurn = qualifyingEcoTrips
            .map { it.effectiveLitersPer100Km }
            .filter { it > 0.5 }
            .minOrNull()
        val featherUnlocked = bestBurn != null && bestBurn < 5.8

        val totalCoastKm = insights.totalCoastingKm + liveDrive.hypermiling.coastingDistanceKm
        val coastUnlocked = totalCoastKm >= 10.0

        val longTrips = trips.filter { it.distanceKm >= 10.0 }
        val lowestTrafficPct = longTrips.minOfOrNull { it.trafficSharePercent }
        val zeroIdleUnlocked = lowestTrafficPct != null && lowestTrafficPct < 4

        val heavyTrafficTrips = trips.filter { it.trafficStoppedDurationMs >= 10 * 60_000L }
        val bestTrafficZenSmooth = heavyTrafficTrips.maxOfOrNull { it.smoothnessScore } ?: 0
        val trafficZenUnlocked = heavyTrafficTrips.any { it.smoothnessScore > 85 }

        val totalKm = insights.totalDistanceKm + liveDrive.distanceKm
        val grandTourerUnlocked = totalKm >= 100.0

        val peakG = max(
            insights.allTimeMaxG,
            max(
                liveDrive.gForce.maxCombinedG,
                trackSession.laps.maxOfOrNull { it.peakG } ?: 0.0,
            ),
        )
        val apexUnlocked = peakG >= 0.55

        val best0To100 = listOfNotNull(
            insights.allTimeBest0To100Sec,
            liveDrive.performance.best0To100Sec,
        ).minOrNull()
        val launchUnlocked = best0To100 != null

        val totalLaps = insights.totalTrackLaps + trackSession.laps.size
        val trackRegularUnlocked = totalLaps >= 3

        val purpleUnlocked = trackSession.laps.any { it.deltaToBestMs != null && it.deltaToBestMs < 0L } ||
            (trackSession.laps.size >= 2 && trackSession.laps.first().isPersonalBest) ||
            trips.any { it.completedLapsCount >= 2 && it.bestLapMs != null }

        return listOf(
            DriverBadgeStatus(
                id = "smooth_operator",
                tier = BadgeTier.SILVER,
                category = BadgeCategory.SMOOTHNESS,
                isUnlocked = smoothOpUnlocked,
                progressFraction = (bestSmoothOver2Km / 81f).coerceIn(0f, 1f),
                progressLabel = if (smoothOpUnlocked) "Best $bestSmoothOver2Km / 100" else "$bestSmoothOver2Km / 81",
            ),
            DriverBadgeStatus(
                id = "velvet_foot",
                tier = BadgeTier.GOLD,
                category = BadgeCategory.SMOOTHNESS,
                isUnlocked = velvetUnlocked,
                progressFraction = (bestVelvet / 95f).coerceIn(0f, 1f),
                progressLabel = "$bestVelvet / 95",
            ),
            DriverBadgeStatus(
                id = "hypermiler",
                tier = BadgeTier.GOLD,
                category = BadgeCategory.HYPERMILING,
                isUnlocked = hypermilerUnlocked,
                progressFraction = (bestEco / 85f).coerceIn(0f, 1f),
                progressLabel = "$bestEco / 85 Eco",
            ),
            DriverBadgeStatus(
                id = "feather_sipper",
                tier = BadgeTier.PLATINUM,
                category = BadgeCategory.HYPERMILING,
                isUnlocked = featherUnlocked,
                progressFraction = if (bestBurn == null) 0f else (5.8 / max(5.8, bestBurn)).toFloat().coerceIn(0f, 1f),
                progressLabel = bestBurn?.let { String.format(Locale.US, "%.1f / 5.8 L", it) } ?: "-- / 5.8 L",
            ),
            DriverBadgeStatus(
                id = "coast_master",
                tier = BadgeTier.SILVER,
                category = BadgeCategory.HYPERMILING,
                isUnlocked = coastUnlocked,
                progressFraction = (totalCoastKm / 10.0).toFloat().coerceIn(0f, 1f),
                progressLabel = String.format(Locale.US, "%.1f / 10 km", min(totalCoastKm, 999.0)),
            ),
            DriverBadgeStatus(
                id = "zero_idle_hero",
                tier = BadgeTier.SILVER,
                category = BadgeCategory.HYPERMILING,
                isUnlocked = zeroIdleUnlocked,
                progressFraction = when {
                    zeroIdleUnlocked -> 1f
                    lowestTrafficPct == null -> 0f
                    else -> (4f / max(4f, lowestTrafficPct.toFloat())).coerceIn(0f, 0.9f)
                },
                progressLabel = lowestTrafficPct?.let { "$it% idle (<4%)" } ?: "Need 10 km trip",
            ),
            DriverBadgeStatus(
                id = "traffic_zen",
                tier = BadgeTier.BRONZE,
                category = BadgeCategory.ENDURANCE,
                isUnlocked = trafficZenUnlocked,
                progressFraction = (bestTrafficZenSmooth / 86f).coerceIn(0f, 1f),
                progressLabel = if (heavyTrafficTrips.isEmpty()) "0 / 10m traffic" else "$bestTrafficZenSmooth / 86",
            ),
            DriverBadgeStatus(
                id = "grand_tourer",
                tier = BadgeTier.GOLD,
                category = BadgeCategory.ENDURANCE,
                isUnlocked = grandTourerUnlocked,
                progressFraction = (totalKm / 100.0).toFloat().coerceIn(0f, 1f),
                progressLabel = String.format(Locale.US, "%.1f / 100 km", totalKm),
            ),
            DriverBadgeStatus(
                id = "apex_predator",
                tier = BadgeTier.GOLD,
                category = BadgeCategory.PETROLHEAD,
                isUnlocked = apexUnlocked,
                progressFraction = (peakG / 0.55).toFloat().coerceIn(0f, 1f),
                progressLabel = String.format(Locale.US, "%.2f / 0.55 G", peakG),
            ),
            DriverBadgeStatus(
                id = "launch_control",
                tier = BadgeTier.SILVER,
                category = BadgeCategory.PETROLHEAD,
                isUnlocked = launchUnlocked,
                progressFraction = if (launchUnlocked) 1f else 0f,
                progressLabel = best0To100?.let { String.format(Locale.US, "0–100: %.2fs", it) } ?: "Arm & launch",
            ),
            DriverBadgeStatus(
                id = "track_regular",
                tier = BadgeTier.SILVER,
                category = BadgeCategory.PETROLHEAD,
                isUnlocked = trackRegularUnlocked,
                progressFraction = (totalLaps / 3f).coerceIn(0f, 1f),
                progressLabel = "$totalLaps / 3 laps",
            ),
            DriverBadgeStatus(
                id = "purple_sector",
                tier = BadgeTier.PLATINUM,
                category = BadgeCategory.PETROLHEAD,
                isUnlocked = purpleUnlocked,
                progressFraction = if (purpleUnlocked) 1f else (min(totalLaps, 1) * 0.5f),
                progressLabel = if (purpleUnlocked) "PB Claimed" else "Beat Lap 1",
            ),
        )
    }
}
