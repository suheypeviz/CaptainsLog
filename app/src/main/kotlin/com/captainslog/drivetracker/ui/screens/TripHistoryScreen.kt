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
import com.captainslog.drivetracker.model.ThemeMode
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.components.RoutePathCanvas
import com.captainslog.drivetracker.ui.components.SpeedTimelineChart
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import java.util.Locale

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
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val filteredTrips = if (selectedCategory == null) {
        trips
    } else {
        trips.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.logbookTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryAccent,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = strings.logbookTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            strings.tripsCountFormat,
                            filteredTrips.size,
                            DriveFormatters.formatDistanceKm(filteredTrips.sumOf { it.distanceKm }),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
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
                        label = { Text(strings.filterAll) },
                    )
                    TripCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                onSelectCategory(if (selectedCategory == cat) null else cat)
                            },
                            label = { Text(strings.categoryLabel(cat)) },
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
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = CockpitIcons.RouteLog,
                contentDescription = null,
                tint = palette.primaryAccent,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = if (hasAnyTrips) strings.emptyCategoryTitle else strings.emptyLogbookTitle,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
            )
            Text(
                text = strings.emptyLogbookBody,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            if (!hasAnyTrips) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSeedSampleTrips,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent,
                        ),
                    ) {
                        Text(strings.btnLoadSamples, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onStartSimulatedDrive) {
                        Text(strings.btnSimulate, color = palette.textPrimary)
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
    val palette = CockpitTheme.palette
    val strings = appStrings()
    val isTrackDay = trip.category == TripCategory.TRACK_DAY
    val catColor = if (isTrackDay) palette.purple else palette.primaryAccent

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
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
                                .background(catColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = strings.categoryLabel(trip.category).uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = catColor,
                            )
                        }
                        if (trip.completedLapsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.purple.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "${trip.completedLapsCount} LAPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.purple,
                                )
                            }
                        } else if (!isTrackDay && trip.trafficSharePercent >= 25) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.amber.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "${trip.trafficSharePercent}% ${strings.legendTraffic.uppercase(Locale.getDefault())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.amber,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = DriveFormatters.formatDateTime(trip.startTimeMs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km",
                        style = MaterialTheme.typography.headlineMedium,
                        color = catColor,
                    )
                    Text(
                        text = if (isTrackDay) {
                            "${strings.bestLapLabel} ${DriveFormatters.formatLapTime(trip.bestLapMs)}"
                        } else {
                            "Smooth ${trip.smoothnessScore} • Eco ${trip.ecoScore}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isTrackDay) palette.purple else palette.emerald,
                    )
                }
            }

            if (isTrackDay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiniStatColumn(
                        label = strings.bestLapLabel,
                        value = DriveFormatters.formatLapTime(trip.bestLapMs),
                        color = palette.purple,
                    )
                    MiniStatColumn(
                        label = strings.run0To100,
                        value = DriveFormatters.formatBenchmarkSec(trip.best0To100Sec),
                        color = palette.emerald,
                    )
                    MiniStatColumn(
                        label = strings.sessionTopSpeedLabel,
                        value = "${DriveFormatters.formatSpeedWhole(trip.maxSpeedKmh)} km/h",
                        color = palette.textPrimary,
                    )
                    MiniStatColumn(
                        label = strings.peakGLabel,
                        value = DriveFormatters.formatG(trip.maxCombinedG),
                        color = palette.purple,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiniStatColumn(
                        label = strings.actualDriveTime,
                        value = DriveFormatters.formatDurationCompact(trip.activeDriveDurationMs),
                        color = palette.emerald,
                    )
                    MiniStatColumn(
                        label = strings.timeInTraffic,
                        value = "${DriveFormatters.formatDurationCompact(trip.trafficStoppedDurationMs)} (${trip.trafficStopCount})",
                        color = palette.amber,
                    )
                    MiniStatColumn(
                        label = "Avg / Max",
                        value = "${DriveFormatters.formatSpeedWhole(trip.movingAvgSpeedKmh)} / ${DriveFormatters.formatSpeedWhole(trip.maxSpeedKmh)} km/h",
                        color = palette.textPrimary,
                    )
                    MiniStatColumn(
                        label = strings.peakGLabel,
                        value = DriveFormatters.formatG(trip.maxCombinedG),
                        color = palette.purple,
                    )
                }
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
    val palette = CockpitTheme.palette
    Column {
        Text(
            text = label.take(12),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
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
    val palette = CockpitTheme.palette
    val strings = appStrings()
    val isTrackDay = trip.category == TripCategory.TRACK_DAY
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEditDialog by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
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
                        text = "${strings.categoryLabel(trip.category).uppercase(Locale.getDefault())} • ${DriveFormatters.formatDateTime(trip.startTimeMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTrackDay) palette.purple else palette.primaryAccent,
                    )
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                    )
                }
                Row {
                    TextButton(onClick = { showEditDialog = true }) {
                        Text(strings.btnEdit)
                    }
                    IconButton(onClick = { onDeleteTrip(trip) }) {
                        Icon(
                            imageVector = CockpitIcons.Trash,
                            contentDescription = strings.btnDelete,
                            tint = palette.crimson,
                        )
                    }
                }
            }

            RoutePathCanvas(
                points = trip.routePoints,
                trackModeOnly = isTrackDay,
            )

            SpeedTimelineChart(
                points = trip.routePoints,
                speedLimitKmh = settings.speedLimitAlertKmh,
            )

            if (!isTrackDay) {
                DriveVsTrafficCard(
                    activeDriveMs = trip.activeDriveDurationMs,
                    trafficStoppedMs = trip.trafficStoppedDurationMs,
                    trafficSharePercent = trip.trafficSharePercent,
                    trafficStopCount = trip.trafficStopCount,
                    trafficThresholdKmh = settings.trafficThresholdKmh,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.totalKmLogged,
                    value = "${DriveFormatters.formatDistanceKm(trip.distanceKm)} km",
                    subValue = "${strings.coastingLabel}: ${DriveFormatters.formatDistanceKm(trip.coastingDistanceKm)} km",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.movingAvgSpeed,
                    value = "${DriveFormatters.formatSpeed(trip.movingAvgSpeedKmh)} km/h",
                    subValue = "${strings.overallAvgPrefix} ${DriveFormatters.formatSpeed(trip.overallAvgSpeedKmh)} km/h",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.maxSpeed,
                    value = "${DriveFormatters.formatSpeed(trip.maxSpeedKmh)} km/h",
                    subValue = "${strings.minMovingSpeed}: ${trip.minMovingSpeedKmh?.let { "${DriveFormatters.formatSpeed(it)} km/h" } ?: "--"}",
                    accent = if (trip.overspeedDurationMs > 0L) palette.crimson else palette.emerald,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = "${strings.ecoScoreLabel} & FUEL",
                    value = "Eco ${trip.ecoScore} • Smooth ${trip.smoothnessScore}",
                    subValue = "${DriveFormatters.formatFuelLiters(trip.estimatedFuelLiters)} (${DriveFormatters.formatFuelRate(trip.effectiveLitersPer100Km)})",
                    accent = palette.emerald,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryMetricTile(
                    label = strings.peakGLabel,
                    value = DriveFormatters.formatG(trip.maxCombinedG),
                    subValue = "0–100: ${DriveFormatters.formatBenchmarkSec(trip.best0To100Sec)}",
                    accent = palette.purple,
                    modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                    label = strings.bestLapLabel,
                    value = DriveFormatters.formatLapTime(trip.bestLapMs),
                    subValue = "${trip.completedLapsCount} timed laps",
                    accent = palette.purple,
                    modifier = Modifier.weight(1f),
                )
            }

            if (trip.events.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.card,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.border, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${strings.drivingEventsHeader} (${trip.events.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                        trip.events.take(12).forEach { ev ->
                            val evColor = when (ev.type) {
                                DriveEventType.TRAFFIC_STOP -> palette.amber
                                DriveEventType.HARD_BRAKE, DriveEventType.OVERSPEED -> palette.crimson
                                DriveEventType.LAP_COMPLETED, DriveEventType.LAUNCH_0_100 -> palette.purple
                                DriveEventType.RAPID_ACCEL -> palette.primaryAccent
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${strings.eventLabel(ev.type)} • ${ev.detail}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = evColor,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = DriveFormatters.formatTimeOfDay(ev.timestampMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onExportGpx(trip) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent,
                    ),
                ) {
                    Icon(CockpitIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.btnExportGpx, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onExportCsv(trip) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(CockpitIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.btnExportCsv, color = palette.textPrimary)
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
            containerColor = palette.card,
            title = { Text(strings.btnEdit, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text(strings.tripTitleHint) },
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
                                label = { Text(strings.categoryLabel(cat)) },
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
                    Text(strings.btnSaveTrip)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(strings.btnCancel)
                }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TripHistoryLightPreview() {
    CaptainsLogTheme(themeMode = ThemeMode.LIGHT) {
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
