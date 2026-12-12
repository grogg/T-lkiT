package com.joshuaglenlee.toolkit.ui.screens.altimeter

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.joshuaglenlee.toolkit.R
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.PermissionRequestCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.util.Locale

@Composable
fun AltimeterScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms.values.any { it }
    }

    var useFeet by remember { mutableStateOf(false) }
    var gpsAltitudeM by remember { mutableDoubleStateOf(0.0) }
    var hasGpsFix by remember { mutableStateOf(false) }
    var minAltitudeM by remember { mutableDoubleStateOf(Double.MAX_VALUE) }
    var maxAltitudeM by remember { mutableDoubleStateOf(-Double.MAX_VALUE) }
    var latitude by remember { mutableDoubleStateOf(0.0) }
    var longitude by remember { mutableDoubleStateOf(0.0) }
    var accuracyM by remember { mutableFloatStateOf(0f) }
    var pressureHpa by remember { mutableFloatStateOf(0f) }
    var hasBarometer by remember { mutableStateOf(false) }

    val altBuf = remember { ArrayDeque<Float>(50) }
    var altHistory by remember { mutableStateOf<List<Float>>(emptyList()) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val pressureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)
        if (pressureSensor == null) {
            hasBarometer = false
            onDispose {}
        } else {
            hasBarometer = true
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    pressureHpa = event.values[0]
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    @SuppressLint("MissingPermission")
    DisposableEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            onDispose {}
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

            fun handleLocation(loc: Location) {
                hasGpsFix = true
                gpsAltitudeM = loc.altitude
                latitude = loc.latitude
                longitude = loc.longitude
                accuracyM = loc.accuracy
                if (loc.altitude < minAltitudeM) minAltitudeM = loc.altitude
                if (loc.altitude > maxAltitudeM) maxAltitudeM = loc.altitude
                if (altBuf.size >= 50) altBuf.removeFirst()
                altBuf.addLast(loc.altitude.toFloat())
                altHistory = altBuf.toList()
            }

            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleLocation(loc)
            }

            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
                .setMinUpdateIntervalMillis(1000L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let(::handleLocation)
                }
            }
            try {
                fusedClient.requestLocationUpdates(req, callback, Looper.getMainLooper())
            } catch (_: Exception) {
            }

            val lmListener = LocationListener { loc -> handleLocation(loc) }
            try {
                if (locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                    locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 0f, lmListener, Looper.getMainLooper())
                }
            } catch (_: Exception) {
            }

            onDispose {
                fusedClient.removeLocationUpdates(callback)
                try {
                    locationManager?.removeUpdates(lmListener)
                } catch (_: Exception) {
                }
            }
        }
    }

    val unitFactor = if (useFeet) 3.28084 else 1.0
    val unitLabel = if (useFeet) "ft" else "m"
    val displayAlt = gpsAltitudeM * unitFactor
    val baroAltM = if (hasBarometer && pressureHpa > 0f) {
        SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, pressureHpa).toDouble()
    } else null

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    ToolInstrumentScaffold(
        title = "Altimeter",
        subtitle = "GPS ELEVATION & BAROMETER",
        onNavigateBack = onNavigateBack
    ) {
        if (!hasLocationPermission) {
            PermissionRequestCard(
                icon = Icons.Filled.Landscape,
                title = "Location Access Required",
                description = stringResource(R.string.permission_location_rationale),
                onRequestPermission = {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                }
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !useFeet,
                    onClick = { useFeet = false },
                    label = { Text("Meters (m)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = useFeet,
                    onClick = { useFeet = true },
                    label = { Text("Feet (ft)") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))

            InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .testTag("altimeter_arc_canvas")
                    ) {
                        val diameter = minOf(size.width * 0.65f, size.height * 1.5f)
                        val topLeft = Offset((size.width - diameter) / 2f, 10.dp.toPx())
                        val arcSize = Size(diameter, diameter)
                        drawArc(
                            color = trackColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                        )
                        val progress = (gpsAltitudeM.toFloat() / 3000f).coerceIn(0.03f, 1f)
                        drawArc(
                            color = primaryColor,
                            startAngle = 180f,
                            sweepAngle = if (hasGpsFix) progress * 180f else 0f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = if (hasGpsFix) String.format(Locale.US, "%.1f %s", displayAlt, unitLabel) else "Acquiring GPS...",
                        style = MaterialTheme.typography.displayMedium,
                        color = primaryColor
                    )
                    Text(
                        text = if (hasGpsFix) {
                            String.format(Locale.US, "%.5f°, %.5f° • ±%.0f m", latitude, longitude, accuracyM)
                        } else {
                            "Waiting for satellite fix"
                        },
                        style = MaterialTheme.typography.labelSmall,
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
                    label = "Min Alt",
                    value = if (minAltitudeM < Double.MAX_VALUE) String.format(Locale.US, "%.1f", minAltitudeM * unitFactor) else "—",
                    unit = unitLabel,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Max Alt",
                    value = if (maxAltitudeM > -Double.MAX_VALUE) String.format(Locale.US, "%.1f", maxAltitudeM * unitFactor) else "—",
                    unit = unitLabel,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Barometer",
                    value = if (hasBarometer && pressureHpa > 0f) String.format(Locale.US, "%.1f", pressureHpa) else "N/A",
                    unit = if (hasBarometer) "hPa" else "",
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (baroAltM != null) {
                Spacer(Modifier.height(8.dp))
                InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Barometric Pressure Altitude: ${String.format(Locale.US, "%.1f %s", baroAltM * unitFactor, unitLabel)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ELEVATION PROFILE (m)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = {
                            minAltitudeM = Double.MAX_VALUE
                            maxAltitudeM = -Double.MAX_VALUE
                            altBuf.clear()
                            altHistory = emptyList()
                        }) {
                            Text("Reset")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val minG = (altHistory.minOrNull() ?: 0f) - 10f
                    val maxG = (altHistory.maxOrNull() ?: 100f) + 10f
                    SparklineGraph(
                        series = listOf(altHistory to primaryColor),
                        minValue = minG,
                        maxValue = maxG,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}
