package com.joshuaglenlee.toolkit.ui.screens.compass

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.SensorUnavailableCard
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CompassStyle(val label: String) {
    CLASSIC_BRASS("Classic Brass"),
    TACTICAL("Tactical"),
    MINIMALIST("Minimalist"),
    CYBER_NEON("Cyber Neon"),
    NAUTICAL("Nautical")
}

private data class CompassPalette(
    val bezelColor: Color,
    val centerBg: Color,
    val edgeBg: Color,
    val tickColor: Color,
    val northColor: Color,
    val southColor: Color,
    val secondaryAccent: Color
)

private val CompassPalettes = mapOf(
    CompassStyle.CLASSIC_BRASS to CompassPalette(
        bezelColor = Color(0xFFD4A853),
        centerBg = Color(0xFF2B241B),
        edgeBg = Color(0xFF14100C),
        tickColor = Color(0xFFF3DFB3),
        northColor = Color(0xFFE53935),
        southColor = Color(0xFFE0D4B8),
        secondaryAccent = Color(0xFFD4A853)
    ),
    CompassStyle.TACTICAL to CompassPalette(
        bezelColor = Color(0xFF5D7A44),
        centerBg = Color(0xFF141D11),
        edgeBg = Color(0xFF0A0F09),
        tickColor = Color(0xFF9BE564),
        northColor = Color(0xFFFF6D00),
        southColor = Color(0xFF6B8A55),
        secondaryAccent = Color(0xFF9BE564)
    ),
    CompassStyle.MINIMALIST to CompassPalette(
        bezelColor = Color(0xFF475569),
        centerBg = Color(0xFF1A222D),
        edgeBg = Color(0xFF0F151D),
        tickColor = Color(0xFFE2E8F0),
        northColor = Color(0xFFFF7033),
        southColor = Color(0xFF64748B),
        secondaryAccent = Color(0xFF38BDF8)
    ),
    CompassStyle.CYBER_NEON to CompassPalette(
        bezelColor = Color(0xFF00F0FF),
        centerBg = Color(0xFF120C29),
        edgeBg = Color(0xFF070514),
        tickColor = Color(0xFF00F0FF),
        northColor = Color(0xFFFF2A85),
        southColor = Color(0xFF7B61FF),
        secondaryAccent = Color(0xFFFF2A85)
    ),
    CompassStyle.NAUTICAL to CompassPalette(
        bezelColor = Color(0xFF3B82F6),
        centerBg = Color(0xFF0D2342),
        edgeBg = Color(0xFF071326),
        tickColor = Color(0xFFBAE6FD),
        northColor = Color(0xFFFACC15),
        southColor = Color(0xFF93C5FD),
        secondaryAccent = Color(0xFFFACC15)
    )
)

