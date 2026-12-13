package com.joshuaglenlee.toolkit.ui.screens.tracker

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.joshuaglenlee.toolkit.R
import com.joshuaglenlee.toolkit.data.local.TrackEntity
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.PermissionRequestCard
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrackerScreen(
    repository: ToolKitRepository,
    onNavigateBack: () -> Unit
) {
    val vm: TrackerViewModel = viewModel(
        factory = viewModelFactory {
            initializer { TrackerViewModel(repository) }
        }
    )

    val context = LocalContext.current
    val liveState by vm.liveState.collectAsStateWithLifecycle()
    val savedTracks by vm.savedTracks.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Record, 1 = Saved
    var showSaveDialog by remember { mutableStateOf(false) }
    var routeNameInput by remember { mutableStateOf("") }
    var inspectedTrack by remember { mutableStateOf<TrackEntity?>(null) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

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

    @SuppressLint("MissingPermission")
    DisposableEffect(hasLocationPermission, liveState.isRecording) {
        if (!hasLocationPermission || !liveState.isRecording) {
            onDispose {}
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
                .setMinUpdateIntervalMillis(1000L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let(vm::onLocationUpdate)
                }
            }
            try {
                fusedClient.requestLocationUpdates(req, callback, Looper.getMainLooper())
            } catch (_: Exception) {
            }
            val lmListener = LocationListener { loc -> vm.onLocationUpdate(loc) }
            try {
                if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 1f, lmListener, Looper.getMainLooper())
                }
            } catch (_: Exception) {
            }
            onDispose {
                fusedClient.removeLocationUpdates(callback)
                try {
                    lm?.removeUpdates(lmListener)
                } catch (_: Exception) {
                }
            }
        }
    }

    ToolInstrumentScaffold(
        title = "GPS Tracker",
        subtitle = "RECORD & SAVE ROUTES LOCALLY",
        onNavigateBack = onNavigateBack
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text("Live Recorder") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text("Saved Paths (${savedTracks.size})") },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))

        if (selectedTab == 0) {
            if (!hasLocationPermission) {
                PermissionRequestCard(
                    icon = Icons.Filled.Route,
                    title = "Location Permission Needed",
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
                    MetricStatTile(
                        label = "Distance",
                        value = String.format(Locale.US, "%.2f", liveState.distanceMeters / 1000.0),
                        unit = "km",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Duration",
                        value = formatDuration(liveState.elapsedMillis),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Speed",
                        value = String.format(Locale.US, "%.1f", liveState.currentSpeedKmh),
                        unit = "km/h",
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
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "GPS TRAIL VECTOR MAP (${liveState.points.size} PTS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (liveState.isRecording) {
                                    if (liveState.isPaused) "PAUSED" else "RECORDING"
                                } else "IDLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (liveState.isRecording && !liveState.isPaused) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        RoutePathCanvas(
                            points = liveState.points,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("tracker_path_canvas")
                        )
                        Spacer(Modifier.height(10.dp))
                        if (!liveState.isRecording) {
                            Button(
                                onClick = { vm.startRecording() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tracker_start_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Start GPS Recording")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { vm.togglePause() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(if (liveState.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (liveState.isPaused) "Resume" else "Pause")
                                }
                                Button(
                                    onClick = {
                                        routeNameInput = "Track ${dateFormatter.format(Date())}"
                                        showSaveDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tracker_stop_button")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Finish & Save")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (savedTracks.isEmpty()) {
                InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("No Saved GPS Paths Yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Record a path on the Live Recorder tab to save routes locally on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(savedTracks, key = { it.id }) { track ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectedTrack = track }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        String.format(
                                            Locale.US,
                                            "%.2f km • %s • Avg %.1f km/h • %d pts",
                                            track.distanceMeters / 1000.0,
                                            formatDuration(track.durationMillis),
                                            track.avgSpeedKmh,
                                            track.pointCount
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { vm.deleteTrack(track.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete track", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save GPS Route") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        String.format(
                            Locale.US,
                            "Distance: %.2f km • Duration: %s • Points: %d",
                            liveState.distanceMeters / 1000.0,
                            formatDuration(liveState.elapsedMillis),
                            liveState.points.size
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = routeNameInput,
                        onValueChange = { routeNameInput = it },
                        label = { Text("Route Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSaveDialog = false
                    vm.stopAndSave(routeNameInput) { selectedTab = 1 }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    vm.discardRecording()
                }) {
                    Text("Discard")
                }
            }
        )
    }

    inspectedTrack?.let { track ->
        val pts = remember(track) { TrackerViewModel.parsePoints(track.pointsSerialized) }
        AlertDialog(
            onDismissRequest = { inspectedTrack = null },
            title = { Text(track.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoutePathCanvas(
                        points = pts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    )
                    Text(
                        String.format(
                            Locale.US,
                            "Distance: %.2f km\nDuration: %s\nAvg Speed: %.1f km/h\nAltitude: %.0f m – %.0f m",
                            track.distanceMeters / 1000.0,
                            formatDuration(track.durationMillis),
                            track.avgSpeedKmh,
                            track.minAltitudeMeters,
                            track.maxAltitudeMeters
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedTrack = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun RoutePathCanvas(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val pathColor = MaterialTheme.colorScheme.primary
    val startColor = MaterialTheme.colorScheme.tertiary
    val endColor = MaterialTheme.colorScheme.secondary
    val routePath = remember { Path() }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 1..4) {
                drawLine(gridColor, Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), 1f)
                drawLine(gridColor, Offset(0f, h * i / 5f), Offset(w, h * i / 5f), 1f)
            }
            if (points.isEmpty()) return@Canvas

            val pad = 24.dp.toPx()
            var minLat = Double.POSITIVE_INFINITY
            var maxLat = Double.NEGATIVE_INFINITY
            var minLon = Double.POSITIVE_INFINITY
            var maxLon = Double.NEGATIVE_INFINITY
            for (i in points.indices) {
                val pt = points[i]
                if (pt.lat < minLat) minLat = pt.lat
                if (pt.lat > maxLat) maxLat = pt.lat
                if (pt.lon < minLon) minLon = pt.lon
                if (pt.lon > maxLon) maxLon = pt.lon
            }
            val latSpan = (maxLat - minLat).coerceAtLeast(1e-5)
            val lonSpan = (maxLon - minLon).coerceAtLeast(1e-5)

            fun toScreen(pt: TrackPoint): Offset {
                val nx = ((pt.lon - minLon) / lonSpan).toFloat()
                val ny = 1f - ((pt.lat - minLat) / latSpan).toFloat()
                return Offset(pad + nx * (w - pad * 2), pad + ny * (h - pad * 2))
            }

            val firstPt = toScreen(points.first())
            var lastPt = firstPt
            if (points.size >= 2) {
                routePath.reset()
                routePath.moveTo(firstPt.x, firstPt.y)
                for (i in 1 until points.size) {
                    lastPt = toScreen(points[i])
                    routePath.lineTo(lastPt.x, lastPt.y)
                }
                drawPath(
                    path = routePath,
                    color = pathColor,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawCircle(startColor, radius = 6.dp.toPx(), center = firstPt)
            drawCircle(endColor, radius = 7.dp.toPx(), center = lastPt)
        }
        if (points.isEmpty()) {
            Text(
                text = "GPS trail will render here as coordinates arrive",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
