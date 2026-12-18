package com.captainslog.drivetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.LapRecord
import com.captainslog.drivetracker.model.PerformanceBenchmarks
import com.captainslog.drivetracker.model.StartFinishGate
import com.captainslog.drivetracker.model.ThemeMode
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import com.captainslog.drivetracker.tracking.GeoMath
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.components.GMeterCircleGraph
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import java.util.Locale

/**
 * Dedicated track-only Petrolhead telemetry screen.
 *
 * - Automatically saves the driver's initial GPS location as the Start Point upon entering
 *   Petrolhead mode, and logs a new lap time every time the driver passes that Start Point again.
 * - Features a live circular G-Meter graph, live lap stopwatch, lap-by-lap history, track speed/distance,
 *   and acceleration/braking sprints — with zero road traffic time or actual road drive time.
 */
@Composable
fun TrackModeScreen(
    trackSnapshot: TrackSessionSnapshot,
    gForce: GForceSnapshot,
    performance: PerformanceBenchmarks,
    permissionDeniedNotice: Boolean = false,
    onStartGpsTrack: () -> Unit,
    onStartSimulatedCircuit: () -> Unit,
    onStopTrackSession: () -> Unit,
    onRelocateStartPointHere: () -> Unit,
    onCalibrateGMeter: () -> Unit,
    onResetSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Live Speed Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = strings.petrolheadHeaderTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.purple,
                )
                Text(
                    text = strings.petrolheadTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.purple.copy(alpha = 0.14f))
                    .border(1.dp, palette.purple.copy(alpha = 0.48f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${DriveFormatters.formatSpeedWhole(trackSnapshot.currentSpeedKmh)} km/h",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.purple,
                )
            }
        }

        if (permissionDeniedNotice) {
            StatusBannerCard(
                accent = palette.amber,
                title = strings.permRequiredTitle,
                subtitle = strings.permRequiredSubtitle,
            )
        }

        // Session Controls: Start GPS Track | Simulate Track | End Track Session
        if (!trackSnapshot.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onStartGpsTrack,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.purple,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(CockpitIcons.TrackFlag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.btnStartGpsTrack, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onStartSimulatedCircuit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(CockpitIcons.Bolt, contentDescription = null, tint = palette.amber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.btnSimCircuit, color = palette.textPrimary)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!trackSnapshot.isSimulated) {
                    OutlinedButton(
                        onClick = onStartSimulatedCircuit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(CockpitIcons.Bolt, contentDescription = null, tint = palette.amber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.btnSimCircuit, color = palette.textPrimary)
                    }
                }
                Button(
                    onClick = onStopTrackSession,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.crimson,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(CockpitIcons.StopFlag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.btnStopTrack, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Auto-Saved GPS Start Point Status Card
        AutoStartPointStatusCard(
            isActive = trackSnapshot.isActive,
            waitingForFix = trackSnapshot.waitingForGpsStartPoint,
            gate = trackSnapshot.gate,
            onRelocateStartPoint = onRelocateStartPointHere,
        )

        // Hero Lap Stopwatch, Best/Last Lap, Live Delta & Sector Splits
        LapStopwatchHeroCard(trackSnapshot = trackSnapshot)

        // Lap-by-Lap Times List (updates every time driver passes the saved Start Point again!)
        LapHistoryCard(laps = trackSnapshot.laps)

        // Live Circular G-Meter Graph Card
        GMeterCircleSectionCard(
            gForce = gForce,
            onCalibrate = onCalibrateGMeter,
        )

        // Track Distance, Top Speed, Acceleration & Braking Sprints
        TrackBenchmarksCard(
            trackSnapshot = trackSnapshot,
            performance = performance,
            onReset = onResetSession,
        )

        // Track Circuit Trajectory Map with Saved Start Point marker (trackModeOnly = true)
        if (trackSnapshot.circuitPoints.size >= 2) {
            RoutePathCanvas(
                points = trackSnapshot.circuitPoints,
                startFinishGate = trackSnapshot.gate,
                trackModeOnly = true,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun AutoStartPointStatusCard(
    isActive: Boolean,
    waitingForFix: Boolean,
    gate: StartFinishGate?,
    onRelocateStartPoint: () -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val statusColor = when {
        gate != null -> palette.emerald
        waitingForFix -> palette.amber
        else -> palette.primaryAccent
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            gate != null -> strings.startPointAutoSaved
                            waitingForFix -> strings.startPointAcquiring
                            else -> strings.startPointReadyHint
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    if (gate != null) {
                        val headingText = if (gate.isHeadingAligned) {
                            " • ${GeoMath.cardinalDirection(gate.headingDegrees)} (${gate.headingDegrees.toInt()}°)"
                        } else {
                            ""
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "Start: %.5f, %.5f%s",
                                gate.latitude,
                                gate.longitude,
                                headingText,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                }
            }

            if (isActive && gate != null) {
                OutlinedButton(
                    onClick = onRelocateStartPoint,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = CockpitIcons.TargetGate,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.btnRelocateStartPoint,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LapStopwatchHeroCard(trackSnapshot: TrackSessionSnapshot) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val delta = trackSnapshot.liveDeltaMs
    val deltaColor = when {
        delta == null -> palette.textSecondary
        delta <= 0L -> palette.emerald
        else -> palette.crimson
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (trackSnapshot.currentLapNumber > 0) {
                        "${strings.currentLapLabel} #${trackSnapshot.currentLapNumber} • S${trackSnapshot.currentSector}"
                    } else {
                        strings.currentLapLabel
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.purple,
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(deltaColor.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${strings.liveDeltaLabel}: ${DriveFormatters.formatLapDelta(delta)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = deltaColor,
                    )
                }
            }

            Text(
                text = DriveFormatters.formatLapTime(
                    trackSnapshot.currentLapElapsedMs.takeIf { trackSnapshot.hasCrossedStartGate }
                ),
                style = MaterialTheme.typography.displayLarge,
                color = palette.textPrimary,
            )

            // Best Lap (Purple!) & Last Lap
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.purple.copy(alpha = 0.10f))
                        .border(1.dp, palette.purple.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                ) {
                    Column {
                        Text(strings.bestLapLabel, style = MaterialTheme.typography.labelSmall, color = palette.purple)
                        Text(
                            text = DriveFormatters.formatLapTime(trackSnapshot.bestLapMs),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.purple,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                ) {
                    Column {
                        Text(strings.lastLapLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(
                            text = DriveFormatters.formatLapTime(trackSnapshot.lastLapMs),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                        )
                    }
                }
            }

            // S1 / S2 / S3 Sector Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectorSplitBox(
                    label = "S1",
                    value = DriveFormatters.formatSectorTime(trackSnapshot.liveSector1Ms ?: trackSnapshot.bestSector1Ms),
                    isBest = trackSnapshot.bestSector1Ms != null,
                    modifier = Modifier.weight(1f),
                )
                SectorSplitBox(
                    label = "S2",
                    value = DriveFormatters.formatSectorTime(trackSnapshot.liveSector2Ms ?: trackSnapshot.bestSector2Ms),
                    isBest = trackSnapshot.bestSector2Ms != null,
                    modifier = Modifier.weight(1f),
                )
                SectorSplitBox(
                    label = "S3",
                    value = DriveFormatters.formatSectorTime(trackSnapshot.bestSector3Ms),
                    isBest = trackSnapshot.bestSector3Ms != null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SectorSplitBox(
    label: String,
    value: String,
    isBest: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (isBest) palette.purple else palette.textPrimary,
        )
    }
}

@Composable
private fun GMeterCircleSectionCard(
    gForce: GForceSnapshot,
    onCalibrate: () -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = strings.gMeterTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryAccent,
                    )
                    Text(
                        text = "${DriveFormatters.formatG(gForce.combinedG)}  (${strings.peakGLabel} ${DriveFormatters.formatG(gForce.maxCombinedG)})",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                    )
                }
                OutlinedButton(
                    onClick = onCalibrate,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(strings.btnCalibrateMount, style = MaterialTheme.typography.labelSmall)
                }
            }

            // Live Circular G-Meter Graph centered prominently
            GMeterCircleGraph(gForce = gForce)

            // 4-Directional Peak G Strip underneath the circle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DirectionalGChip(label = strings.gBrake, g = gForce.peakBrakeG, color = palette.crimson)
                DirectionalGChip(label = strings.gAccel, g = gForce.peakAccelG, color = palette.emerald)
                DirectionalGChip(label = strings.gLeft, g = gForce.peakLeftG, color = palette.amber)
                DirectionalGChip(label = strings.gRight, g = gForce.peakRightG, color = palette.amber)
            }
        }
    }
}

@Composable
private fun DirectionalGChip(
    label: String,
    g: Double,
    color: Color,
) {
    val palette = CockpitTheme.palette
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Text(
            text = DriveFormatters.formatG(g),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun TrackBenchmarksCard(
    trackSnapshot: TrackSessionSnapshot,
    performance: PerformanceBenchmarks,
    onReset: () -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.dragBoxTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.emerald,
                )
                TextButton(onClick = onReset) {
                    Text(strings.btnResetRuns, color = palette.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.sessionTopSpeedLabel,
                    value = "${DriveFormatters.formatSpeed(trackSnapshot.sessionMaxSpeedKmh)} km/h",
                    subValue = "${strings.trackDistanceLabel}: ${DriveFormatters.formatDistanceKm(trackSnapshot.totalTrackDistanceKm)} km",
                    accent = palette.purple,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.run0To100,
                    value = DriveFormatters.formatBenchmarkSec(performance.best0To100Sec),
                    subValue = "${strings.run0To60}: ${DriveFormatters.formatBenchmarkSec(performance.best0To60Sec)}",
                    accent = palette.emerald,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.run80To120,
                    value = DriveFormatters.formatBenchmarkSec(performance.best80To120Sec),
                    subValue = "${strings.quarterMile}: ${DriveFormatters.formatBenchmarkSec(performance.bestQuarterMileSec)}",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.brake100To0,
                    value = DriveFormatters.formatBenchmarkSec(performance.best100To0Sec),
                    subValue = performance.best100To0Meters?.let { String.format(Locale.US, "%.1f m", it) } ?: "-- m",
                    accent = palette.crimson,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LapHistoryCard(laps: List<LapRecord>) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "${strings.lapHistoryTitle} (${laps.size})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.purple,
            )
            if (laps.isEmpty()) {
                Text(
                    text = strings.noLapsYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            } else {
                laps.forEach { lap ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (lap.isPersonalBest) palette.purple.copy(alpha = 0.10f)
                                else palette.cardElevated
                            )
                            .border(
                                width = 1.dp,
                                color = if (lap.isPersonalBest) palette.purple.copy(alpha = 0.45f) else palette.border,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Lap #${lap.lapNumber}" + if (lap.isPersonalBest) " ★ BEST" else "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (lap.isPersonalBest) palette.purple else palette.textPrimary,
                            )
                            Text(
                                text = "${DriveFormatters.formatDistanceKm(lap.distanceKm)} km • Top ${DriveFormatters.formatSpeedWhole(lap.maxSpeedKmh)} km/h • ${DriveFormatters.formatG(lap.peakG)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = DriveFormatters.formatLapTime(lap.lapDurationMs),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (lap.isPersonalBest) palette.purple else palette.textPrimary,
                            )
                            if (lap.deltaToBestMs != null) {
                                Text(
                                    text = DriveFormatters.formatLapDelta(lap.deltaToBestMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (lap.deltaToBestMs <= 0L) palette.emerald else palette.amber,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PetrolheadScreenPreview() {
    CaptainsLogTheme(themeMode = ThemeMode.LIGHT) {
        TrackModeScreen(
            trackSnapshot = TrackSessionSnapshot(
                isActive = true,
                isSimulated = true,
                gate = StartFinishGate(40.9517, 29.4050, 42f, isHeadingAligned = true),
                hasCrossedStartGate = true,
                currentLapNumber = 3,
                currentLapElapsedMs = 14_820L,
                totalTrackDistanceKm = 2.64,
                liveDeltaMs = -420L,
                bestLapMs = 24_180L,
                lastLapMs = 24_180L,
                currentSpeedKmh = 162.0,
                sessionMaxSpeedKmh = 184.5,
                laps = listOf(
                    LapRecord(2, 24_180L, -640L, 8_010L, 8_120L, 8_050L, 184.5, 160.2, 1.08, 1.08, isPersonalBest = true),
                    LapRecord(1, 24_820L, null, 8_240L, 8_310L, 8_270L, 179.0, 156.1, 1.02, 1.08, isPersonalBest = false),
                ),
            ),
            gForce = GForceSnapshot(lateralG = -0.82, longitudinalG = -0.34, combinedG = 0.89, peakBrakeG = 1.04, peakAccelG = 0.71, peakLeftG = 0.96, peakRightG = 0.92, maxCombinedG = 1.08),
            performance = PerformanceBenchmarks(best0To60Sec = 2.68, best0To100Sec = 5.42, best80To120Sec = 3.15),
            onStartGpsTrack = {},
            onStartSimulatedCircuit = {},
            onStopTrackSession = {},
            onRelocateStartPointHere = {},
            onCalibrateGMeter = {},
            onResetSession = {},
        )
    }
}
