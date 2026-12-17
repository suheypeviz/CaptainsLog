package com.captainslog.drivetracker.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.captainslog.drivetracker.model.DriveEvent
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface TripStore {
    fun loadAllTrips(): List<TripRecord>
    fun insertTrip(trip: TripRecord): Long
    fun updateTripMeta(id: Long, title: String, category: TripCategory)
    fun deleteTrip(id: Long)
    fun deleteAllTrips()
}

class InMemoryTripStore(initial: List<TripRecord> = emptyList()) : TripStore {
    private val items = ArrayList<TripRecord>(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

    @Synchronized
    override fun loadAllTrips(): List<TripRecord> =
        items.sortedByDescending { it.startTimeMs }

    @Synchronized
    override fun insertTrip(trip: TripRecord): Long {
        val assignedId = if (trip.id > 0L) trip.id else nextId++
        items.removeAll { it.id == assignedId }
        items.add(trip.copy(id = assignedId))
        return assignedId
    }

    @Synchronized
    override fun updateTripMeta(id: Long, title: String, category: TripCategory) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            items[index] = items[index].copy(title = title, category = category)
        }
    }

    @Synchronized
    override fun deleteTrip(id: Long) {
        items.removeAll { it.id == id }
    }

    @Synchronized
    override fun deleteAllTrips() {
        items.clear()
    }
}

class TripDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION),
    TripStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_TRIPS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                start_time_ms INTEGER NOT NULL,
                end_time_ms INTEGER NOT NULL,
                distance_km REAL NOT NULL,
                active_drive_ms INTEGER NOT NULL,
                traffic_stopped_ms INTEGER NOT NULL,
                paused_ms INTEGER NOT NULL,
                moving_avg_kmh REAL NOT NULL,
                overall_avg_kmh REAL NOT NULL,
                max_speed_kmh REAL NOT NULL,
                min_moving_kmh REAL,
                traffic_stop_count INTEGER NOT NULL,
                hard_brake_count INTEGER NOT NULL,
                rapid_accel_count INTEGER NOT NULL,
                overspeed_ms INTEGER NOT NULL,
                smoothness_score INTEGER NOT NULL,
                est_fuel_liters REAL NOT NULL,
                idle_fuel_liters REAL NOT NULL,
                is_simulated INTEGER NOT NULL DEFAULT 0,
                route_points_json TEXT NOT NULL,
                events_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_trips_start_time ON $TABLE_TRIPS(start_time_ms DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TRIPS")
        onCreate(db)
    }

    override fun loadAllTrips(): List<TripRecord> {
        val result = ArrayList<TripRecord>()
        readableDatabase.query(
            TABLE_TRIPS,
            null,
            null,
            null,
            null,
            null,
            "start_time_ms DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toTripRecord())
            }
        }
        return result
    }

    override fun insertTrip(trip: TripRecord): Long {
        val values = ContentValues().apply {
            put("title", trip.title)
            put("category", trip.category.name)
            put("start_time_ms", trip.startTimeMs)
            put("end_time_ms", trip.endTimeMs)
            put("distance_km", trip.distanceKm)
            put("active_drive_ms", trip.activeDriveDurationMs)
            put("traffic_stopped_ms", trip.trafficStoppedDurationMs)
            put("paused_ms", trip.pausedDurationMs)
            put("moving_avg_kmh", trip.movingAvgSpeedKmh)
            put("overall_avg_kmh", trip.overallAvgSpeedKmh)
            put("max_speed_kmh", trip.maxSpeedKmh)
            if (trip.minMovingSpeedKmh != null) {
                put("min_moving_kmh", trip.minMovingSpeedKmh)
            } else {
                putNull("min_moving_kmh")
            }
            put("traffic_stop_count", trip.trafficStopCount)
            put("hard_brake_count", trip.hardBrakeCount)
            put("rapid_accel_count", trip.rapidAccelCount)
            put("overspeed_ms", trip.overspeedDurationMs)
            put("smoothness_score", trip.smoothnessScore)
            put("est_fuel_liters", trip.estimatedFuelLiters)
            put("idle_fuel_liters", trip.trafficIdleFuelLiters)
            put("is_simulated", if (trip.isSimulated) 1 else 0)
            put("route_points_json", json.encodeToString(trip.routePoints))
            put("events_json", json.encodeToString(trip.events))
        }
        return writableDatabase.insertOrThrow(TABLE_TRIPS, null, values)
    }

    override fun updateTripMeta(id: Long, title: String, category: TripCategory) {
        val values = ContentValues().apply {
            put("title", title)
            put("category", category.name)
        }
        writableDatabase.update(TABLE_TRIPS, values, "id = ?", arrayOf(id.toString()))
    }

    override fun deleteTrip(id: Long) {
        writableDatabase.delete(TABLE_TRIPS, "id = ?", arrayOf(id.toString()))
    }

    override fun deleteAllTrips() {
        writableDatabase.delete(TABLE_TRIPS, null, null)
    }

    private fun Cursor.toTripRecord(): TripRecord {
        val minSpeedIdx = getColumnIndexOrThrow("min_moving_kmh")
        val minSpeed = if (isNull(minSpeedIdx)) null else getDouble(minSpeedIdx)
        val categoryRaw = getString(getColumnIndexOrThrow("category"))
        val category = runCatching { TripCategory.valueOf(categoryRaw) }
            .getOrDefault(TripCategory.COMMUTE)
        val pointsRaw = getString(getColumnIndexOrThrow("route_points_json"))
        val eventsRaw = getString(getColumnIndexOrThrow("events_json"))

        val points = runCatching { json.decodeFromString<List<RoutePoint>>(pointsRaw) }
            .getOrDefault(emptyList())
        val events = runCatching { json.decodeFromString<List<DriveEvent>>(eventsRaw) }
            .getOrDefault(emptyList())

        return TripRecord(
            id = getLong(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            category = category,
            startTimeMs = getLong(getColumnIndexOrThrow("start_time_ms")),
            endTimeMs = getLong(getColumnIndexOrThrow("end_time_ms")),
            distanceKm = getDouble(getColumnIndexOrThrow("distance_km")),
            activeDriveDurationMs = getLong(getColumnIndexOrThrow("active_drive_ms")),
            trafficStoppedDurationMs = getLong(getColumnIndexOrThrow("traffic_stopped_ms")),
            pausedDurationMs = getLong(getColumnIndexOrThrow("paused_ms")),
            movingAvgSpeedKmh = getDouble(getColumnIndexOrThrow("moving_avg_kmh")),
            overallAvgSpeedKmh = getDouble(getColumnIndexOrThrow("overall_avg_kmh")),
            maxSpeedKmh = getDouble(getColumnIndexOrThrow("max_speed_kmh")),
            minMovingSpeedKmh = minSpeed,
            trafficStopCount = getInt(getColumnIndexOrThrow("traffic_stop_count")),
            hardBrakeCount = getInt(getColumnIndexOrThrow("hard_brake_count")),
            rapidAccelCount = getInt(getColumnIndexOrThrow("rapid_accel_count")),
            overspeedDurationMs = getLong(getColumnIndexOrThrow("overspeed_ms")),
            smoothnessScore = getInt(getColumnIndexOrThrow("smoothness_score")),
            estimatedFuelLiters = getDouble(getColumnIndexOrThrow("est_fuel_liters")),
            trafficIdleFuelLiters = getDouble(getColumnIndexOrThrow("idle_fuel_liters")),
            isSimulated = getInt(getColumnIndexOrThrow("is_simulated")) == 1,
            routePoints = points,
            events = events,
        )
    }

    companion object {
        private const val DATABASE_NAME = "captains_log.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_TRIPS = "trips"
    }
}
