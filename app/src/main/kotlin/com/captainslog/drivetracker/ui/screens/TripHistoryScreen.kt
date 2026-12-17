package com.captainslog.drivetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.captainslog.drivetracker.model.DriveEventType
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.components.SpeedTimelineChart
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
fun TripHistoryScreen(
    trips: List<TripRecord>,
    selectedCategory: TripCategory?,
    onSelectCategory: (TripCategory?) -> Unit,
    onTripClick: (TripRecord) -> Unit,
    onSeedSampleTrips: () -> Unit,
    onStartSimulatedDrive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredTrips = if (selectedCategory == null) {
        trips
    } else {
        trips.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "CAPTAIN'S LOGBOOK",
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryCyan,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "Recorded Drives",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${filteredTrips.size} trips • ${DriveFormatters.formatDistanceKm(filteredTrips.sumOf { it.distanceKm })} km",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All") },
                    )
                    TripCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                onSelectCategory(if (selectedCategory == cat) null else cat)
                            },
                            label = { Text(cat.label) },
                        )
                    }
                }
            }
        }

        if (filteredTrips.isEmpty()) {
            item {
                EmptyTripHistoryCard(
                    hasAnyTrips = trips.isNotEmpty(),
                    onSeedSampleTrips = onSeedSampleTrips,
                    onStartSimulatedDrive = onStartSimulatedDrive,
                )
            }
        } else {
            items(filteredTrips, key = { it.id }) { trip ->
                TripSummaryCard(
                    trip = trip,
                    onClick = { onTripClick(trip) },
                )
            }
        }
    }
}

@Composable
private fun EmptyTripHistoryCard(
    hasAnyTrips: Boolean,
    onSeedSampleTrips: () -> Unit,
    onStartSimulatedDrive: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CockpitCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CockpitBorder, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = CockpitIcons.RouteLog,
                contentDescription = null,
                tint = TelemetryCyan,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = if (hasAnyTrips) "No drives in this category" else "Your logbook is ready",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = if (hasAnyTrips) {
                    "Switch category filters above to view your other logged trips."
                } else {
                    "Record a real GPS drive, run a live simulated drive, or load sample drives to explore route maps, traffic ratios, and GPX/CSV exports."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark,
            )
            if (!hasAnyTrips) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSeedSampleTrips,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TelemetryCyan,
                            contentColor = Color(0xFF03232C),
                        ),
                    ) {
                        Text("Load Sample Drives", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onStartSimulatedDrive) {
                        Text("Simulate Live")
                    }
                }
            }
        }
    }
}

