package com.captainslog.drivetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.captainslog.drivetracker.model.ThemeMode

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

private val PureWhiteLightColorScheme = lightColorScheme(
    primary = DaylightCyan,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = DaylightEmerald,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = DaylightAmber,
    onTertiary = PureWhite,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    error = DaylightCrimson,
    onError = PureWhite,
    background = PureWhite,
    onBackground = DaylightTextPrimary,
    surface = PureWhite,
    onSurface = DaylightTextPrimary,
    surfaceVariant = PorcelainWhite,
    onSurfaceVariant = DaylightTextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PureWhite,
    surfaceContainer = PureWhite,
    surfaceContainerHigh = PorcelainWhite,
    surfaceContainerHighest = Color(0xFFF1F5F9),
    outline = LightBorder,
    outlineVariant = LightGridLine,
)

@Composable
fun resolveIsDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun CaptainsLogTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = resolveIsDarkTheme(themeMode)
    val colorScheme = if (useDark) CockpitDarkColorScheme else PureWhiteLightColorScheme
    val palette = if (useDark) DarkCockpitPalette else LightWhiteCockpitPalette

    CompositionLocalProvider(LocalCockpitPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}

object CockpitTheme {
    val palette: CockpitPalette
        @Composable
        get() = LocalCockpitPalette.current
}
