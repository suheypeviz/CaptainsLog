package com.captainslog.drivetracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CockpitDarkColorScheme = darkColorScheme(
    primary = TelemetryCyan,
    onPrimary = Color(0xFF002730),
    primaryContainer = Color(0xFF0E3A4D),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = TelemetryEmerald,
    onSecondary = Color(0xFF00291B),
    secondaryContainer = Color(0xFF0E3B2E),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = TrafficAmber,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = Color(0xFF462A05),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFFE4E6),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CockpitSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CockpitSurface,
    surfaceContainer = CockpitCard,
    surfaceContainerHigh = CockpitCardElevated,
    surfaceContainerHighest = CockpitBorder,
    outline = CockpitBorder,
    outlineVariant = Color(0xFF1E2D44),
)

private val DaylightColorScheme = lightColorScheme(
    primary = TelemetryBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFE11D48),
    background = DaylightBg,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = DaylightTextSecondary,
    outline = Color(0xFFCBD5E1),
)

@Composable
fun CaptainsLogTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else DaylightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