@Composable
fun CompassScreen(
    repository: ToolKitRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedStyleIdx by repository.compassStyleIndex.collectAsState(initial = 0)
    val selectedStyle = CompassStyle.entries.getOrElse(savedStyleIdx) { CompassStyle.CLASSIC_BRASS }

    var magneticAzimuth by remember { mutableFloatStateOf(0f) }
    var declinationDeg by remember { mutableFloatStateOf(0f) }
    var declinationSource by remember { mutableStateOf("Manual / 0°") }
    var sensorAccuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }
    var sensorAvailable by remember { mutableStateOf(true) }
    var useTrueNorthDial by remember { mutableStateOf(true) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms.values.any { it }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            try {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                fused.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        val geo = GeomagneticField(
                            loc.latitude.toFloat(),
                            loc.longitude.toFloat(),
                            loc.altitude.toFloat(),
                            System.currentTimeMillis()
                        )
                        declinationDeg = geo.declination
                        declinationSource = "GPS Declination"
                    }
                }
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val fallback = lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                if (fallback != null && declinationSource != "GPS Declination") {
                    val geo = GeomagneticField(
                        fallback.latitude.toFloat(),
                        fallback.longitude.toFloat(),
                        fallback.altitude.toFloat(),
                        System.currentTimeMillis()
                    )
                    declinationDeg = geo.declination
                    declinationSource = "GPS Declination"
                }
            } catch (_: SecurityException) {
            }
        }
    }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotSensor == null && (accelSensor == null || magSensor == null)) {
            sensorAvailable = false
            onDispose {}
        } else {
            val rotationMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            val lastAccel = FloatArray(3)
            val lastMag = FloatArray(3)
            var hasAccel = false
            var hasMag = false

            fun updateFilteredAzimuth(rawDeg: Float) {
                val normalized = ((rawDeg % 360f) + 360f) % 360f
                var delta = normalized - magneticAzimuth
                if (delta > 180f) delta -= 360f
                if (delta < -180f) delta += 360f
                if (abs(delta) < 0.05f) return
                magneticAzimuth = ((magneticAzimuth + delta * 0.2f) % 360f + 360f) % 360f
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            updateFilteredAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, lastAccel, 0, 3)
                            hasAccel = true
                            if (hasMag && rotSensor == null && SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)) {
                                SensorManager.getOrientation(rotationMatrix, orientation)
                                updateFilteredAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                            }
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, lastMag, 0, 3)
                            hasMag = true
                            if (hasAccel && rotSensor == null && SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)) {
                                SensorManager.getOrientation(rotationMatrix, orientation)
                                updateFilteredAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                        sensorAccuracy = accuracy
                    }
                }
            }

            if (rotSensor != null) {
                sensorManager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    val trueAzimuth = ((magneticAzimuth + declinationDeg) % 360f + 360f) % 360f
    val activeBearing = if (useTrueNorthDial) trueAzimuth else magneticAzimuth
    val cardinal = cardinalLabel(activeBearing)
    val textMeasurer = rememberTextMeasurer()

    val palette = CompassPalettes.getValue(selectedStyle)
    val northLabelStyle = remember(palette) {
        TextStyle(color = palette.northColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
    val cardinalLabelStyle = remember(palette) {
        TextStyle(color = palette.tickColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
    val degreeLabelStyle = remember(palette) {
        TextStyle(color = palette.tickColor, fontSize = 10.sp, fontWeight = FontWeight.Normal)
    }
    val reusablePath = remember { Path() }

    ToolInstrumentScaffold(
        title = "Compass",
        subtitle = "${selectedStyle.label.uppercase()} • ${if (useTrueNorthDial) "TRUE NORTH" else "MAGNETIC NORTH"}",
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(
                onClick = {
                    locationLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                },
                modifier = Modifier.testTag("compass_gps_declination_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = "Update magnetic declination via GPS",
                    tint = if (hasLocationPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompassStyle.entries.forEachIndexed { idx, style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { scope.launch { repository.setCompassStyleIndex(idx) } },
                    label = { Text(style.label) },
                    modifier = Modifier.testTag("compass_style_$idx")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (!sensorAvailable) {
            SensorUnavailableCard(
                sensorName = "Magnetometer / Rotation Vector",
                explanation = "This device does not expose a magnetometer or rotation sensor required to determine compass heading."
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatTile(
                    label = "True North",
                    value = "${trueAzimuth.roundToInt()}°",
                    unit = cardinalLabel(trueAzimuth),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Magnetic North",
                    value = "${magneticAzimuth.roundToInt()}°",
                    unit = cardinalLabel(magneticAzimuth),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Declination",
                    value = String.format(Locale.US, "%+.1f°", declinationDeg),
                    unit = if (declinationDeg >= 0f) "E" else "W",
                    accent = MaterialTheme.colorScheme.tertiary,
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = useTrueNorthDial,
                            onClick = { useTrueNorthDial = !useTrueNorthDial },
                            label = { Text(if (useTrueNorthDial) "Dial: True North" else "Dial: Magnetic") }
                        )
                        val accuracyText = when (sensorAccuracy) {
                            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "ACC: HIGH"
                            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "ACC: MED"
                            else -> "CALIBRATE (∞)"
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = accuracyText,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .testTag("compass_dial_canvas")
                        ) {
                            drawStyledCompass(
                                style = selectedStyle,
                                palette = palette,
                                activeBearing = activeBearing,
                                trueAzimuth = trueAzimuth,
                                magneticAzimuth = magneticAzimuth,
                                textMeasurer = textMeasurer,
                                northStyle = northLabelStyle,
                                cardinalStyle = cardinalLabelStyle,
                                degreeStyle = degreeLabelStyle,
                                reusablePath = reusablePath
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${activeBearing.roundToInt()}° $cardinal",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!hasLocationPermission) {
                            Text(
                                text = "$declinationSource • Adjust declination or tap GPS icon",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = declinationDeg,
                                onValueChange = {
                                    declinationDeg = it
                                    declinationSource = "Manual"
                                },
                                valueRange = -25f..25f
                            )
                        } else {
                            Text(
                                text = "Declination auto-calculated from GPS coordinates",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStyledCompass(
    style: CompassStyle,
    palette: CompassPalette,
    activeBearing: Float,
    trueAzimuth: Float,
    magneticAzimuth: Float,
    textMeasurer: TextMeasurer,
    northStyle: TextStyle,
    cardinalStyle: TextStyle,
    degreeStyle: TextStyle,
    reusablePath: Path
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = minOf(cx, cy) * 0.92f
    val center = Offset(cx, cy)

    drawCircle(
        brush = Brush.radialGradient(listOf(palette.centerBg, palette.edgeBg), center, radius),
        radius = radius,
        center = center
    )
    drawCircle(color = palette.bezelColor, radius = radius, center = center, style = Stroke(width = 4.dp.toPx()))
    drawCircle(color = palette.bezelColor.copy(alpha = 0.3f), radius = radius * 0.72f, center = center, style = Stroke(width = 1.dp.toPx()))

    drawLine(
        color = palette.northColor,
        start = Offset(cx, cy - radius - 6.dp.toPx()),
        end = Offset(cx, cy - radius + 16.dp.toPx()),
        strokeWidth = 3.5.dp.toPx(),
        cap = StrokeCap.Round
    )

    val cardinalLen = 18.dp.toPx()
    val majorLen = 14.dp.toPx()
    val midLen = 9.dp.toPx()
    val minorLen = 5.dp.toPx()
    val labelR = radius - 30.dp.toPx()
    val labelOff = 8.dp.toPx()
    val cardinalStroke = 2.5.dp.toPx()
    val normalStroke = 1.2.dp.toPx()

    rotate(degrees = -activeBearing, pivot = center) {
        for (deg in 0 until 360 step 5) {
            val isCardinal = deg % 90 == 0
            val isMajor = deg % 30 == 0
            val rad = Math.toRadians(deg.toDouble() - 90.0)
            val cosR = cos(rad).toFloat()
            val sinR = sin(rad).toFloat()
            val tickLen = when {
                isCardinal -> cardinalLen
                isMajor -> majorLen
                deg % 15 == 0 -> midLen
                else -> minorLen
            }
            drawLine(
                color = if (deg == 0) palette.northColor else palette.tickColor.copy(alpha = if (isMajor) 0.95f else 0.45f),
                start = Offset(cx + (radius - tickLen) * cosR, cy + (radius - tickLen) * sinR),
                end = Offset(cx + radius * cosR, cy + radius * sinR),
                strokeWidth = if (isCardinal) cardinalStroke else normalStroke
            )
            if (isMajor) {
                val label = when (deg) {
                    0 -> "N"
                    90 -> "E"
                    180 -> "S"
                    270 -> "W"
                    else -> "$deg"
                }
                drawText(
                    textMeasurer = textMeasurer,
                    text = label,
                    topLeft = Offset(cx + labelR * cosR - labelOff, cy + labelR * sinR - labelOff),
                    style = when {
                        deg == 0 -> northStyle
                        isCardinal -> cardinalStyle
                        else -> degreeStyle
                    }
                )
            }
        }

        val needleLen = radius * 0.58f
        val needleWidth = 12.dp.toPx()
        reusablePath.reset()
        reusablePath.moveTo(cx, cy - needleLen)
        reusablePath.lineTo(cx - needleWidth, cy)
        reusablePath.lineTo(cx + needleWidth, cy)
        reusablePath.close()
        drawPath(reusablePath, color = palette.northColor)

        reusablePath.reset()
        reusablePath.moveTo(cx, cy + needleLen)
        reusablePath.lineTo(cx - needleWidth, cy)
        reusablePath.lineTo(cx + needleWidth, cy)
        reusablePath.close()
        drawPath(reusablePath, color = palette.southColor)

        if (style == CompassStyle.CLASSIC_BRASS || style == CompassStyle.NAUTICAL) {
            val diagLen = radius * 0.36f
            val starW = 5.dp.toPx()
            val starColor = palette.secondaryAccent.copy(alpha = 0.5f)
            for (angle in DIAG_STAR_ANGLES) {
                rotate(angle, center) {
                    reusablePath.reset()
                    reusablePath.moveTo(cx, cy - diagLen)
                    reusablePath.lineTo(cx - starW, cy)
                    reusablePath.lineTo(cx + starW, cy)
                    reusablePath.close()
                    drawPath(reusablePath, color = starColor)
                }
            }
        }
    }

    val magDelta = magneticAzimuth - trueAzimuth
    if (abs(magDelta) > 0.4f) {
        rotate(degrees = magDelta - activeBearing, pivot = center) {
            drawCircle(
                color = palette.secondaryAccent,
                radius = 5.dp.toPx(),
                center = Offset(cx, cy - radius + 22.dp.toPx())
            )
        }
    }

    drawCircle(color = palette.bezelColor, radius = 6.dp.toPx(), center = center)
}

private val DIAG_STAR_ANGLES = floatArrayOf(45f, 135f, 225f, 315f)
private val CARDINAL_DIRS = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")

private fun cardinalLabel(deg: Float): String {
    val idx = (((deg + 11.25f) % 360f) / 22.5f).toInt().coerceIn(0, 15)
    return CARDINAL_DIRS[idx]
}
