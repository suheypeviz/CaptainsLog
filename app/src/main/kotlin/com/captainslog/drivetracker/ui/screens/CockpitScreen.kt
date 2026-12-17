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
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.tracking.GeoMath
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.components.SpeedTimelineChart
import com.captainslog.drivetracker.ui.components.SpeedometerGauge
import com.captainslog.drivetracker.ui.theme.AlertCrimson
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitBorder
import com.captainslog.drivetracker.ui.theme.CockpitCard
import com.captainslog.drivetracker.ui.theme.TelemetryCyan
import com.captainslog.drivetracker.ui.theme.TelemetryEmerald
import com.captainslog.drivetracker.ui.theme.TextSecondaryDark
import com.captainslog.drivetracker.ui.theme.TrafficAmber
import com.captainslog.drivetracker.ui.util.DriveFormatters

@Composable
fun CockpitScreen(
    snapshot: LiveDriveSnapshot,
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
    var selectedVisualTab by rememberSaveable { mutableIntStateOf(0) }
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top cockpit status header
        CockpitHeaderRow(snapshot = snapshot)

        if (permissionDeniedNotice) {
            StatusBannerCard(
                accent = TrafficAmber,
                title = "Location permission required for real GPS",
                subtitle = "Grant location access to track real drives, or tap Simulate Drive below to test indoor telemetry.",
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
            color = CockpitCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CockpitBorder, RoundedCornerShape(24.dp)),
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
                        text = "SPEED ALERT • ABOVE ${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} KM/H",
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertCrimson,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Primary Drive Controls right inside Cockpit hero card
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
                label = "MOVING AVG SPEED",
                value = "${DriveFormatters.formatSpeed(snapshot.movingAvgSpeedKmh)} km/h",
                subValue = "Overall ${DriveFormatters.formatSpeed(snapshot.overallAvgSpeedKmh)} km/h",
                accent = TelemetryCyan,
                modifier = Modifier.weight(1f),
            )
            TelemetryMetricTile(
                label = "MAX SPEED",
                value = "${DriveFormatters.formatSpeed(snapshot.maxSpeedKmh)} km/h",
                subValue = "Limit ${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} km/h",
                accent = if (snapshot.maxSpeedKmh > settings.speedLimitAlertKmh) AlertCrimson else TelemetryEmerald,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TelemetryMetricTile(
                label = "MIN MOVING SPEED",
                value = snapshot.minMovingSpeedKmh?.let { "${DriveFormatters.formatSpeed(it)} km/h" } ?: "-- km/h",
                subValue = "Excludes stops < ${DriveFormatters.formatSpeed(settings.trafficThresholdKmh)} km/h",
                accent = TelemetryCyan,
                modifier = Modifier.weight(1f),
            )
            TelemetryMetricTile(
                label = "SMOOTHNESS & FUEL",
                value = "${snapshot.smoothnessScore} / 100",
                subValue = "${DriveFormatters.formatFuelLiters(snapshot.estimatedFuelLiters)} (${DriveFormatters.formatFuelLiters(snapshot.trafficIdleFuelLiters)} idle)",
                accent = TelemetryEmerald,
                modifier = Modifier.weight(1f),
            )
        }

        // Live Route Map & Speed Profile Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CockpitCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CockpitBorder, RoundedCornerShape(20.dp)),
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
                        text = "LIVE TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallTabPill(
                            text = "Route Map",
                            selected = selectedVisualTab == 0,
                            onClick = { selectedVisualTab = 0 },
                        )
                        SmallTabPill(
                            text = "Speed Graph",
                            selected = selectedVisualTab == 1,
                            onClick = { selectedVisualTab = 1 },
                        )
                    }
                }

                if (selectedVisualTab == 0) {
                    RoutePathCanvas(
                        points = snapshot.routePoints,
                        emptyMessage = if (snapshot.isRecordingOrPaused) {
                            "Waiting for movement fixes..."
                        } else {
                            "Start a GPS drive or tap Simulate Drive to trace your route"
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

        Spacer(modifier = Modifier.height(8.dp))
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
private fun CockpitHeaderRow(snapshot: LiveDriveSnapshot) {
    val (statusLabel, badgeColor) = when (snapshot.status) {
        DriveStatus.IDLE -> "STANDBY" to TextSecondaryDark
        DriveStatus.MOVING -> "CRUISING" to TelemetryEmerald
        DriveStatus.IN_TRAFFIC -> "IN TRAFFIC" to TrafficAmber
        DriveStatus.PAUSED -> "PAUSED" to TextSecondaryDark
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "CAPTAIN'S LOG",
                style = MaterialTheme.typography.labelSmall,
                color = TelemetryCyan,
            )
            Text(
                text = "Drive Telemetry",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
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
                        .background(CockpitCard)
                        .border(1.dp, CockpitBorder, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = listOf(heading, accText).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor.copy(alpha = 0.16f))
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
                    containerColor = TelemetryCyan,
                    contentColor = Color(0xFF03232C),
                ),
            ) {
                Icon(
                    imageVector = CockpitIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Start GPS Drive",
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
                    tint = TrafficAmber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Simulate",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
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
                    tint = if (isPaused) TelemetryEmerald else TrafficAmber,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPaused) "Resume" else "Pause",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Button(
                onClick = onRequestFinish,
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertCrimson,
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
                    text = "Finish & Save",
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
    val totalMs = (activeDriveMs + trafficStoppedMs).coerceAtLeast(1L)
    val driveFraction = if (activeDriveMs + trafficStoppedMs == 0L) {
        0.5f
    } else {
        (activeDriveMs.toFloat() / totalMs.toFloat()).coerceIn(0.05f, 0.95f)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CockpitCard,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CockpitBorder, RoundedCornerShape(20.dp)),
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
                        text = "ACTUAL DRIVE TIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryEmerald,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DriveFormatters.formatDurationClock(activeDriveMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Vehicle moving >= ${DriveFormatters.formatSpeed(trafficThresholdKmh)} km/h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark,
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
                            tint = TrafficAmber,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "TIME IN TRAFFIC",
                            style = MaterialTheme.typography.labelSmall,
                            color = TrafficAmber,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DriveFormatters.formatDurationClock(trafficStoppedMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TrafficAmber,
                    )
                    Text(
                        text = "$trafficSharePercent% of drive • $trafficStopCount stops",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark,
                    )
                }
            }

            // Proportional Drive vs Traffic Split Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CockpitBorder),
            ) {
                Box(
                    modifier = Modifier
                        .weight(driveFraction)
                        .fillMaxHeight()
                        .background(TelemetryEmerald),
                )
                Box(
                    modifier = Modifier
                        .weight((1f - driveFraction).coerceAtLeast(0.05f))
                        .fillMaxHeight()
                        .background(TrafficAmber),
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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CockpitCard,
        modifier = modifier.border(1.dp, CockpitBorder, RoundedCornerShape(18.dp)),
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
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark,
            )
        }
    }
}

