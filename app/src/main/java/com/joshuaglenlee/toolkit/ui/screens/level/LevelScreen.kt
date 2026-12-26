package com.joshuaglenlee.toolkit.ui.screens.level

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExposureZero
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.SensorUnavailableCard
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.tan

@Composable
fun LevelScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var rawXDeg by remember { mutableFloatStateOf(0f) }
    var rawYDeg by remember { mutableFloatStateOf(0f) }
    var zeroXDeg by remember { mutableFloatStateOf(0f) }
    var zeroYDeg by remember { mutableFloatStateOf(0f) }
    var isFrozen by remember { mutableStateOf(false) }
    var sensorAvailable by remember { mutableStateOf(true) }
    var hasSensorSample by remember { mutableStateOf(false) }
    var wasLevelLocked by remember { mutableStateOf(false) }

    DisposableEffect(isFrozen) {
        if (isFrozen) {
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            if (sensor == null) {
                sensorAvailable = false
                onDispose {}
            } else {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        val az = event.values[2]
                        val horizontal = Math.toDegrees(atan2(ax.toDouble(), hypot(ay.toDouble(), az.toDouble()))).toFloat()
                        val vertical = Math.toDegrees(atan2(ay.toDouble(), hypot(ax.toDouble(), az.toDouble()))).toFloat()
                        val nextX = rawXDeg * 0.8f + horizontal * 0.2f
                        val nextY = rawYDeg * 0.8f + vertical * 0.2f
                        if (!hasSensorSample) hasSensorSample = true
                        if (abs(nextX - rawXDeg) >= 0.02f) rawXDeg = nextX
                        if (abs(nextY - rawYDeg) >= 0.02f) rawYDeg = nextY
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                onDispose { sensorManager.unregisterListener(listener) }
            }
        }
    }

    val xAngle = rawXDeg - zeroXDeg
    val yAngle = rawYDeg - zeroYDeg
    val totalTilt = hypot(xAngle, yAngle)
    val isLevel = abs(xAngle) <= 0.6f && abs(yAngle) <= 0.6f

    LaunchedEffect(hasSensorSample, isLevel) {
        if (!hasSensorSample) return@LaunchedEffect
        if (isLevel && !wasLevelLocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasLevelLocked = isLevel
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val activeBubbleColor = if (isLevel) tertiaryColor else secondaryColor
    val outlineColor = MaterialTheme.colorScheme.outline

    ToolInstrumentScaffold(
        title = "Level",
        subtitle = "SIMULTANEOUS 2-AXIS SPIRIT & PLUMB",
        onNavigateBack = onNavigateBack
    ) {
        if (!sensorAvailable) {
            SensorUnavailableCard(
                sensorName = "Gravity / Accelerometer",
                explanation = "No accelerometer or gravity sensor was found on this device."
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(
                    label = "Horizontal (X)",
                    value = String.format(Locale.US, "%+.1f°", xAngle),
                    unit = formatSlopePercent(xAngle),
                    accent = if (abs(xAngle) <= 0.6f) tertiaryColor else primaryColor,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Vertical (Y)",
                    value = String.format(Locale.US, "%+.1f°", yAngle),
                    unit = formatSlopePercent(yAngle),
                    accent = if (abs(yAngle) <= 0.6f) tertiaryColor else secondaryColor,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Status",
                    value = if (isLevel) "LEVEL" else String.format(Locale.US, "%.1f°", totalTilt),
                    unit = if (isLevel) "±0.5°" else "tilt",
                    accent = if (isLevel) tertiaryColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("level_horizontal_vial")
                    ) {
                        val h = size.height
                        val w = size.width
                        drawRoundRect(
                            color = outlineColor.copy(alpha = 0.25f),
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )
                        drawRoundRect(
                            color = if (abs(xAngle) <= 0.6f) tertiaryColor else outlineColor,
                            cornerRadius = CornerRadius(h / 2f, h / 2f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        val normX = (xAngle / 45f).coerceIn(-1f, 1f)
                        val bubbleX = w / 2f - normX * (w / 2f - h / 2f)
                        drawCircle(
                            color = if (abs(xAngle) <= 0.6f) tertiaryColor else primaryColor,
                            radius = h * 0.36f,
                            center = Offset(bubbleX, h / 2f)
                        )
                        drawLine(outlineColor, Offset(w / 2f - 16.dp.toPx(), 0f), Offset(w / 2f - 16.dp.toPx(), h), strokeWidth = 1.5.dp.toPx())
                        drawLine(outlineColor, Offset(w / 2f + 16.dp.toPx(), 0f), Offset(w / 2f + 16.dp.toPx(), h), strokeWidth = 1.5.dp.toPx())
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                    .testTag("level_bullseye_canvas")
                            ) {
                                val r = minOf(size.width, size.height) * 0.46f
                                val c = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(color = outlineColor.copy(alpha = 0.16f), radius = r, center = c)
                                drawCircle(color = activeBubbleColor, radius = r, center = c, style = Stroke(2.5.dp.toPx()))
                                drawCircle(color = outlineColor.copy(alpha = 0.4f), radius = r * 0.66f, center = c, style = Stroke(1.dp.toPx()))
                                drawCircle(color = outlineColor.copy(alpha = 0.55f), radius = r * 0.25f, center = c, style = Stroke(1.5.dp.toPx()))
                                drawLine(outlineColor.copy(alpha = 0.4f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
                                drawLine(outlineColor.copy(alpha = 0.4f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())

                                val maxTravel = r * 0.78f
                                val dx = -(xAngle / 45f).coerceIn(-1f, 1f) * maxTravel
                                val dy = (yAngle / 45f).coerceIn(-1f, 1f) * maxTravel
                                val mag = hypot(dx, dy)
                                val clampedOffset = if (mag > maxTravel) {
                                    Offset(dx / mag * maxTravel, dy / mag * maxTravel)
                                } else {
                                    Offset(dx, dy)
                                }
                                drawCircle(
                                    color = activeBubbleColor.copy(alpha = 0.85f),
                                    radius = r * 0.18f,
                                    center = c + clampedOffset
                                )
                            }
                        }

                        Canvas(
                            modifier = Modifier
                                .width(42.dp)
                                .fillMaxHeight()
                                .testTag("level_vertical_vial")
                        ) {
                            val w = size.width
                            val h = size.height
                            drawRoundRect(
                                color = outlineColor.copy(alpha = 0.25f),
                                cornerRadius = CornerRadius(w / 2f, w / 2f)
                            )
                            drawRoundRect(
                                color = if (abs(yAngle) <= 0.6f) tertiaryColor else outlineColor,
                                cornerRadius = CornerRadius(w / 2f, w / 2f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            val normY = (yAngle / 45f).coerceIn(-1f, 1f)
                            val bubbleY = h / 2f + normY * (h / 2f - w / 2f)
                            drawCircle(
                                color = if (abs(yAngle) <= 0.6f) tertiaryColor else secondaryColor,
                                radius = w * 0.36f,
                                center = Offset(w / 2f, bubbleY)
                            )
                            drawLine(outlineColor, Offset(0f, h / 2f - 16.dp.toPx()), Offset(w, h / 2f - 16.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                            drawLine(outlineColor, Offset(0f, h / 2f + 16.dp.toPx()), Offset(w, h / 2f + 16.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                zeroXDeg = rawXDeg
                                zeroYDeg = rawYDeg
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("level_tare_button")
                        ) {
                            Icon(Icons.Filled.ExposureZero, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Zero")
                        }
                        OutlinedButton(
                            onClick = {
                                zeroXDeg = 0f
                                zeroYDeg = 0f
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Factory 0°")
                        }
                        Button(
                            onClick = { isFrozen = !isFrozen },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("level_hold_button")
                        ) {
                            Icon(if (isFrozen) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFrozen) "Live" else "Hold")
                        }
                    }
                }
            }
        }
    }
}

private fun formatSlopePercent(angleDeg: Float): String {
    val absAngle = abs(angleDeg)
    if (absAngle >= 84.3f) return ">999%"
    val pct = abs(tan(Math.toRadians(absAngle.toDouble())) * 100.0)
    return String.format(Locale.US, "%.0f%%", pct)
}
