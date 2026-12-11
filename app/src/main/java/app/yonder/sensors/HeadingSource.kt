package app.yonder.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2

/** One heading reading: magnetic, degrees clockwise from north, with the sensor's own accuracy estimate. */
data class HeadingSample(val magneticDeg: Double, val accuracyDeg: Double?)

/**
 * Heading from the fused rotation vector at SENSOR_DELAY_GAME.
 *
 * forward = deviceY − deviceZ (the top edge, plus out of the back), so it works with the phone flat *and* upright:
 * `heading = atan2(R[1] − R[2], R[4] − R[5])` with R mapping device → world (X east, Y north, Z up).
 */
class HeadingSource(private val context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: sensors?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)

    val available: Boolean get() = sensor != null

    fun samples(): Flow<HeadingSample> = callbackFlow {
        val s = sensor
        if (sensors == null || s == null) {
            close()
            return@callbackFlow
        }
        val r = FloatArray(9)
        val remapped = FloatArray(9)
        var statusAccuracy: Double? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(r, event.values)
                val m = remapForDisplay(r, remapped)
                val heading = Math.toDegrees(atan2((m[1] - m[2]).toDouble(), (m[4] - m[5]).toDouble()))
                // values[4]: estimated heading accuracy in radians, −1 when unavailable.
                val acc = if (event.values.size > 4 && event.values[4] >= 0f) Math.toDegrees(event.values[4].toDouble()) else statusAccuracy
                trySend(HeadingSample((heading + 360.0) % 360.0, acc))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                // Fallback for devices without values[4]: treat "low" and "unreliable" as needing calibration.
                statusAccuracy = when (accuracy) {
                    SensorManager.SENSOR_STATUS_UNRELIABLE, SensorManager.SENSOR_STATUS_ACCURACY_LOW -> 45.0
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> 20.0
                    else -> 5.0
                }
            }
        }
        sensors.registerListener(listener, s, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { sensors.unregisterListener(listener) }
    }

    /** Screen-up, not device-up, is "forward" when the display is rotated (tablets ignore the portrait lock). */
    @Suppress("DEPRECATION")
    private fun remapForDisplay(r: FloatArray, out: FloatArray): FloatArray {
        val rotation = runCatching { context.display.rotation }.getOrNull() ?: Surface.ROTATION_0
        val (x, y) = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> return r
        }
        SensorManager.remapCoordinateSystem(r, x, y, out)
        return out
    }
}