@Composable
fun TripSummaryCard(
    trip: TripRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CockpitCard,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CockpitBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(TelemetryCyan.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = trip.category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                            )
                        }
                        if (trip.trafficSharePercent >= 25) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TrafficAmber.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "${trip.trafficSharePercent}% TRAFFIC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrafficAmber,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = DriveFormatters.formatDateTime(trip.startTimeMs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TelemetryCyan,
                    )
                    Text(
                        text = "Smoothness ${trip.smoothnessScore}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TelemetryEmerald,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MiniStatColumn(
                    label = "Drive Time",
                    value = DriveFormatters.formatDurationCompact(trip.activeDriveDurationMs),
                    color = TelemetryEmerald,
                )
                MiniStatColumn(
                    label = "In Traffic",
                    value = "${DriveFormatters.formatDurationCompact(trip.trafficStoppedDurationMs)} (${trip.trafficStopCount})",
                    color = TrafficAmber,
                )
                MiniStatColumn(
                    label = "Avg (Move/All)",
                    value = "${DriveFormatters.formatSpeedWhole(trip.movingAvgSpeedKmh)} / ${DriveFormatters.formatSpeedWhole(trip.overallAvgSpeedKmh)} km/h",
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MiniStatColumn(
                    label = "Max / Min",
                    value = "${DriveFormatters.formatSpeedWhole(trip.maxSpeedKmh)} / ${trip.minMovingSpeedKmh?.let { DriveFormatters.formatSpeedWhole(it) } ?: "--"}",
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MiniStatColumn(
    label: String,
    value: String,
    color: Color,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryDark,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailBottomSheet(
    trip: TripRecord,
    settings: DriveSettings,
    onDismiss: () -> Unit,
    onUpdateMeta: (title: String, category: TripCategory) -> Unit,
    onExportGpx: (TripRecord) -> Unit,
    onExportCsv: (TripRecord) -> Unit,
    onDeleteTrip: (TripRecord) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEditDialog by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${trip.category.label.uppercase()} • ${DriveFormatters.formatDateTime(trip.startTimeMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryCyan,
                    )
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                Row {
                    TextButton(onClick = { showEditDialog = true }) {
                        Text("Edit")
                    }
                    IconButton(onClick = { onDeleteTrip(trip) }) {
                        Icon(
                            imageVector = CockpitIcons.Trash,
                            contentDescription = "Delete trip",
                            tint = AlertCrimson,
                        )
                    }
                }
            }

            // Route Map
            RoutePathCanvas(points = trip.routePoints)

            // Speed Profile Chart
            SpeedTimelineChart(
                points = trip.routePoints,
                speedLimitKmh = settings.speedLimitAlertKmh,
            )

            // Drive vs Traffic Split
            DriveVsTrafficCard(
                activeDriveMs = trip.activeDriveDurationMs,
                trafficStoppedMs = trip.trafficStoppedDurationMs,
                trafficSharePercent = trip.trafficSharePercent,
                trafficStopCount = trip.trafficStopCount,
                trafficThresholdKmh = settings.trafficThresholdKmh,
            )

            // Complete Telemetry Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = "TOTAL DISTANCE",
                    value = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km",
                    subValue = "Total time ${DriveFormatters.formatDurationCompact(trip.totalTrackedDurationMs)}",
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = "AVERAGE SPEED",
                    value = "${DriveFormatters.formatSpeed(trip.movingAvgSpeedKmh)} km/h",
                    subValue = "Overall ${DriveFormatters.formatSpeed(trip.overallAvgSpeedKmh)} km/h",
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = "MAX SPEED",
                    value = "${DriveFormatters.formatSpeed(trip.maxSpeedKmh)} km/h",
                    subValue = if (trip.overspeedDurationMs > 0L) {
                        "Above limit ${DriveFormatters.formatDurationCompact(trip.overspeedDurationMs)}"
                    } else {
                        "Within speed limit"
                    },
                    accent = if (trip.overspeedDurationMs > 0L) AlertCrimson else TelemetryEmerald,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = "MIN MOVING SPEED",
                    value = trip.minMovingSpeedKmh?.let { "${DriveFormatters.formatSpeed(it)} km/h" } ?: "-- km/h",
                    subValue = "Lowest non-stopped crawl",
                    accent = TrafficAmber,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = "DRIVING SMOOTHNESS",
                    value = "${trip.smoothnessScore} / 100",
                    subValue = "${trip.hardBrakeCount} hard brakes • ${trip.rapidAccelCount} rapid accels",
                    accent = TelemetryEmerald,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = "ESTIMATED FUEL",
                    value = DriveFormatters.formatFuelLiters(trip.estimatedFuelLiters),
                    subValue = "${DriveFormatters.formatFuelLiters(trip.trafficIdleFuelLiters)} burned in traffic",
                    accent = TrafficAmber,
                    modifier = Modifier.weight(1f),
                )
            }

            if (trip.events.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CockpitCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CockpitBorder, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "DRIVING EVENTS (${trip.events.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondaryDark,
                        )
                        trip.events.take(12).forEach { ev ->
                            val evColor = when (ev.type) {
                                DriveEventType.TRAFFIC_STOP -> TrafficAmber
                                DriveEventType.HARD_BRAKE, DriveEventType.OVERSPEED -> AlertCrimson
                                DriveEventType.RAPID_ACCEL -> TelemetryCyan
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${ev.type.label} • ${ev.detail}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = evColor,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = DriveFormatters.formatTimeOfDay(ev.timestampMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryDark,
                                )
                            }
                        }
                    }
                }
            }

            // GPX & CSV Export Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onExportGpx(trip) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryCyan,
                        contentColor = Color(0xFF03232C),
                    ),
                ) {
                    Icon(
                        imageVector = CockpitIcons.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export GPX", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onExportCsv(trip) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = CockpitIcons.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showEditDialog) {
        var editedTitle by rememberSaveable(trip.id) { mutableStateOf(trip.title) }
        var editedCategory by rememberSaveable(trip.id) { mutableStateOf(trip.category) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TripCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = editedCategory == cat,
                                onClick = { editedCategory = cat },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMeta(editedTitle.ifBlank { trip.title }, editedCategory)
                        showEditDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090E17)
@Composable
fun TripHistoryScreenPreview() {
    CaptainsLogTheme {
        TripHistoryScreen(
            trips = SampleTripsFactory.createSampleTrips(),
            selectedCategory = null,
            onSelectCategory = {},
            onTripClick = {},
            onSeedSampleTrips = {},
            onStartSimulatedDrive = {},
        )
    }
}
