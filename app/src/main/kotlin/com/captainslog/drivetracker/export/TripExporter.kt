package com.captainslog.drivetracker.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.captainslog.drivetracker.model.TripRecord
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object TripExporter {
    private val isoFormatter: DateTimeFormatter =
        DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC)

    /** Formats a completed [TripRecord] as a GPX 1.1 XML track document. */
    fun toGpx(trip: TripRecord): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine(
            """<gpx version="1.1" creator="Captain's Log Drive Tracker" xmlns="http://www.topografix.com/GPX/1/1">"""
        )
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>${escapeXml(trip.title)}</name>")
        sb.appendLine("    <time>${isoFormatter.format(Instant.ofEpochMilli(trip.startTimeMs))}</time>")
        sb.appendLine(
            "    <desc>${
                escapeXml(
                    String.format(
                        Locale.US,
                        "Distance: %.2f km | Moving Avg: %.1f km/h | Overall Avg: %.1f km/h | Max: %.1f km/h | TrafficStops: %d | EcoScore: %d | MaxG: %.2f",
                        trip.distanceKm,
                        trip.movingAvgSpeedKmh,
                        trip.overallAvgSpeedKmh,
                        trip.maxSpeedKmh,
                        trip.trafficStopCount,
                        trip.ecoScore,
                        trip.maxCombinedG,
                    )
                )
            }</desc>"
        )
        sb.appendLine("  </metadata>")
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${escapeXml(trip.title)}</name>")
        sb.appendLine("    <type>${escapeXml(trip.category.name)}</type>")
        sb.appendLine("    <trkseg>")
        for (pt in trip.routePoints) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    """      <trkpt lat="%.6f" lon="%.6f">""",
                    pt.latitude,
                    pt.longitude,
                )
            )
            pt.altitudeMeters?.let {
                sb.appendLine(String.format(Locale.US, "        <ele>%.1f</ele>", it))
            }
            sb.appendLine("        <time>${isoFormatter.format(Instant.ofEpochMilli(pt.timestampMs))}</time>")
            sb.appendLine("        <extensions>")
            sb.appendLine(String.format(Locale.US, "          <speedKmh>%.2f</speedKmh>", pt.speedKmh))
            sb.appendLine("          <inTraffic>${pt.isTrafficStop}</inTraffic>")
            sb.appendLine("          <coasting>${pt.isCoasting}</coasting>")
            sb.appendLine(String.format(Locale.US, "          <combinedG>%.2f</combinedG>", pt.combinedG))
            sb.appendLine("        </extensions>")
            sb.appendLine("      </trkpt>")
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    /** Formats a completed [TripRecord] as a CSV telemetry report. */
    fun toCsv(trip: TripRecord): String {
        val sb = StringBuilder()
        sb.appendLine("# Captain's Log Trip Summary")
        sb.appendLine("Title,${escapeCsv(trip.title)}")
        sb.appendLine("Category,${escapeCsv(trip.category.name)}")
        sb.appendLine("StartUTC,${isoFormatter.format(Instant.ofEpochMilli(trip.startTimeMs))}")
        sb.appendLine("EndUTC,${isoFormatter.format(Instant.ofEpochMilli(trip.endTimeMs))}")
        sb.appendLine(String.format(Locale.US, "DistanceKm,%.3f", trip.distanceKm))
        sb.appendLine("ActiveDriveSeconds,${trip.activeDriveDurationMs / 1000}")
        sb.appendLine("TrafficStoppedSeconds,${trip.trafficStoppedDurationMs / 1000}")
        sb.appendLine(String.format(Locale.US, "MovingAvgSpeedKmh,%.2f", trip.movingAvgSpeedKmh))
        sb.appendLine(String.format(Locale.US, "OverallAvgSpeedKmh,%.2f", trip.overallAvgSpeedKmh))
        sb.appendLine(String.format(Locale.US, "MaxSpeedKmh,%.2f", trip.maxSpeedKmh))
        sb.appendLine(
            "MinMovingSpeedKmh,${trip.minMovingSpeedKmh?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"}"
        )
        sb.appendLine("TrafficStopCount,${trip.trafficStopCount}")
        sb.appendLine("SmoothnessScore,${trip.smoothnessScore}")
        sb.appendLine("EcoScore,${trip.ecoScore}")
        sb.appendLine(String.format(Locale.US, "CoastingDistanceKm,%.3f", trip.coastingDistanceKm))
        sb.appendLine(String.format(Locale.US, "MaxCombinedG,%.2f", trip.maxCombinedG))
        sb.appendLine("PeakEstimatedHp,${trip.peakEstimatedHp}")
        sb.appendLine("CompletedLaps,${trip.completedLapsCount}")
        sb.appendLine()
        sb.appendLine("timestamp_utc,latitude,longitude,speed_kmh,in_traffic,overspeed,coasting,combined_g")
        for (pt in trip.routePoints) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%s,%.6f,%.6f,%.2f,%b,%b,%b,%.2f",
                    isoFormatter.format(Instant.ofEpochMilli(pt.timestampMs)),
                    pt.latitude,
                    pt.longitude,
                    pt.speedKmh,
                    pt.isTrafficStop,
                    pt.isOverspeed,
                    pt.isCoasting,
                    pt.combinedG,
                )
            )
        }
        return sb.toString()
    }

    /** Writes an export file into cache/exports and launches Android's Share sheet. */
    fun shareTripFile(context: Context, trip: TripRecord, asGpx: Boolean) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = trip.title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "drive" }
        val ext = if (asGpx) "gpx" else "csv"
        val mime = if (asGpx) "application/gpx+xml" else "text/csv"
        val file = File(exportDir, "${safeTitle}_${trip.id.coerceAtLeast(1L)}.$ext")
        file.writeText(if (asGpx) toGpx(trip) else toCsv(trip))

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${trip.title} (${ext.uppercase(Locale.US)})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export ${trip.title}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeXml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun escapeCsv(raw: String): String =
        if (raw.any { it == ',' || it == '"' || it == '\n' }) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
}
