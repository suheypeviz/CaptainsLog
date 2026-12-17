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
import com.captainslog.drivetracker.ui.components.GMeterBullseyeCanvas
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import java.util.Locale

@Composable
fun TrackModeScreen(
    trackSnapshot: TrackSessionSnapshot,
    gForce: GForceSnapshot,
    performance: PerformanceBenchmarks,
    onStartGpsTrack: () -> Unit,
    onStartSimulatedCircuit: () -> Unit,
    onStopTrackSession: () -> Unit,
    onSetStartGateHere: () -> Unit,
    onClearGate: () -> Unit,
    onCalibrateGMeter: () -> Unit,
    onResetRunsAndLaps: () -> Unit,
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
        // Header + Active Speed Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = strings.trackHeaderTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.purple,
                )
                Text(
                    text = strings.trackTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.purple.copy(alpha = 0.14f))
                    .border(1.dp, palette.purple.copy(alpha = 0.45f), RoundedCornerShape(50))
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

        // Session Start / Simulate / Stop Controls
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
                    Text(strings.btnStartTrackSession, fontWeight = FontWeight.Bold)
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
            Button(
                onClick = onStopTrackSession,
                modifier = Modifier
                    .fillMaxWidth()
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

        // Start / Finish GPS Gate Lock Card
        StartFinishGateCard(
            gate = trackSnapshot.gate,
            onSetGate = onSetStartGateHere,
            onClearGate = onClearGate,
        )

        // Hero Lap Timer, Live Delta & Sector Splits Card
        LapStopwatchHeroCard(trackSnapshot = trackSnapshot)

        // Friction Circle G-Meter Bullseye + Quadrant Peaks Card
        GMeterSectionCard(
            gForce = gForce,
            onCalibrate = onCalibrateGMeter,
        )

        // Petrolhead Acceleration, Braking & Wheel Power Drag Box
        DragAndPowerCard(
            performance = performance,
            onReset = onResetRunsAndLaps,
        )

        // Circuit Trajectory Map with Purple Start/Finish Line
        if (trackSnapshot.circuitPoints.size >= 2) {
            RoutePathCanvas(
                points = trackSnapshot.circuitPoints,
                startFinishGate = trackSnapshot.gate,
            )
        }

        // Timed Lap History Table
        LapHistoryCard(laps = trackSnapshot.laps)

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun StartFinishGateCard(
    gate: StartFinishGate?,
    onSetGate: () -> Unit,
    onClearGate: () -> Unit,
) {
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
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = CockpitIcons.TargetGate,
                    contentDescription = null,
                    tint = if (gate != null) palette.emerald else palette.amber,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (gate != null) strings.gateLockedLabel else strings.gateNotSetLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    if (gate != null) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.5f, %.5f • %s (%.0f°)",
                                gate.latitude,
                                gate.longitude,
                                GeoMath.cardinalDirection(gate.headingDegrees),
                                gate.headingDegrees,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSetGate,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (gate == null) strings.btnSetStartGate else strings.btnUpdateGate,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (gate != null) {
                    TextButton(onClick = onClearGate) {
                        Text(strings.btnClearGate, color = palette.crimson)
                    }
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
                    color = palette.primaryAccent,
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

            if (!trackSnapshot.hasCrossedStartGate && trackSnapshot.gate != null) {
                Text(
                    text = strings.waitingFirstGateCross,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.amber,
                )
            }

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
private fun GMeterSectionCard(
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.gMeterTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryAccent,
                )
                OutlinedButton(
                    onClick = onCalibrate,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(strings.btnCalibrateMount, style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GMeterBullseyeCanvas(gForce = gForce)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Column {
                        Text(strings.liveGForceLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(
                            text = DriveFormatters.formatG(gForce.combinedG),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primaryAccent,
                        )
                    }
                    PeakGRow(label = strings.peakGLabel, value = gForce.maxCombinedG, color = palette.purple)
                    PeakGRow(label = strings.gBrake, value = gForce.peakBrakeG, color = palette.crimson)
                    PeakGRow(label = strings.gAccel, value = gForce.peakAccelG, color = palette.emerald)
                    PeakGRow(
                        label = "${strings.gLeft} / ${strings.gRight}",
                        valueText = "${DriveFormatters.formatG(gForce.peakLeftG)} / ${DriveFormatters.formatG(gForce.peakRightG)}",
                        color = palette.amber,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeakGRow(
    label: String,
    value: Double = 0.0,
    valueText: String = DriveFormatters.formatG(value),
    color: Color,
) {
    val palette = CockpitTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        Text(valueText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun DragAndPowerCard(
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    label = strings.run0To60,
                    value = DriveFormatters.formatBenchmarkSec(performance.best0To60Sec),
                    subValue = if (performance.isLaunchArmed) "Launch Armed" else "Rolling",
                    accent = palette.emerald,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.run0To100,
                    value = DriveFormatters.formatBenchmarkSec(performance.best0To100Sec),
                    subValue = "${strings.run80To120}: ${DriveFormatters.formatBenchmarkSec(performance.best80To120Sec)}",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.brake100To0,
                    value = DriveFormatters.formatBenchmarkSec(performance.best100To0Sec),
                    subValue = performance.best100To0Meters?.let { String.format(Locale.US, "%.1f m", it) } ?: "-- m",
                    accent = palette.crimson,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.estWheelPowerLabel,
                    value = "${performance.peakEstimatedHp} HP",
                    subValue = "${performance.peakEstimatedKw} kW • ${strings.quarterMile}: ${DriveFormatters.formatBenchmarkSec(performance.bestQuarterMileSec)}",
                    accent = palette.purple,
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
                color = palette.textSecondary,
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Lap #${lap.lapNumber}" + if (lap.isPersonalBest) " ★ PB" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (lap.isPersonalBest) palette.purple else palette.textPrimary,
                            )
                            Text(
                                text = "Max ${DriveFormatters.formatSpeedWhole(lap.maxSpeedKmh)} km/h • ${DriveFormatters.formatG(lap.peakG)}",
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
fun TrackModeScreenPreview() {
    CaptainsLogTheme(themeMode = ThemeMode.DARK) {
        TrackModeScreen(
            trackSnapshot = TrackSessionSnapshot(
                isActive = true,
                isSimulated = true,
                hasCrossedStartGate = true,
                currentLapNumber = 3,
                currentLapElapsedMs = 18_420L,
                liveDeltaMs = -380L,
                bestLapMs = 26_410L,
                lastLapMs = 26_790L,
                currentSpeedKmh = 154.0,
            ),
            gForce = GForceSnapshot(lateralG = -0.78, longitudinalG = -0.35, combinedG = 0.85, maxCombinedG = 1.06),
            performance = PerformanceBenchmarks(best0To60Sec = 2.74, best0To100Sec = 5.48, peakEstimatedHp = 252, peakEstimatedKw = 188),
            onStartGpsTrack = {},
            onStartSimulatedCircuit = {},
            onStopTrackSession = {},
            onSetStartGateHere = {},
            onClearGate = {},
            onCalibrateGMeter = {},
            onResetRunsAndLaps = {},
        )
    }
}
