package com.joshuaglenlee.toolkit.ui.screens.magdetector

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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExposureZero
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.SensorUnavailableCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun MagDetectorScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var bx by remember { mutableFloatStateOf(0f) }
    var by by remember { mutableFloatStateOf(0f) }
    var bz by remember { mutableFloatStateOf(0f) }
    var baselineUt by remember { mutableFloatStateOf(0f) }
    var thresholdDeltaUt by remember { mutableFloatStateOf(35f) }
    var sensorAvailable by remember { mutableStateOf(true) }

    val historyBuf = remember { ArrayDeque<Float>(60).apply { repeat(60) { addLast(45f) } } }
    var historySnapshot by remember { mutableStateOf(historyBuf.toList()) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (mag == null) {
            sensorAvailable = false
            onDispose {}
        } else {
            var lastUiMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    bx = event.values[0]
                    by = event.values[1]
                    bz = event.values[2]
                    val total = sqrt(bx * bx + by * by + bz * bz)
                    historyBuf.removeFirst()
                    historyBuf.addLast(total)
                    val now = System.currentTimeMillis()
                    if (now - lastUiMs >= 60L) {
                        lastUiMs = now
                        historySnapshot = historyBuf.toList()
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    val totalUt = sqrt(bx * bx + by * by + bz * bz)
    val effectiveBaseline = if (baselineUt > 0f) baselineUt else 45f
    val deltaUt = abs(totalUt - effectiveBaseline)
    val metalDetected = deltaUt >= thresholdDeltaUt

    LaunchedEffect(metalDetected) {
        if (metalDetected) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val errorColor = MaterialTheme.colorScheme.error
    val gaugeColor = when {
        metalDetected -> errorColor
        deltaUt > thresholdDeltaUt * 0.6f -> secondaryColor
        else -> primaryColor
    }
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    ToolInstrumentScaffold(
        title = "Mag Detector",
        subtitle = "MAGNETIC FLUX (µT) & METAL PROXIMITY",
        onNavigateBack = onNavigateBack
    ) {
        if (!sensorAvailable) {
            SensorUnavailableCard(
                sensorName = "Magnetometer",
                explanation = "This device does not include a 3-axis magnetic field sensor."
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(label = "X-Flux", value = String.format(Locale.US, "%.1f", bx), modifier = Modifier.weight(1f), unit = "µT", accent = primaryColor)
                MetricStatTile(label = "Y-Flux", value = String.format(Locale.US, "%.1f", by), modifier = Modifier.weight(1f), unit = "µT", accent = secondaryColor)
                MetricStatTile(label = "Z-Flux", value = String.format(Locale.US, "%.1f", bz), modifier = Modifier.weight(1f), unit = "µT", accent = MaterialTheme.colorScheme.tertiary)
            }

            Spacer(Modifier.height(10.dp))

            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                borderColor = if (metalDetected) errorColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .testTag("mag_gauge_canvas")
                    ) {
                        val diameter = minOf(size.width * 0.72f, size.height * 1.65f)
                        val topLeft = Offset((size.width - diameter) / 2f, 12.dp.toPx())
                        val arcSize = Size(diameter, diameter)
                        val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                        val sweep = ((totalUt / 250f).coerceIn(0f, 1f)) * 180f
                        drawArc(
                            color = gaugeColor,
                            startAngle = 180f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                    }

                    Text(
                        text = String.format(Locale.US, "%.1f µT", totalUt),
                        style = MaterialTheme.typography.displayMedium,
                        color = gaugeColor
                    )
                    Text(
                        text = if (metalDetected) {
                            "FERROUS METAL / MAGNET DETECTED (Δ ${deltaUt.roundToInt()} µT)"
                        } else {
                            "Ambient Field • Δ ${String.format(Locale.US, "%.1f", deltaUt)} µT from baseline"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (metalDetected) errorColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SparklineGraph(
                        series = listOf(historySnapshot to gaugeColor),
                        minValue = 0f,
                        maxValue = maxOf(200f, (historySnapshot.maxOrNull() ?: 150f) + 20f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Alert Sensitivity Threshold: +${thresholdDeltaUt.roundToInt()} µT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = thresholdDeltaUt,
                            onValueChange = { thresholdDeltaUt = it },
                            valueRange = 10f..150f
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { baselineUt = totalUt },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mag_tare_button")
                        ) {
                            Icon(Icons.Filled.ExposureZero, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Tare Baseline")
                        }
                        OutlinedButton(
                            onClick = { baselineUt = 0f },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset (45 µT)")
                        }
                    }
                }
            }
        }
    }
}