@Composable
private fun SmallTabPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) TelemetryCyan.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) TelemetryCyan else CockpitBorder,
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) TelemetryCyan else TextSecondaryDark,
        )
    }
}

@Composable
private fun StatusBannerCard(
    accent: Color,
    title: String,
    subtitle: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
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
                color = MaterialTheme.colorScheme.onSurface,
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
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TelemetryEmerald.copy(alpha = 0.14f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TelemetryEmerald.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable(onClick = onInspect),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TRIP LOGGED • ${trip.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryEmerald,
                )
                Text(
                    text = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km • Drive ${DriveFormatters.formatDurationCompact(trip.activeDriveDurationMs)} • Traffic ${DriveFormatters.formatDurationCompact(trip.trafficStoppedDurationMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Dismiss", color = TextSecondaryDark)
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
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(TripCategory.COMMUTE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Drive to Captain's Log") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${DriveFormatters.formatDistanceKm(snapshot.distanceKm)} km • Drive ${DriveFormatters.formatDurationCompact(snapshot.activeDriveDurationMs)} • Traffic ${DriveFormatters.formatDurationCompact(snapshot.trafficStoppedDurationMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryDark,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Trip title (optional)") },
                    placeholder = { Text("e.g. Morning Commute") },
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
                            label = { Text(cat.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmSave(title.takeIf { it.isNotBlank() }, category) }) {
                Text("Save Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Driving")
            }
        },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090E17)
@Composable
fun CockpitScreenActivePreview() {
    val sampleTrip = SampleTripsFactory.createSampleTrips().first()
    CaptainsLogTheme {
        CockpitScreen(
            snapshot = LiveDriveSnapshot(
                status = DriveStatus.MOVING,
                isSimulation = true,
                currentSpeedKmh = 76.4,
                headingDegrees = 48f,
                gpsAccuracyMeters = 4f,
                distanceKm = sampleTrip.distanceKm,
                activeDriveDurationMs = sampleTrip.activeDriveDurationMs,
                trafficStoppedDurationMs = sampleTrip.trafficStoppedDurationMs,
                movingAvgSpeedKmh = sampleTrip.movingAvgSpeedKmh,
                overallAvgSpeedKmh = sampleTrip.overallAvgSpeedKmh,
                maxSpeedKmh = sampleTrip.maxSpeedKmh,
                minMovingSpeedKmh = sampleTrip.minMovingSpeedKmh,
                trafficStopCount = sampleTrip.trafficStopCount,
                smoothnessScore = sampleTrip.smoothnessScore,
                estimatedFuelLiters = sampleTrip.estimatedFuelLiters,
                trafficIdleFuelLiters = sampleTrip.trafficIdleFuelLiters,
                routePoints = sampleTrip.routePoints,
            ),
            settings = DriveSettings(),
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
