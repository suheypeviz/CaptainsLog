package com.captainslog.drivetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.captainslog.drivetracker.data.SampleTripsFactory
import com.captainslog.drivetracker.model.CockpitTelemetryLens
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.EcoState
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.HypermilingSnapshot
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.PerformanceBenchmarks
import com.captainslog.drivetracker.model.ThemeMode
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.tracking.GeoMath
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.components.SpeedTimelineChart
import com.captainslog.drivetracker.ui.components.SpeedometerGauge
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import java.util.Locale

@Composable
fun CockpitScreen(
    snapshot: LiveDriveSnapshot,
    gForce: GForceSnapshot,
    settings: DriveSettings,
    lastCompletedTrip: TripRecord?,
    permissionDeniedNotice: Boolean,
    onStartGpsDrive: () -> Unit,
    onStartSimulatedDrive: () -> Unit,
    onPauseDrive: () -> Unit,
    onResumeDrive: () -> Unit,
    onFinishDrive: (title: String?, category: TripCategory) -> Unit,
    onInspectCompletedTrip: (TripRecord) -> Unit,
    onDismissCompletedBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    var selectedVisualTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLens by rememberSaveable { mutableStateOf(CockpitTelemetryLens.BALANCED) }
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        CockpitHeaderRow(snapshot = snapshot)

        // Cockpit Telemetry Lens Switcher: Balanced | Hypermiler | Petrolhead
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CockpitLensPill(
                text = strings.lensBalanced,
                selected = selectedLens == CockpitTelemetryLens.BALANCED,
                accent = palette.primaryAccent,
                onClick = { selectedLens = CockpitTelemetryLens.BALANCED },
                modifier = Modifier.weight(1f),
            )
            CockpitLensPill(
                text = strings.lensHypermiler,
                selected = selectedLens == CockpitTelemetryLens.HYPERMILING,
                accent = palette.emerald,
                onClick = { selectedLens = CockpitTelemetryLens.HYPERMILING },
                modifier = Modifier.weight(1f),
            )
            CockpitLensPill(
                text = strings.lensPetrolhead,
                selected = selectedLens == CockpitTelemetryLens.PETROLHEAD,
                accent = palette.purple,
                onClick = { selectedLens = CockpitTelemetryLens.PETROLHEAD },
                modifier = Modifier.weight(1f),
            )
        }

        if (permissionDeniedNotice) {
            StatusBannerCard(
                accent = palette.amber,
                title = strings.permRequiredTitle,
                subtitle = strings.permRequiredSubtitle,
            )
        }

        if (lastCompletedTrip != null && snapshot.status == DriveStatus.IDLE) {
            CompletedDriveBanner(
                trip = lastCompletedTrip,
                onInspect = { onInspectCompletedTrip(lastCompletedTrip) },
                onDismiss = onDismissCompletedBanner,
            )
        }

        // Speedometer Gauge Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.card,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SpeedometerGauge(
                    speedKmh = snapshot.currentSpeedKmh,
                    distanceKm = snapshot.distanceKm,
                    status = snapshot.status,
                    speedLimitKmh = settings.speedLimitAlertKmh,
                    isOverspeed = snapshot.isCurrentlyOverspeed,
                )

                if (snapshot.isCurrentlyOverspeed) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${strings.speedAlertBanner} • > ${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} KM/H",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.crimson,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                DriveControlsBar(
                    status = snapshot.status,
                    onStartGpsDrive = onStartGpsDrive,
                    onStartSimulatedDrive = onStartSimulatedDrive,
                    onPauseDrive = onPauseDrive,
                    onResumeDrive = onResumeDrive,
                    onRequestFinish = { showFinishDialog = true },
                )
            }
        }

        // Contextual Hypermiling OR Petrolhead Live Panel!
        when (selectedLens) {
            CockpitTelemetryLens.HYPERMILING -> {
                HypermilingCoachCard(hypermiling = snapshot.hypermiling)
            }
            CockpitTelemetryLens.PETROLHEAD -> {
                PetrolheadCockpitCard(
                    performance = snapshot.performance,
                    gForce = gForce,
                )
            }
            CockpitTelemetryLens.BALANCED -> {
                // Compact Eco + G quick bar so both hypermilers & petrolheads get instant feedback
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TelemetryMetricTile(
                        label = strings.ecoScoreLabel,
                        value = "${snapshot.hypermiling.ecoScore} / 100",
                        subValue = "${DriveFormatters.formatDistanceKm(snapshot.hypermiling.coastingDistanceKm)} km ${strings.legendCoast.lowercase()}",
                        accent = palette.emerald,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        label = strings.liveGForceLabel,
                        value = DriveFormatters.formatG(gForce.combinedG),
                        subValue = "${strings.peakGLabel} ${DriveFormatters.formatG(maxOf(gForce.maxCombinedG, snapshot.gForce.maxCombinedG))} • ${snapshot.performance.peakEstimatedHp} HP",
                        accent = palette.purple,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Drive Time vs. Traffic / Stopped Time Split Card
        DriveVsTrafficCard(
            activeDriveMs = snapshot.activeDriveDurationMs,
            trafficStoppedMs = snapshot.trafficStoppedDurationMs,
            trafficSharePercent = snapshot.trafficSharePercent,
            trafficStopCount = snapshot.trafficStopCount,
            trafficThresholdKmh = settings.trafficThresholdKmh,
        )

        // 4-Tile Speed & Efficiency Telemetry Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TelemetryMetricTile(
                label = strings.movingAvgSpeed,
                value = "${DriveFormatters.formatSpeed(snapshot.movingAvgSpeedKmh)} km/h",
                subValue = "${strings.overallAvgPrefix} ${DriveFormatters.formatSpeed(snapshot.overallAvgSpeedKmh)} km/h",
                accent = palette.primaryAccent,
                modifier = Modifier.weight(1f),
            )
            TelemetryMetricTile(
                label = strings.maxSpeed,
                value = "${DriveFormatters.formatSpeed(snapshot.maxSpeedKmh)} km/h",
                subValue = "${strings.limitPrefix} ${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} km/h",
                accent = if (snapshot.maxSpeedKmh > settings.speedLimitAlertKmh) palette.crimson else palette.emerald,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TelemetryMetricTile(
                label = strings.minMovingSpeed,
                value = snapshot.minMovingSpeedKmh?.let { "${DriveFormatters.formatSpeed(it)} km/h" } ?: "-- km/h",
                subValue = String.format(Locale.US, strings.excludesStopsBelowFormat, DriveFormatters.formatSpeed(settings.trafficThresholdKmh)),
                accent = palette.primaryAccent,
                modifier = Modifier.weight(1f),
            )
            TelemetryMetricTile(
                label = strings.smoothnessAndFuel,
                value = "${snapshot.smoothnessScore} / 100",
                subValue = "${DriveFormatters.formatFuelLiters(snapshot.estimatedFuelLiters)} (${DriveFormatters.formatFuelLiters(snapshot.trafficIdleFuelLiters)} ${strings.idleSuffix})",
                accent = palette.emerald,
                modifier = Modifier.weight(1f),
            )
        }

        // Live Route Map & Speed Profile Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.card,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.liveTelemetryHeader,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallTabPill(
                            text = strings.tabRouteMap,
                            selected = selectedVisualTab == 0,
                            onClick = { selectedVisualTab = 0 },
                        )
                        SmallTabPill(
                            text = strings.tabSpeedGraph,
                            selected = selectedVisualTab == 1,
                            onClick = { selectedVisualTab = 1 },
                        )
                    }
                }

                if (selectedVisualTab == 0) {
                    RoutePathCanvas(
                        points = snapshot.routePoints,
                        emptyMessage = if (snapshot.isRecordingOrPaused) {
                            strings.routeEmptyRecording
                        } else {
                            strings.routeEmptyIdle
                        },
                    )
                } else {
                    SpeedTimelineChart(
                        points = snapshot.routePoints,
                        speedLimitKmh = settings.speedLimitAlertKmh,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }

    if (showFinishDialog) {
        FinishDriveDialog(
            snapshot = snapshot,
            onDismiss = { showFinishDialog = false },
            onConfirmSave = { title, category ->
                showFinishDialog = false
                onFinishDrive(title, category)
            },
        )
    }
}

