package lk.rupeepulse.app.core.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

internal const val SHAKE_THRESHOLD_MPS2 = 22f

internal fun isShake(
    x: Float,
    y: Float,
    z: Float,
    threshold: Float = SHAKE_THRESHOLD_MPS2,
): Boolean {
    val magnitude = sqrt(x * x + y * y + z * z)
    return magnitude >= threshold
}

class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit,
) : SensorEventListener {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var lastShakeNs = 0L

    fun start() {
        val accelerometer = sensor ?: return
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val values = event.values
        if (values.size < 3 || !isShake(values[0], values[1], values[2])) return
        if (event.timestamp - lastShakeNs < COOLDOWN_NS) return
        lastShakeNs = event.timestamp
        onShake()
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ) = Unit

    private companion object {
        const val COOLDOWN_NS = 800_000_000L
    }
}
