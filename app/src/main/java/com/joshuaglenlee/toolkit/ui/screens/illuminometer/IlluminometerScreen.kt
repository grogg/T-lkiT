package com.joshuaglenlee.toolkit.ui.screens.illuminometer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.SensorUnavailableCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min

@Composable
fun IlluminometerScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var lux by remember { mutableFloatStateOf(0f) }
    var minLux by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var maxLux by remember { mutableFloatStateOf(0f) }
    var sumLux by remember { mutableFloatStateOf(0f) }
    var count by remember { mutableIntStateOf(0) }
    var sensorAvailable by remember { mutableStateOf(true) }

    val historyBuf = remember { ArrayDeque<Float>(60) }
    var history by remember { mutableStateOf<List<Float>>(emptyList()) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensor == null) {
            sensorAvailable = false
            onDispose {}
        } else {
            var lastUiUpdateMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val v = event.values[0].coerceAtLeast(0f)
                    lux = v
                    minLux = min(minLux, v)
                    maxLux = max(maxLux, v)
                    sumLux += v
                    count += 1
                    if (historyBuf.size >= 60) historyBuf.removeFirst()
                    historyBuf.addLast(v)
                    val now = System.currentTimeMillis()
                    if (now - lastUiUpdateMs >= 80L) {
                        lastUiUpdateMs = now
                        history = historyBuf.toList()
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    val footCandles = lux * 0.092903f
    val ev100 = if (lux > 0.1f) log2(lux / 2.5f) else 0f
    val avgLux = if (count > 0) sumLux / count else 0f

    val envLabel = when {
        lux < 5f -> "Pitch Dark / Moonlight"
        lux < 50f -> "Dim Indoor / Corridor"
        lux < 250f -> "Living Room / Cozy Lighting"
        lux < 600f -> "Office / Reading Desk"
        lux < 2000f -> "Bright Studio / Overcast"
        lux < 15000f -> "Outdoor Shade / Daylight"
        else -> "Direct Sunlight"
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    ToolInstrumentScaffold(
        title = "Illuminometer",
        subtitle = "AMBIENT LIGHT • LUX & FOOT-CANDLES",
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(onClick = {
                minLux = Float.MAX_VALUE
                maxLux = 0f
                sumLux = 0f
                count = 0
                historyBuf.clear()
                history = emptyList()
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reset light stats")
            }
        }
    ) {
        if (!sensorAvailable) {
            SensorUnavailableCard(
                sensorName = "Ambient Light Sensor",
                explanation = "This device does not expose a hardware ambient light sensor (TYPE_LIGHT)."
            )
        } else {
            InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(135.dp)
                            .testTag("illuminometer_gauge_canvas")
                    ) {
                        val diameter = minOf(size.width * 0.68f, size.height * 1.6f)
                        val topLeft = Offset((size.width - diameter) / 2f, 10.dp.toPx())
                        val arcSize = Size(diameter, diameter)
                        drawArc(
                            color = trackColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Logarithmic lux scale 1 .. 100,000 lx
                        val logFrac = (log10(lux.coerceAtLeast(1f)) / 5f).coerceIn(0f, 1f)
                        drawArc(
                            color = secondaryColor,
                            startAngle = 180f,
                            sweepAngle = logFrac * 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.0f lx", lux),
                        style = MaterialTheme.typography.displayMedium,
                        color = secondaryColor
                    )
                    Text(
                        text = envLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(
                    label = "Foot-Candles",
                    value = String.format(Locale.US, "%.1f", footCandles),
                    modifier = Modifier.weight(1f),
                    unit = "fc",
                    accent = primaryColor
                )
                MetricStatTile(
                    label = "Exposure",
                    value = String.format(Locale.US, "%.1f", ev100),
                    modifier = Modifier.weight(1f),
                    unit = "EV100",
                    accent = secondaryColor
                )
                MetricStatTile(
                    label = "Peak Lux",
                    value = String.format(Locale.US, "%.0f", maxLux),
                    modifier = Modifier.weight(1f),
                    unit = "lx",
                    accent = MaterialTheme.colorScheme.tertiary
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(
                    label = "Min",
                    value = if (minLux < Float.MAX_VALUE) String.format(Locale.US, "%.0f", minLux) else "—",
                    modifier = Modifier.weight(1f),
                    unit = "lx",
                    accent = primaryColor
                )
                MetricStatTile(
                    label = "Average",
                    value = String.format(Locale.US, "%.0f", avgLux),
                    modifier = Modifier.weight(1f),
                    unit = "lx",
                    accent = secondaryColor
                )
            }

            Spacer(Modifier.height(8.dp))

            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ILLUMINANCE HISTORY (LUX)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    SparklineGraph(
                        series = listOf(history to secondaryColor),
                        minValue = 0f,
                        maxValue = maxOf(100f, (history.maxOrNull() ?: 100f) * 1.15f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}