@Composable
private fun HypermilingCoachCard(hypermiling: HypermilingSnapshot) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val stateAccent = when (hypermiling.ecoState) {
        EcoState.DFCO_COASTING, EcoState.AERO_SWEET_SPOT -> palette.emerald
        EcoState.HEAVY_LOAD, EcoState.HIGH_AERO_DRAG -> palette.crimson
        EcoState.TRAFFIC_IDLE -> palette.amber
        else -> palette.primaryAccent
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, stateAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.hypermilingHeader,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.emerald,
                )
                Text(
                    text = "${strings.ecoScoreLabel}: ${hypermiling.ecoScore}/100",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.emerald,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(stateAccent.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = strings.ecoTip(hypermiling.ecoState),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(strings.instantFuelLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = if (hypermiling.ecoState == EcoState.DFCO_COASTING) {
                            "0.0 L (DFCO)"
                        } else {
                            DriveFormatters.formatFuelRate(hypermiling.instantFuelLPer100Km)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = stateAccent,
                    )
                }
                Column {
                    Text(strings.coastingLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = "${DriveFormatters.formatDistanceKm(hypermiling.coastingDistanceKm)} km (${hypermiling.coastingPercent}%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.emerald,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(strings.brakeLossLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = String.format(Locale.US, "%.0f Wh", hypermiling.brakingEnergyLostWh),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.amber,
                    )
                }
            }
        }
    }
}

