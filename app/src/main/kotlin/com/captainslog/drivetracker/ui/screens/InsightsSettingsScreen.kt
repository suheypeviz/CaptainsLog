package com.captainslog.drivetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.captainslog.drivetracker.data.SampleTripsFactory
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.LifetimeInsights
import com.captainslog.drivetracker.ui.theme.AlertCrimson
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitBorder
import com.captainslog.drivetracker.ui.theme.CockpitCard
import com.captainslog.drivetracker.ui.theme.TelemetryCyan
import com.captainslog.drivetracker.ui.theme.TelemetryEmerald
import com.captainslog.drivetracker.ui.theme.TextSecondaryDark
import com.captainslog.drivetracker.ui.theme.TrafficAmber
import com.captainslog.drivetracker.ui.util.DriveFormatters
import kotlin.math.roundToInt

@Composable
fun InsightsSettingsScreen(
    insights: LifetimeInsights,
    settings: DriveSettings,
    onUpdateSettings: ((DriveSettings) -> DriveSettings) -> Unit,
    onSeedSampleTrips: () -> Unit,
    onClearAllTrips: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "LIFETIME ANALYTICS & PREFERENCES",
            style = MaterialTheme.typography.labelSmall,
            color = TelemetryCyan,
        )
        Text(
            text = "Insights & Settings",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // Hero Lifetime Summary Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CockpitCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CockpitBorder, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = "TOTAL KILOMETERS LOGGED",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetryCyan,
                        )
                        Text(
                            text = "${DriveFormatters.formatDistanceKm(insights.totalDistanceKm)} km",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${insights.tripCount} drives",
                        style = MaterialTheme.typography.titleMedium,
                        color = TelemetryEmerald,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TelemetryMetricTile(
                        label = "ACTUAL DRIVE TIME",
                        value = DriveFormatters.formatDurationCompact(insights.totalActiveDriveMs),
                        subValue = "Moving Avg ${DriveFormatters.formatSpeed(insights.avgMovingSpeedKmh)} km/h",
                        accent = TelemetryEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        label = "SPENT IN TRAFFIC",
                        value = DriveFormatters.formatDurationCompact(insights.totalTrafficMs),
                        subValue = "${insights.trafficSharePercent}% • ${insights.totalTrafficStops} stops",
                        accent = TrafficAmber,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TelemetryMetricTile(
                        label = "PEAK / MIN MOVING",
                        value = "${DriveFormatters.formatSpeedWhole(insights.allTimeMaxSpeedKmh)} / ${insights.lowestMovingSpeedKmh?.let { DriveFormatters.formatSpeedWhole(it) } ?: "--"} km/h",
                        subValue = "Overall Avg ${DriveFormatters.formatSpeed(insights.avgOverallSpeedKmh)} km/h",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        label = "FUEL & SMOOTHNESS",
                        value = DriveFormatters.formatFuelLiters(insights.totalFuelLiters),
                        subValue = "${DriveFormatters.formatFuelLiters(insights.totalTrafficFuelLiters)} idle • Score ${insights.avgSmoothnessScore}",
                        accent = TelemetryEmerald,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (insights.distanceByCategory.isNotEmpty()) {
                    val maxCatKm = insights.distanceByCategory.values.maxOrNull()?.coerceAtLeast(0.1) ?: 1.0
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "DISTANCE BY TRIP CATEGORY",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark,
                    )
                    insights.distanceByCategory.entries
                        .sortedByDescending { it.value }
                        .forEach { (cat, km) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(cat.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${DriveFormatters.formatDistanceKm(km)} km",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TelemetryCyan,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(CockpitBorder),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((km / maxCatKm).toFloat().coerceIn(0.04f, 1f))
                                            .fillMaxHeight()
                                            .background(TelemetryCyan),
                                    )
                                }
                            }
                        }
                }
            }
        }

        // Settings Section
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CockpitCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CockpitBorder, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "TELEMETRY THRESHOLDS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryCyan,
                )

                // Traffic Stop Speed Threshold
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Traffic / Stopped Threshold", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${DriveFormatters.formatSpeed(settings.trafficThresholdKmh)} km/h",
                            style = MaterialTheme.typography.titleMedium,
                            color = TrafficAmber,
                        )
                    }
                    Text(
                        "Speeds below this threshold during an active drive count toward Time in Traffic.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark,
                    )
                    Slider(
                        value = settings.trafficThresholdKmh.toFloat(),
                        onValueChange = { v ->
                            val rounded = (v * 2f).roundToInt() / 2.0
                            onUpdateSettings { it.copy(trafficThresholdKmh = rounded) }
                        },
                        valueRange = 1.5f..8.0f,
                    )
                }

                // Speed Alert Toggle & Threshold
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speed Limit Alert", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Highlight speedometer above ${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} km/h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondaryDark,
                            )
                        }
                        Switch(
                            checked = settings.enableSpeedAlerts,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(enableSpeedAlerts = enabled) }
                            },
                        )
                    }
                    if (settings.enableSpeedAlerts) {
                        Slider(
                            value = settings.speedLimitAlertKmh.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 5f).roundToInt() * 5).toDouble()
                                onUpdateSettings { it.copy(speedLimitAlertKmh = rounded) }
                            },
                            valueRange = 50f..160f,
                        )
                    }
                }

                // Fuel Economy Profile
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Vehicle Fuel Consumption", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${DriveFormatters.formatSpeed(settings.fuelLitersPer100Km)} L/100km",
                            style = MaterialTheme.typography.titleMedium,
                            color = TelemetryEmerald,
                        )
                    }
                    Slider(
                        value = settings.fuelLitersPer100Km.toFloat(),
                        onValueChange = { v ->
                            val rounded = (v * 10f).roundToInt() / 10.0
                            onUpdateSettings { it.copy(fuelLitersPer100Km = rounded) }
                        },
                        valueRange = 3.5f..16.0f,
                    )
                }

                // Keep Screen Awake
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Screen On While Driving", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Prevents display sleep while the cockpit is recording.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondaryDark,
                        )
                    }
                    Switch(
                        checked = settings.keepScreenOnDuringDrive,
                        onCheckedChange = { keep ->
                            onUpdateSettings { it.copy(keepScreenOnDuringDrive = keep) }
                        },
                    )
                }
            }
        }

        // Data Management Card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onSeedSampleTrips,
                modifier = Modifier.weight(1f),
            ) {
                Text("Add Sample Drives")
            }
            OutlinedButton(
                onClick = { confirmClear = true },
                modifier = Modifier.weight(1f),
            ) {
                Text("Clear Logbook", color = AlertCrimson)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all recorded trips?") },
            text = { Text("This permanently removes all saved drives from local storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAllTrips()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090E17)
@Composable
fun InsightsSettingsScreenPreview() {
    val samples = SampleTripsFactory.createSampleTrips()
    CaptainsLogTheme {
        InsightsSettingsScreen(
            insights = TripRepository.computeInsights(samples),
            settings = DriveSettings(),
            onUpdateSettings = {},
            onSeedSampleTrips = {},
            onClearAllTrips = {},
        )
    }
}
