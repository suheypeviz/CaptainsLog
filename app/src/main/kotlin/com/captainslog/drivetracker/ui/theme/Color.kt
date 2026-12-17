package com.captainslog.drivetracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark Obsidian Cockpit Constants
val ObsidianBg = Color(0xFF090E17)
val CockpitSurface = Color(0xFF101826)
val CockpitCard = Color(0xFF152032)
val CockpitCardElevated = Color(0xFF1C2A40)
val CockpitBorder = Color(0xFF263852)

val TelemetryCyan = Color(0xFF22D3EE)
val TelemetryEmerald = Color(0xFF10B981)
val TrafficAmber = Color(0xFFF59E0B)
val AlertCrimson = Color(0xFFF43F5E)
val MotorsportPurple = Color(0xFFC084FC)

val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)

// Pure-White Daylight Constants (uses maximum crisp white)
val PureWhite = Color(0xFFFFFFFF)
val PorcelainWhite = Color(0xFFFAFAFD)
val LightBorder = Color(0xFFE2E8F0)
val LightGridLine = Color(0xFFE9EEF5)

val DaylightTextPrimary = Color(0xFF0F172A)
val DaylightTextSecondary = Color(0xFF475569)

val DaylightCyan = Color(0xFF0284C7)
val DaylightEmerald = Color(0xFF059669)
val DaylightAmber = Color(0xFFD97706)
val DaylightCrimson = Color(0xFFE11D48)
val DaylightPurple = Color(0xFF7C3AED)

@Immutable
data class CockpitPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val chartCanvas: Color,
    val navBar: Color,
    val border: Color,
    val gridLine: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primaryAccent: Color,
    val onPrimaryAccent: Color,
    val emerald: Color,
    val amber: Color,
    val crimson: Color,
    val purple: Color,
)

val DarkCockpitPalette = CockpitPalette(
    isDark = true,
    background = ObsidianBg,
    surface = CockpitSurface,
    card = CockpitCard,
    cardElevated = CockpitCardElevated,
    chartCanvas = Color(0xFF0B111C),
    navBar = Color(0xFF0E1624),
    border = CockpitBorder,
    gridLine = CockpitBorder.copy(alpha = 0.36f),
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    primaryAccent = TelemetryCyan,
    onPrimaryAccent = Color(0xFF02232C),
    emerald = TelemetryEmerald,
    amber = TrafficAmber,
    crimson = AlertCrimson,
    purple = MotorsportPurple,
)

val LightWhiteCockpitPalette = CockpitPalette(
    isDark = false,
    background = PureWhite,
    surface = PureWhite,
    card = PureWhite,
    cardElevated = PorcelainWhite,
    chartCanvas = PureWhite,
    navBar = PureWhite,
    border = LightBorder,
    gridLine = LightGridLine,
    textPrimary = DaylightTextPrimary,
    textSecondary = DaylightTextSecondary,
    primaryAccent = DaylightCyan,
    onPrimaryAccent = PureWhite,
    emerald = DaylightEmerald,
    amber = DaylightAmber,
    crimson = DaylightCrimson,
    purple = DaylightPurple,
)

val LocalCockpitPalette = staticCompositionLocalOf { DarkCockpitPalette }