@Composable
private fun PetrolheadCockpitCard(
    performance: PerformanceBenchmarks,
    gForce: GForceSnapshot,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.purple.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.petrolheadHeader,
                style = MaterialTheme.typography.labelSmall,
                color = palette.purple,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(strings.liveGForceLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = DriveFormatters.formatG(gForce.combinedG),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.purple,
                    )
                    Text(
                        text = "${strings.peakGLabel} ${DriveFormatters.formatG(gForce.maxCombinedG)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                Column {
                    Text(strings.estWheelPowerLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = "${performance.currentEstimatedHp} HP (${performance.currentEstimatedKw} kW)",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primaryAccent,
                    )
                    Text(
                        text = "Peak ${performance.peakEstimatedHp} HP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(strings.zeroToHundredLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = DriveFormatters.formatBenchmarkSec(performance.best0To100Sec),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.emerald,
                    )
                    Text(
                        text = "0–60: ${DriveFormatters.formatBenchmarkSec(performance.best0To60Sec)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CockpitLensPill(
    text: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else palette.card)
            .border(
                width = 1.dp,
                color = if (selected) accent else palette.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) accent else palette.textSecondary,
        )
    }
}

@Composable
private fun CockpitHeaderRow(snapshot: LiveDriveSnapshot) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val (statusLabel, badgeColor) = when (snapshot.status) {
        DriveStatus.IDLE -> strings.statusStandby to palette.textSecondary
        DriveStatus.MOVING -> strings.statusCruising to palette.emerald
        DriveStatus.IN_TRAFFIC -> strings.statusInTraffic to palette.amber
        DriveStatus.PAUSED -> strings.statusPaused to palette.textSecondary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = strings.appName.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryAccent,
            )
            Text(
                text = strings.subtitleTelemetry,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (snapshot.headingDegrees != null || snapshot.gpsAccuracyMeters != null) {
                val heading = GeoMath.cardinalDirection(snapshot.headingDegrees)
                val accText = snapshot.gpsAccuracyMeters?.let { "±${it.toInt()}m" } ?: ""
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = listOf(heading, accText).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor.copy(alpha = 0.14f))
                    .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                )
                Text(
                    text = if (snapshot.isSimulation && snapshot.isRecordingOrPaused) {
                        "$statusLabel • SIM"
                    } else {
                        statusLabel
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                )
            }
        }
    }
}

