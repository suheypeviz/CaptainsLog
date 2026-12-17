package com.captainslog.drivetracker.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.captainslog.drivetracker.model.GForcePoint
import com.captainslog.drivetracker.model.GForceSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Pure-Kotlin G-force filter, mount zero-calibrator, peak tracker, and friction-circle trail buffer.
 */
class GMeterProcessor(
    private val smoothingAlpha: Double = 0.24,
    private val deadzoneG: Double = 0.02,
    private val maxTrailPoints: Int = 36,
) {
    private var offsetLatG = 0.0
    private var offsetLonG = 0.0
    private var isCalibrated = false

    private var filteredLatG = 0.0
    private var filteredLonG = 0.0

    private var peakLeftG = 0.0
    private var peakRightG = 0.0
    private var peakAccelG = 0.0
    private var peakBrakeG = 0.0
    private var maxCombinedG = 0.0

    private var lastTrailPushLat = 0.0
    private var lastTrailPushLon = 0.0
    private val trail = ArrayDeque<GForcePoint>(maxTrailPoints)

    private var latestRawLatG = 0.0
    private var latestRawLonG = 0.0

    fun calibrateZero() {
        offsetLatG = latestRawLatG
        offsetLonG = latestRawLonG
        filteredLatG = 0.0
        filteredLonG = 0.0
        isCalibrated = true
        trail.clear()
    }

    fun resetPeaks() {
        peakLeftG = 0.0
        peakRightG = 0.0
        peakAccelG = 0.0
        peakBrakeG = 0.0
        maxCombinedG = 0.0
        trail.clear()
    }

    fun onAccelerationG(
        rawLateralG: Double,
        rawLongitudinalG: Double,
        hasHardwareSensor: Boolean = true,
    ): GForceSnapshot {
        latestRawLatG = rawLateralG
        latestRawLonG = rawLongitudinalG

        val adjLat = (rawLateralG - offsetLatG).coerceIn(-2.5, 2.5)
        val adjLon = (rawLongitudinalG - offsetLonG).coerceIn(-2.5, 2.5)

        filteredLatG += smoothingAlpha * (adjLat - filteredLatG)
        filteredLonG += smoothingAlpha * (adjLon - filteredLonG)

        val cleanLat = if (abs(filteredLatG) < deadzoneG) 0.0 else filteredLatG
        val cleanLon = if (abs(filteredLonG) < deadzoneG) 0.0 else filteredLonG
        val combined = hypot(cleanLat, cleanLon)

        if (cleanLat < 0.0) peakLeftG = max(peakLeftG, -cleanLat)
        if (cleanLat > 0.0) peakRightG = max(peakRightG, cleanLat)
        if (cleanLon > 0.0) peakAccelG = max(peakAccelG, cleanLon)
        if (cleanLon < 0.0) peakBrakeG = max(peakBrakeG, -cleanLon)
        maxCombinedG = max(maxCombinedG, combined)

        if (hypot(cleanLat - lastTrailPushLat, cleanLon - lastTrailPushLon) >= 0.025 || trail.isEmpty()) {
            if (trail.size >= maxTrailPoints) {
                trail.removeFirst()
            }
            trail.addLast(GForcePoint(cleanLat.toFloat(), cleanLon.toFloat()))
            lastTrailPushLat = cleanLat
            lastTrailPushLon = cleanLon
        }

        return snapshot(hasHardwareSensor)
    }

    fun snapshot(hasHardwareSensor: Boolean = true): GForceSnapshot {
        val cleanLat = if (abs(filteredLatG) < deadzoneG) 0.0 else filteredLatG
        val cleanLon = if (abs(filteredLonG) < deadzoneG) 0.0 else filteredLonG
        return GForceSnapshot(
            lateralG = cleanLat,
            longitudinalG = cleanLon,
            combinedG = hypot(cleanLat, cleanLon),
            peakLeftG = peakLeftG,
            peakRightG = peakRightG,
            peakAccelG = peakAccelG,
            peakBrakeG = peakBrakeG,
            maxCombinedG = maxCombinedG,
            isCalibrated = isCalibrated,
            hasHardwareSensor = hasHardwareSensor,
            trail = trail.toList(),
        )
    }
}

/**
 * Connects Android's [Sensor.TYPE_LINEAR_ACCELERATION] (with gravity-filtered
 * [Sensor.TYPE_ACCELEROMETER] fallback) to [GMeterProcessor], and accepts synthetic
 * G-forces when running simulated sessions.
 */
class GMeterSensorManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val processor = GMeterProcessor()
    private val lock = Any()

    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private var isListening = false
    private var simulationOverride = false

    private val _gForce = MutableStateFlow(
        processor.snapshot(hasHardwareSensor = linearSensor != null || rawAccelSensor != null)
    )
    val gForce: StateFlow<GForceSnapshot> = _gForce.asStateFlow()

    fun startHardwareListening() {
        simulationOverride = false
        if (isListening) return
        val target = linearSensor ?: rawAccelSensor ?: return
        val registered = runCatching {
            sensorManager?.registerListener(this, target, SensorManager.SENSOR_DELAY_GAME) ?: false
        }.getOrDefault(false)
        isListening = registered
    }

    fun stopHardwareListening() {
        if (isListening) {
            runCatching { sensorManager?.unregisterListener(this) }
            isListening = false
        }
    }

    fun setSimulationMode(enabled: Boolean) {
        simulationOverride = enabled
        if (enabled) {
            stopHardwareListening()
        }
    }

    fun feedSimulatedG(lateralG: Double, longitudinalG: Double) {
        synchronized(lock) {
            _gForce.value = processor.onAccelerationG(
                rawLateralG = lateralG,
                rawLongitudinalG = longitudinalG,
                hasHardwareSensor = linearSensor != null || rawAccelSensor != null,
            )
        }
    }

    fun calibrateMount() {
        synchronized(lock) {
            processor.calibrateZero()
            _gForce.value = processor.snapshot(
                hasHardwareSensor = linearSensor != null || rawAccelSensor != null
            )
        }
    }

    fun resetPeaks() {
        synchronized(lock) {
            processor.resetPeaks()
            _gForce.value = processor.snapshot(
                hasHardwareSensor = linearSensor != null || rawAccelSensor != null
            )
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (simulationOverride) return
        val gConst = 9.80665
        val linX: Double
        val linZ: Double

        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            // Upright dashboard mount: X is lateral left/right, Z/Y is fore/aft acceleration
            linX = event.values[0].toDouble()
            linZ = -event.values[2].toDouble()
        } else {
            val alpha = 0.86f
            gravityX = alpha * gravityX + (1f - alpha) * event.values[0]
            gravityY = alpha * gravityY + (1f - alpha) * event.values[1]
            gravityZ = alpha * gravityZ + (1f - alpha) * event.values[2]
            linX = (event.values[0] - gravityX).toDouble()
            linZ = -(event.values[2] - gravityZ).toDouble()
        }

        synchronized(lock) {
            _gForce.value = processor.onAccelerationG(
                rawLateralG = linX / gConst,
                rawLongitudinalG = linZ / gConst,
                hasHardwareSensor = true,
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
