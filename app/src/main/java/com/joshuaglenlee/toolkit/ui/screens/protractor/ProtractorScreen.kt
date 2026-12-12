package com.joshuaglenlee.toolkit.ui.screens.protractor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ExposureZero
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.joshuaglenlee.toolkit.R
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.PermissionRequestCard
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ProtractorMode(val label: String) {
    SEMI("180°"),
    FULL("360°"),
    TILT("Slope"),
    CAMERA("Camera")
}

@Composable
fun ProtractorScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mode by remember { mutableStateOf(ProtractorMode.SEMI) }
    var snapFiveDeg by remember { mutableStateOf(false) }

    var ray1Deg by remember { mutableFloatStateOf(30f) }
    var ray2Deg by remember { mutableFloatStateOf(135f) }

    var rawTiltDeg by remember { mutableFloatStateOf(0f) }
    var tiltOffsetDeg by remember { mutableFloatStateOf(0f) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    DisposableEffect(mode) {
        if (mode != ProtractorMode.TILT) {
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val angle = Math.toDegrees(atan2(event.values[0].toDouble(), event.values[1].toDouble())).toFloat()
                    rawTiltDeg = rawTiltDeg * 0.8f + angle * 0.2f
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            if (accel != null) {
                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    val diffDeg = when (mode) {
        ProtractorMode.TILT -> {
            var d = rawTiltDeg - tiltOffsetDeg
            while (d > 180f) d -= 360f
            while (d < -180f) d += 360f
            abs(d)
        }
        ProtractorMode.SEMI -> abs(ray2Deg - ray1Deg)
        else -> {
            val d = abs(ray2Deg - ray1Deg) % 360f
            if (d > 180f) 360f - d else d
        }
    }
    val supplementaryDeg = (180f - diffDeg).coerceAtLeast(0f)
    val rad = Math.toRadians(diffDeg.toDouble())

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val tickColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()
    val degreeLabelStyle = remember(tickColor) { TextStyle(color = tickColor, fontSize = 10.sp) }

    ToolInstrumentScaffold(
        title = "Protractor",
        subtitle = "${mode.label} PRECISION ANGLE",
        onNavigateBack = onNavigateBack,
        actions = {
            if (mode != ProtractorMode.TILT) {
                IconButton(onClick = { snapFiveDeg = !snapFiveDeg }) {
                    Icon(
                        imageVector = Icons.Filled.GridOn,
                        contentDescription = "Toggle 5 degree snap",
                        tint = if (snapFiveDeg) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProtractorMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricStatTile("Angle", String.format(Locale.US, "%.1f°", diffDeg), "", primaryColor, Modifier.weight(1f))
            MetricStatTile("Complement", String.format(Locale.US, "%.1f°", supplementaryDeg), "", secondaryColor, Modifier.weight(1f))
            MetricStatTile("Radians", String.format(Locale.US, "%.3f", rad), "rad", tertiaryColor, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))

        if (mode == ProtractorMode.CAMERA && !hasCameraPermission) {
            PermissionRequestCard(
                icon = Icons.Filled.CameraAlt,
                title = "Camera Sight Permission",
                description = stringResource(R.string.permission_camera_rationale),
                onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
            )
        } else {
            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.small)
                ) {
                    if (mode == ProtractorMode.CAMERA && hasCameraPermission) {
                        ProtractorCameraPreview(
                            lifecycleOwner = lifecycleOwner,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("protractor_canvas")
                            .pointerInput(mode, snapFiveDeg) {
                                if (mode == ProtractorMode.TILT) return@pointerInput
                                var activeRay = 1
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val cx = size.width / 2f
                                        val cy = if (mode == ProtractorMode.SEMI) size.height * 0.72f else size.height / 2f
                                        val touchAngle = pointerAngleDeg(start.x, start.y, cx, cy, mode == ProtractorMode.SEMI)
                                        activeRay = if (abs(touchAngle - ray1Deg) <= abs(touchAngle - ray2Deg)) 1 else 2
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val cx = size.width / 2f
                                        val cy = if (mode == ProtractorMode.SEMI) size.height * 0.72f else size.height / 2f
                                        var angle = pointerAngleDeg(change.position.x, change.position.y, cx, cy, mode == ProtractorMode.SEMI)
                                        if (snapFiveDeg) angle = (angle / 5f).roundToInt() * 5f
                                        if (activeRay == 1) ray1Deg = angle else ray2Deg = angle
                                    }
                                )
                            }
                    ) {
                        val isSemi = mode == ProtractorMode.SEMI
                        val center = Offset(size.width / 2f, if (isSemi) size.height * 0.72f else size.height / 2f)
                        val radius = if (isSemi) {
                            minOf(size.width * 0.44f, size.height * 0.62f)
                        } else {
                            minOf(size.width, size.height) * 0.42f
                        }

                        if (isSemi) {
                            drawArc(
                                color = primaryColor.copy(alpha = 0.25f),
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = true,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(2.dp.toPx())
                            )
                        } else {
                            drawCircle(color = primaryColor.copy(alpha = 0.14f), radius = radius, center = center)
                            drawCircle(color = primaryColor, radius = radius, center = center, style = Stroke(2.dp.toPx()))
                        }

                        val maxDeg = if (isSemi) 180 else 359
                        val majorTick = 18.dp.toPx()
                        val medTick = 12.dp.toPx()
                        val minorTick = 6.dp.toPx()
                        val labelRadius = radius - 30.dp.toPx()
                        val majorStroke = 2.dp.toPx()
                        val minorStroke = 1.dp.toPx()
                        val minorTickColor = tickColor.copy(alpha = 0.55f)

                        for (deg in 0..maxDeg step 5) {
                            val isMajor = deg % 30 == 0
                            val radAngle = Math.toRadians(deg.toDouble())
                            val cosA = cos(radAngle).toFloat()
                            val sinA = sin(radAngle).toFloat()
                            val inner = radius - when {
                                isMajor -> majorTick
                                deg % 10 == 0 -> medTick
                                else -> minorTick
                            }
                            drawLine(
                                color = if (isMajor) primaryColor else minorTickColor,
                                start = Offset(center.x + inner * cosA, center.y - inner * sinA),
                                end = Offset(center.x + radius * cosA, center.y - radius * sinA),
                                strokeWidth = if (isMajor) majorStroke else minorStroke
                            )
                            if (isMajor) {
                                drawText(
                                    textMeasurer = textMeasurer,
                                    text = "$deg°",
                                    topLeft = Offset(
                                        center.x + labelRadius * cosA - 10.dp.toPx(),
                                        center.y - labelRadius * sinA - 7.dp.toPx()
                                    ),
                                    style = degreeLabelStyle
                                )
                            }
                        }

                        if (mode == ProtractorMode.TILT) {
                            val tiltRad = Math.toRadians((90f - (rawTiltDeg - tiltOffsetDeg)).toDouble())
                            val dx = (radius * 0.9f * cos(tiltRad)).toFloat()
                            val dy = (radius * 0.9f * sin(tiltRad)).toFloat()
                            drawLine(Color.Gray, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.5.dp.toPx())
                            drawLine(secondaryColor, Offset(center.x + dx, center.y - dy), Offset(center.x - dx, center.y + dy), 4.dp.toPx())
                        } else {
                            val r1 = Math.toRadians(ray1Deg.toDouble())
                            val end1 = Offset(center.x + (radius * 1.04f * cos(r1)).toFloat(), center.y - (radius * 1.04f * sin(r1)).toFloat())
                            drawLine(primaryColor, center, end1, strokeWidth = 3.dp.toPx())
                            drawCircle(primaryColor, radius = 10.dp.toPx(), center = end1)

                            val r2 = Math.toRadians(ray2Deg.toDouble())
                            val end2 = Offset(center.x + (radius * 1.04f * cos(r2)).toFloat(), center.y - (radius * 1.04f * sin(r2)).toFloat())
                            drawLine(secondaryColor, center, end2, strokeWidth = 3.dp.toPx())
                            drawCircle(secondaryColor, radius = 10.dp.toPx(), center = end2)
                        }
                        drawCircle(primaryColor, radius = 5.dp.toPx(), center = center)
                    }

                    if (mode == ProtractorMode.TILT) {
                        OutlinedButton(
                            onClick = { tiltOffsetDeg = rawTiltDeg },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        ) {
                            Icon(Icons.Filled.ExposureZero, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Zero Reference")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtractorCameraPreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        var boundProvider: ProcessCameraProvider? = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = providerFuture.get()
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            } catch (_: Exception) {
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private fun pointerAngleDeg(x: Float, y: Float, cx: Float, cy: Float, clampSemi: Boolean): Float {
    var deg = Math.toDegrees(atan2((cy - y).toDouble(), (x - cx).toDouble())).toFloat()
    if (clampSemi) {
        if (deg < -90f) deg = 180f else if (deg < 0f) deg = 0f
        return deg.coerceIn(0f, 180f)
    }
    if (deg < 0f) deg += 360f
    return deg
}