@Composable
private fun DriveControlsBar(
    status: DriveStatus,
    onStartGpsDrive: () -> Unit,
    onStartSimulatedDrive: () -> Unit,
    onPauseDrive: () -> Unit,
    onResumeDrive: () -> Unit,
    onRequestFinish: () -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    if (status == DriveStatus.IDLE) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onStartGpsDrive,
                modifier = Modifier
                    .weight(1.3f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
            ) {
                Icon(
                    imageVector = CockpitIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.btnStartGpsDrive,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onStartSimulatedDrive,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = CockpitIcons.Bolt,
                    contentDescription = null,
                    tint = palette.amber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.btnSimulate,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val isPaused = status == DriveStatus.PAUSED
            OutlinedButton(
                onClick = if (isPaused) onResumeDrive else onPauseDrive,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = if (isPaused) CockpitIcons.Play else CockpitIcons.Pause,
                    contentDescription = null,
                    tint = if (isPaused) palette.emerald else palette.amber,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPaused) strings.btnResume else strings.btnPause,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
            }

            Button(
                onClick = onRequestFinish,
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.crimson,
                    contentColor = Color.White,
                ),
            ) {
                Icon(
                    imageVector = CockpitIcons.StopFlag,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.btnFinishSave,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun DriveVsTrafficCard(
    activeDriveMs: Long,
    trafficStoppedMs: Long,
    trafficSharePercent: Int,
    trafficStopCount: Int,
    trafficThresholdKmh: Double,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val totalMs = (activeDriveMs + trafficStoppedMs).coerceAtLeast(1L)
    val driveFraction = if (activeDriveMs + trafficStoppedMs == 0L) {
        0.5f
    } else {
        (activeDriveMs.toFloat() / totalMs.toFloat()).coerceIn(0.05f, 0.95f)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.actualDriveTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.emerald,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DriveFormatters.formatDurationClock(activeDriveMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${strings.vehicleMovingAbove} ${DriveFormatters.formatSpeed(trafficThresholdKmh)} km/h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = CockpitIcons.Traffic,
                            contentDescription = null,
                            tint = palette.amber,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = strings.timeInTraffic,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.amber,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DriveFormatters.formatDurationClock(trafficStoppedMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.amber,
                    )
                    Text(
                        text = String.format(Locale.US, strings.ofDriveStopsFormat, trafficSharePercent, trafficStopCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.border),
            ) {
                Box(
                    modifier = Modifier
                        .weight(driveFraction)
                        .fillMaxHeight()
                        .background(palette.emerald),
                )
                Box(
                    modifier = Modifier
                        .weight((1f - driveFraction).coerceAtLeast(0.05f))
                        .fillMaxHeight()
                        .background(palette.amber),
                )
            }
        }
    }
}

@Composable
fun TelemetryMetricTile(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.card,
        modifier = modifier.border(1.dp, palette.border, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
internal fun SmallTabPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = CockpitTheme.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.primaryAccent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) palette.primaryAccent else palette.border,
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.primaryAccent else palette.textSecondary,
        )
    }
}

@Composable
internal fun StatusBannerCard(
    accent: Color,
    title: String,
    subtitle: String,
) {
    val palette = CockpitTheme.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun CompletedDriveBanner(
    trip: TripRecord,
    onInspect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.emerald.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.emerald.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
            .clickable(onClick = onInspect),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${strings.tripLoggedPrefix} • ${trip.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.emerald,
                )
                Text(
                    text = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km • ${DriveFormatters.formatDurationCompact(trip.activeDriveDurationMs)} • Eco ${trip.ecoScore}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                )
            }
            TextButton(onClick = onDismiss) {
                Text(strings.dismiss, color = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun FinishDriveDialog(
    snapshot: LiveDriveSnapshot,
    onDismiss: () -> Unit,
    onConfirmSave: (title: String?, category: TripCategory) -> Unit,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(TripCategory.COMMUTE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        title = { Text(strings.saveDriveDialogTitle, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${DriveFormatters.formatDistanceKm(snapshot.distanceKm)} km • ${DriveFormatters.formatDurationCompact(snapshot.activeDriveDurationMs)} • Eco ${snapshot.hypermiling.ecoScore}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.tripTitleHint) },
                    placeholder = { Text(strings.tripTitlePlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TripCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(strings.categoryLabel(cat)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmSave(title.takeIf { it.isNotBlank() }, category) }) {
                Text(strings.btnSaveTrip)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.btnKeepDriving)
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
fun CockpitScreenLightPreview() {
    val sampleTrip = SampleTripsFactory.createSampleTrips().first()
    CaptainsLogTheme(themeMode = ThemeMode.LIGHT) {
        CockpitScreen(
            snapshot = LiveDriveSnapshot(
                status = DriveStatus.MOVING,
                isSimulation = true,
                currentSpeedKmh = 72.0,
                distanceKm = sampleTrip.distanceKm,
                activeDriveDurationMs = sampleTrip.activeDriveDurationMs,
                trafficStoppedDurationMs = sampleTrip.trafficStoppedDurationMs,
                movingAvgSpeedKmh = sampleTrip.movingAvgSpeedKmh,
                overallAvgSpeedKmh = sampleTrip.overallAvgSpeedKmh,
                maxSpeedKmh = sampleTrip.maxSpeedKmh,
                minMovingSpeedKmh = sampleTrip.minMovingSpeedKmh,
                trafficStopCount = sampleTrip.trafficStopCount,
                routePoints = sampleTrip.routePoints,
            ),
            gForce = GForceSnapshot(lateralG = 0.24, longitudinalG = -0.18, combinedG = 0.30, maxCombinedG = 0.62),
            settings = DriveSettings(themeMode = ThemeMode.LIGHT),
            lastCompletedTrip = null,
            permissionDeniedNotice = false,
            onStartGpsDrive = {},
            onStartSimulatedDrive = {},
            onPauseDrive = {},
            onResumeDrive = {},
            onFinishDrive = { _, _ -> },
            onInspectCompletedTrip = {},
            onDismissCompletedBanner = {},
        )
    }
}
