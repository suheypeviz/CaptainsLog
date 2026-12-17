package com.captainslog.drivetracker.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object DriveFormatters {
    private val dateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
    private val timeOnlyFormatter =
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())

    fun formatDistanceKm(km: Double): String =
        if (km < 10.0) {
            String.format(Locale.US, "%.2f", km)
        } else {
            String.format(Locale.US, "%.1f", km)
        }

    fun formatSpeed(kmh: Double): String =
        String.format(Locale.US, "%.1f", kmh)

    fun formatSpeedWhole(kmh: Double): String =
        String.format(Locale.US, "%.0f", kmh)

    fun formatG(g: Double): String =
        String.format(Locale.US, "%.2fG", g)

    fun formatBenchmarkSec(sec: Double?): String =
        sec?.let { String.format(Locale.US, "%.2fs", it) } ?: "--"

    fun formatLapTime(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0L) return "--:--.---"
        val minutes = durationMs / 60_000L
        val seconds = (durationMs % 60_000L) / 1000L
        val millis = durationMs % 1000L
        return String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millis)
    }

    fun formatSectorTime(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0L) return "--.--"
        val sec = durationMs / 1000.0
        return String.format(Locale.US, "%.2fs", sec)
    }

    fun formatLapDelta(deltaMs: Long?): String {
        if (deltaMs == null) return "±0.00s"
        val sign = if (deltaMs <= 0L) "-" else "+"
        val sec = abs(deltaMs) / 1000.0
        return String.format(Locale.US, "%s%.2fs", sign, sec)
    }

    fun formatDurationClock(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationCompact(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    fun formatFuelLiters(liters: Double): String =
        String.format(Locale.US, "%.2f L", liters)

    fun formatFuelRate(lPer100: Double): String =
        String.format(Locale.US, "%.1f L/100", lPer100)

    fun formatDateTime(epochMs: Long): String =
        dateTimeFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun formatTimeOfDay(epochMs: Long): String =
        timeOnlyFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
}
