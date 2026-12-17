package com.captainslog.drivetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.captainslog.drivetracker.data.SampleTripsFactory
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.AppLanguage
import com.captainslog.drivetracker.model.BadgeTier
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriverBadgeStatus
import com.captainslog.drivetracker.model.LifetimeInsights
import com.captainslog.drivetracker.model.ThemeMode
import com.captainslog.drivetracker.tracking.BadgeEngine
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsSettingsScreen(
    insights: LifetimeInsights,
    badges: List<DriverBadgeStatus>,
    settings: DriveSettings,
    onUpdateSettings: ((DriveSettings) -> DriveSettings) -> Unit,
    onPlayTestChime: () -> Unit,
    onSeedSampleTrips: () -> Unit,
    onClearAllTrips: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = strings.insightsTag,
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryAccent,
        )
        Text(
            text = strings.insightsTitle,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary,
        )

        // Appearance (Pure White Light / Dark / Follow System) & 4-Language Switcher Card
        AppearanceAndLanguageCard(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
        )

        // Driver Badges Showcase Gallery (Smooth Operator, Hypermiler, Apex Predator, etc.)
        DriverBadgesGalleryCard(badges = badges)

        // Hero Lifetime Summary Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.card,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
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
                            text = strings.totalKmLogged,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryAccent,
                        )
                        Text(
                            text = "${DriveFormatters.formatDistanceKm(insights.totalDistanceKm)} km",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary,
                        )
                    }
                    Text(
                        text = "${insights.tripCount} ${strings.drivesCountSuffix}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.emerald,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TelemetryMetricTile(
                        label = strings.actualDriveTime,
                        value = DriveFormatters.formatDurationCompact(insights.totalActiveDriveMs),
                        subValue = "Avg ${DriveFormatters.formatSpeed(insights.avgMovingSpeedKmh)} km/h",
                        accent = palette.emerald,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        label = strings.timeInTraffic,
                        value = DriveFormatters.formatDurationCompact(insights.totalTrafficMs),
                        subValue = "${insights.trafficSharePercent}% • ${insights.totalTrafficStops} stops",
                        accent = palette.amber,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TelemetryMetricTile(
                        label = "${strings.ecoScoreLabel} & GLIDE",
                        value = "Eco ${insights.avgEcoScore} • Smooth ${insights.avgSmoothnessScore}",
                        subValue = "${DriveFormatters.formatDistanceKm(insights.totalCoastingKm)} km ${strings.legendCoast.lowercase()}",
                        accent = palette.emerald,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        label = strings.petrolheadHeader.take(15),
                        value = "${DriveFormatters.formatG(insights.allTimeMaxG)} • ${insights.allTimePeakHp} HP",
                        subValue = "0–100: ${DriveFormatters.formatBenchmarkSec(insights.allTimeBest0To100Sec)} • ${insights.totalTrackLaps} laps",
                        accent = palette.purple,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (insights.distanceByCategory.isNotEmpty()) {
                    val maxCatKm = insights.distanceByCategory.values.maxOrNull()?.coerceAtLeast(0.1) ?: 1.0
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.distanceByCategory,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    insights.distanceByCategory.entries
                        .sortedByDescending { it.value }
                        .forEach { (cat, km) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = strings.categoryLabel(cat),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = "${DriveFormatters.formatDistanceKm(km)} km",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.primaryAccent,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(palette.border),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((km / maxCatKm).toFloat().coerceIn(0.04f, 1f))
                                            .fillMaxHeight()
                                            .background(palette.primaryAccent),
                                    )
                                }
                            }
                        }
                }
            }
        }

        // Telemetry Thresholds, Chime Sound & Vehicle Physics Settings Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.card,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = strings.settingsThresholdsTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryAccent,
                )

                // Traffic Stop Threshold
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(strings.trafficThresholdLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            "${DriveFormatters.formatSpeed(settings.trafficThresholdKmh)} km/h",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.amber,
                        )
                    }
                    Text(
                        strings.trafficThresholdDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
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

                // Speed Limit Alert + Subtle Acoustic Chime
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.speedLimitAlertLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                "${DriveFormatters.formatSpeedWhole(settings.speedLimitAlertKmh)} km/h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.crimson,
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
                            valueRange = 50f..180f,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.speedAlertSoundLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    strings.speedAlertSoundDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                            }
                            Switch(
                                checked = settings.enableSpeedAlertSound,
                                onCheckedChange = { snd ->
                                    onUpdateSettings { it.copy(enableSpeedAlertSound = snd) }
                                },
                            )
                        }
                        OutlinedButton(
                            onClick = onPlayTestChime,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(strings.btnTestChime, color = palette.primaryAccent)
                        }
                    }
                }

                // Fuel Economy Baseline
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(strings.fuelConsumptionLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            "${DriveFormatters.formatSpeed(settings.fuelLitersPer100Km)} L/100km",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.emerald,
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

                // Vehicle Mass (kg) for Wheel HP & Braking Energy Math
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(strings.vehicleMassLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            "${settings.vehicleMassKg.roundToInt()} kg",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.purple,
                        )
                    }
                    Slider(
                        value = settings.vehicleMassKg.toFloat(),
                        onValueChange = { v ->
                            val rounded = ((v / 25f).roundToInt() * 25).toDouble()
                            onUpdateSettings { it.copy(vehicleMassKg = rounded) }
                        },
                        valueRange = 900f..2800f,
                    )
                }

                // Keep Screen Awake
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.keepScreenOnLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            strings.keepScreenOnDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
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

        // Sample Data & Clear Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onSeedSampleTrips,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings.btnLoadSamples, color = palette.textPrimary)
            }
            OutlinedButton(
                onClick = { confirmClear = true },
                modifier = Modifier.weight(1f),
            ) {
                Text(strings.btnClearLogbook, color = palette.crimson)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.card,
            title = { Text(strings.clearConfirmTitle, color = palette.textPrimary) },
            text = { Text(strings.clearConfirmBody, color = palette.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAllTrips()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                ) {
                    Text(strings.btnDelete, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(strings.btnCancel)
                }
            },
        )
    }
}

