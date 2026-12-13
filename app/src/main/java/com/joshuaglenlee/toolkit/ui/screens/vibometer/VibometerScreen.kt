package com.joshuaglenlee.toolkit.ui.screens.vibometer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.SensorUnavailableCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale
import kotlin.math.max
import kotlin.math.sqrt

@Composable
fun VibometerScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    var vx by remember { mutableFloatStateOf(0f) }
    var vy by remember { mutableFloatStateOf(0f) }
    var vz by remember { mutableFloatStateOf(0f) }
    var peakMag by remember { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var sensorAvailable by remember { mutableStateOf(true) }

    val xBuf = remember { ArrayDeque<Float>(80).apply { repeat(80) { addLast(0f) } } }
    val yBuf = remember { ArrayDeque<Float>(80).apply { repeat(80) { addLast(0f) } } }
    val zBuf = remember { ArrayDeque<Float>(80).apply { repeat(80) { addLast(0f) } } }
    var waveX by remember { mutableStateOf(xBuf.toList()) }
    var waveY by remember { mutableStateOf(yBuf.toList()) }
    var waveZ by remember { mutableStateOf(zBuf.toList()) }

    DisposableEffect(isPaused) {
        if (isPaused) {
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val linearAccel = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            val fallbackAccel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val activeSensor = linearAccel ?: fallbackAccel

            if (activeSensor == null) {
                sensorAvailable = false
                onDispose {}
            } else {
                val gravity = floatArrayOf(0f, 0f, 0f)
                var lastUiUpdateMs = 0L
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val x: Float
                        val y: Float
                        val z: Float
                        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
                            x = event.values[0]
                            y = event.values[1]
                            z = event.values[2]
                        } else {
                            val alpha = 0.8f
                            gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                            gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                            gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                            x = event.values[0] - gravity[0]
                            y = event.values[1] - gravity[1]
                            z = event.values[2] - gravity[2]
                        }
                        vx = x
                        vy = y
                        vz = z
                        val mag = sqrt(x * x + y * y + z * z)
                        peakMag = max(peakMag, mag)

                        xBuf.removeFirst(); xBuf.addLast(x)
                        yBuf.removeFirst(); yBuf.addLast(y)
                        zBuf.removeFirst(); zBuf.addLast(z)

                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdateMs >= 45L) {
                            lastUiUpdateMs = now
                            waveX = xBuf.toList()
                            waveY = yBuf.toList()
                            waveZ = zBuf.toList()
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorManager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_GAME)
                onDispose { sensorManager.unregisterListener(listener) }
            }
        }
    }

    val currentMag = sqrt(vx * vx + vy * vy + vz * vz)
    val mmiLabel = when {
        currentMag < 0.05f -> "I • Instrumental"
        currentMag < 0.25f -> "II • Weak"
        currentMag < 0.7f -> "III • Slight"
        currentMag < 1.5f -> "IV • Light"
        currentMag < 3.0f -> "V • Moderate"
        currentMag < 6.0f -> "VI • Strong"
        else -> "VII+ • Very Strong"
    }

    ToolInstrumentScaffold(
        title = "Vibometer",
        subtitle = "X / Y / Z SEISMOGRAPH • m/s²",
        onNavigateBack = onNavigateBack
    ) {
        if (!sensorAvailable) {
            SensorUnavailableCard(
                sensorName = "Linear Accelerometer",
                explanation = "This device does not expose a linear acceleration or accelerometer sensor."
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(label = "X-Axis", value = String.format(Locale.US, "%+.2f", vx), modifier = Modifier.weight(1f), unit = "m/s²", accent = MaterialTheme.colorScheme.primary)
                MetricStatTile(label = "Y-Axis", value = String.format(Locale.US, "%+.2f", vy), modifier = Modifier.weight(1f), unit = "m/s²", accent = MaterialTheme.colorScheme.secondary)
                MetricStatTile(label = "Z-Axis", value = String.format(Locale.US, "%+.2f", vz), modifier = Modifier.weight(1f), unit = "m/s²", accent = MaterialTheme.colorScheme.tertiary)
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(label = "Magnitude", value = String.format(Locale.US, "%.2f", currentMag), modifier = Modifier.weight(1f), unit = "m/s²", accent = MaterialTheme.colorScheme.primary)
                MetricStatTile(label = "Peak", value = String.format(Locale.US, "%.2f", peakMag), modifier = Modifier.weight(1f), unit = "m/s²", accent = MaterialTheme.colorScheme.secondary)
                MetricStatTile(label = "MMI Scale", value = mmiLabel.substringBefore(" •"), modifier = Modifier.weight(1.3f), unit = mmiLabel.substringAfter("• "), accent = MaterialTheme.colorScheme.tertiary)
            }

            Spacer(Modifier.height(10.dp))

            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "3-AXIS OSCILLOSCOPE (±10 m/s²)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    SparklineGraph(
                        series = listOf(
                            waveX to MaterialTheme.colorScheme.primary,
                            waveY to MaterialTheme.colorScheme.secondary,
                            waveZ to MaterialTheme.colorScheme.tertiary
                        ),
                        minValue = -10f,
                        maxValue = 10f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("vibometer_waveform")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { peakMag = 0f },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vibometer_reset_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Peak")
                        }
                        Button(
                            onClick = { isPaused = !isPaused },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vibometer_pause_button")
                        ) {
                            Icon(if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPaused) "Resume" else "Freeze")
                        }
                    }
                }
            }
        }
    }
}
