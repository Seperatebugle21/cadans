package app.cadans.android.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

/** How far the phone is from lying flat, in radians, and the direction on the screen in which it leans. */
data class Lean(val tilt: Double, val way: Double)

/** Follows how the phone is held. Null on a phone that cannot tell. */
@Composable
fun rememberLean(): State<Lean?> {
    val context = LocalContext.current
    val view = LocalView.current
    val lean = remember { mutableStateOf<Lean?>(null) }
    DisposableEffect(context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var calm: FloatArray? = null

            override fun onSensorChanged(event: SensorEvent) {
                val now = calm?.also { old -> old.indices.forEach { old[it] += (event.values[it] - old[it]) * 0.3f } } ?: event.values.copyOf(3).also { calm = it }
                lean.value = leanOf(now[0].toDouble(), now[1].toDouble(), now[2].toDouble(), view.display?.rotation ?: Surface.ROTATION_0)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) sensors?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors?.unregisterListener(listener) }
    }
    return lean
}

/** [x], [y] and [z] point up, seen from a phone that stands in front of somebody, where the screen looks along z. */
internal fun leanOf(x: Double, y: Double, z: Double, rotation: Int): Lean? {
    val length = sqrt(x * x + y * y + z * z)
    if (length < 1) return null
    val (across, down) = when (rotation) {
        Surface.ROTATION_90 -> -y to -x
        Surface.ROTATION_180 -> -x to y
        Surface.ROTATION_270 -> y to x
        else -> x to -y
    }
    // Whether the screen looks up or, above a bed, down makes no difference.
    return Lean(acos((kotlin.math.abs(z) / length).coerceIn(0.0, 1.0)), atan2(down, across))
}
