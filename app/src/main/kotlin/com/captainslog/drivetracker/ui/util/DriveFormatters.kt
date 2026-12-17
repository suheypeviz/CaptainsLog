package com.captainslog.drivetracker.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    fun formatDateTime(epochMs: Long): String =
        dateTimeFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun formatTimeOfDay(epochMs: Long): String =
        timeOnlyFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
}