@Composable
private fun AppearanceAndLanguageCard(
    settings: DriveSettings,
    onUpdateSettings: ((DriveSettings) -> DriveSettings) -> Unit,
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
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.settingsAppearanceTitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryAccent,
            )

            Text(
                text = strings.themeModeLabel,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                        label = { Text(strings.themeLabel(mode)) },
                    )
                }
            }

            Text(
                text = strings.languageLabel,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    val label = if (lang == AppLanguage.SYSTEM) {
                        strings.systemLanguageOption
                    } else {
                        lang.nativeName
                    }
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { onUpdateSettings { it.copy(language = lang) } },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverBadgesGalleryCard(badges: List<DriverBadgeStatus>) {
    val palette = CockpitTheme.palette
    val strings = appStrings()
    val unlockedCount = badges.count { it.isUnlocked }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = CockpitIcons.Medal,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = strings.badgesSectionTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.amber,
                    )
                }
                Text(
                    text = String.format(Locale.US, strings.badgesUnlockedFormat, unlockedCount, badges.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.emerald,
                )
            }

            badges.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { badge ->
                        BadgeTile(
                            badge = badge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeTile(
    badge: DriverBadgeStatus,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()
    val copy = strings.badgeCopy(badge.id)

    val tierColor = when (badge.tier) {
        BadgeTier.BRONZE -> Color(0xFFD97706)
        BadgeTier.SILVER -> palette.primaryAccent
        BadgeTier.GOLD -> palette.amber
        BadgeTier.PLATINUM -> palette.purple
    }
    val borderColor = if (badge.isUnlocked) tierColor.copy(alpha = 0.7f) else palette.border
    val bgColor = if (badge.isUnlocked) tierColor.copy(alpha = 0.08f) else palette.cardElevated

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (badge.isUnlocked) tierColor.copy(alpha = 0.22f) else palette.border),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CockpitIcons.Medal,
                    contentDescription = null,
                    tint = if (badge.isUnlocked) tierColor else palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = badge.progressLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (badge.isUnlocked) tierColor else palette.textSecondary,
            )
        }

        Text(
            text = copy.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (badge.isUnlocked) palette.textPrimary else palette.textSecondary,
        )
        Text(
            text = copy.description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.border),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(badge.progressFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(if (badge.isUnlocked) tierColor else palette.primaryAccent.copy(alpha = 0.6f)),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun InsightsLightPreview() {
    val samples = SampleTripsFactory.createSampleTrips()
    val insights = TripRepository.computeInsights(samples)
    CaptainsLogTheme(themeMode = ThemeMode.LIGHT) {
        InsightsSettingsScreen(
            insights = insights,
            badges = BadgeEngine.evaluateBadges(samples, insights),
            settings = DriveSettings(themeMode = ThemeMode.LIGHT),
            onUpdateSettings = {},
            onPlayTestChime = {},
            onSeedSampleTrips = {},
            onClearAllTrips = {},
        )
    }
}
