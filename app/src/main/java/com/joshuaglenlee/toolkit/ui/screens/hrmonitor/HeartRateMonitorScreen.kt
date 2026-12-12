package com.joshuaglenlee.toolkit.ui.screens.hrmonitor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.joshuaglenlee.toolkit.R
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.PermissionRequestCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

enum class HrMode(val label: String) {
    CAMERA_PPG("Camera PPG"),
    TAP_PULSE("Tap Pulse"),
    MANUAL("Manual"),
    LOGS("History")
}

@Composable
fun HeartRateMonitorScreen(
    repository: ToolKitRepository,
    onNavigateBack: () -> Unit
) {
    val vm: HeartRateViewModel = viewModel(
        factory = viewModelFactory { initializer { HeartRateViewModel(repository) } }
    )
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val logs by vm.logs.collectAsStateWithLifecycle()

    var mode by remember { mutableStateOf(HrMode.TAP_PULSE) }
    var activeBpm by remember { mutableIntStateOf(72) }
    var selectedTag by remember { mutableStateOf("Resting") }
    var noteInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Place fingertip gently over rear camera & flash") }

    val tapTimes = remember { mutableStateListOf<Long>() }
    val ppgSamples = remember { ArrayDeque<Pair<Long, Double>>(180) }
    val ppgWaveBuf = remember { ArrayDeque<Float>(70) }
    var ppgWave by remember { mutableStateOf<List<Float>>(emptyList()) }
    val logDateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    ToolInstrumentScaffold(
        title = "H.R Monitor",
        subtitle = "HEART RATE & LOG HISTORY",
        onNavigateBack = onNavigateBack
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HrMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (mode) {
            HrMode.CAMERA_PPG -> {
                if (!hasCameraPermission) {
                    PermissionRequestCard(
                        icon = Icons.Filled.CameraAlt,
                        title = "Camera Permission Needed",
                        description = stringResource(R.string.permission_camera_rationale),
                        onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                } else {
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    var activeCamera by remember { mutableStateOf<Camera?>(null) }

                    DisposableEffect(lifecycleOwner) {
                        onDispose {
                            try {
                                activeCamera?.cameraControl?.enableTorch(false)
                                ProcessCameraProvider.getInstance(context).get().unbindAll()
                            } catch (_: Exception) {
                            }
                            cameraExecutor.shutdown()
                        }
                    }

                    InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(CircleShape)
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        val previewView = PreviewView(ctx)
                                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                        var lastUiUpdateMs = 0L
                                        providerFuture.addListener({
                                            val provider = providerFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val analyzer = ImageAnalysis.Builder()
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build()
                                                .also { analysis ->
                                                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                                        val redScore = extractRedChannelSignal(imageProxy)
                                                        val now = System.currentTimeMillis()
                                                        imageProxy.close()
                                                        previewView.post {
                                                            if (redScore < 135.0) {
                                                                statusMessage = "Cover rear camera + flash gently with fingertip"
                                                            } else {
                                                                statusMessage = "Detecting pulse waveform..."
                                                                if (ppgSamples.size >= 180) ppgSamples.removeFirst()
                                                                ppgSamples.addLast(now to redScore)

                                                                var sum = 0.0
                                                                for (sample in ppgSamples) sum += sample.second
                                                                val mean = sum / ppgSamples.size
                                                                val ac = (redScore - mean).toFloat()

                                                                if (ppgWaveBuf.size >= 70) ppgWaveBuf.removeFirst()
                                                                ppgWaveBuf.addLast(ac)

                                                                if (now - lastUiUpdateMs >= 45L) {
                                                                    lastUiUpdateMs = now
                                                                    ppgWave = ppgWaveBuf.toList()
                                                                    computePpgBpm(ppgSamples)?.let { bpm ->
                                                                        activeBpm = bpm
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            try {
                                                provider.unbindAll()
                                                val camera = provider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview,
                                                    analyzer
                                                )
                                                activeCamera = camera
                                                camera.cameraControl.enableTorch(true)
                                            } catch (_: Exception) {
                                            }
                                        }, ContextCompat.getMainExecutor(ctx))
                                        previewView
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Text(
                                text = "$activeBpm BPM",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val minW = (ppgWave.minOrNull() ?: -2f) - 0.5f
                            val maxW = (ppgWave.maxOrNull() ?: 2f) + 0.5f
                            SparklineGraph(
                                series = listOf(ppgWave to MaterialTheme.colorScheme.secondary),
                                minValue = minW,
                                maxValue = maxW,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(90.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    SaveHeartRateLogCard(
                        bpm = activeBpm,
                        method = "Camera PPG",
                        selectedTag = selectedTag,
                        onTagSelected = { selectedTag = it },
                        noteInput = noteInput,
                        onNoteChanged = { noteInput = it },
                        onSave = {
                            vm.saveReading(activeBpm, "Camera PPG", selectedTag, noteInput)
                            noteInput = ""
                            mode = HrMode.LOGS
                        }
                    )
                }
            }

            HrMode.TAP_PULSE -> {
                InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "$activeBpm BPM",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Tap the pulse button on each heartbeat (${tapTimes.size}/8 taps)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val prev = tapTimes.lastOrNull()
                                if (prev != null && now - prev > 2500L) {
                                    tapTimes.clear()
                                }
                                tapTimes.add(now)
                                while (tapTimes.size > 8) tapTimes.removeAt(0)
                                if (tapTimes.size >= 2) {
                                    val intervals = tapTimes.zipWithNext { a, b -> (b - a).toDouble() }
                                    val avgMs = intervals.average()
                                    if (avgMs > 200.0) {
                                        activeBpm = (60000.0 / avgMs).roundToInt().coerceIn(35, 220)
                                    }
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .size(116.dp)
                                .testTag("hr_tap_pulse_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.TouchApp, contentDescription = "Tap beat", modifier = Modifier.size(32.dp))
                                Text("TAP BEAT", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                SaveHeartRateLogCard(
                    bpm = activeBpm,
                    method = "Tap Pulse",
                    selectedTag = selectedTag,
                    onTagSelected = { selectedTag = it },
                    noteInput = noteInput,
                    onNoteChanged = { noteInput = it },
                    onSave = {
                        vm.saveReading(activeBpm, "Tap Pulse", selectedTag, noteInput)
                        noteInput = ""
                        mode = HrMode.LOGS
                    }
                )
            }

            HrMode.MANUAL -> {
                InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Manual Heart Rate: $activeBpm BPM",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Slider(
                            value = activeBpm.toFloat(),
                            onValueChange = { activeBpm = it.roundToInt() },
                            valueRange = 40f..200f
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SaveHeartRateLogCard(
                    bpm = activeBpm,
                    method = "Manual",
                    selectedTag = selectedTag,
                    onTagSelected = { selectedTag = it },
                    noteInput = noteInput,
                    onNoteChanged = { noteInput = it },
                    onSave = {
                        vm.saveReading(activeBpm, "Manual", selectedTag, noteInput)
                        noteInput = ""
                        mode = HrMode.LOGS
                    }
                )
            }

            HrMode.LOGS -> {
                if (logs.isEmpty()) {
                    InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("No Heart Rate Logs Yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Measure via Camera PPG, Tap Pulse, or Manual entry and tap Save Log.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val avgBpm = remember(logs) { logs.map { it.bpm }.average().roundToInt() }
                    val minBpm = remember(logs) { logs.minOf { it.bpm } }
                    val maxBpm = remember(logs) { logs.maxOf { it.bpm } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatTile("Min", "$minBpm", "BPM", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        MetricStatTile("Avg", "$avgBpm", "BPM", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricStatTile("Max", "$maxBpm", "BPM", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    InstrumentCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "BPM TREND (${logs.size} ENTRIES)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        val chronological = remember(logs) { logs.reversed().map { it.bpm.toFloat() } }
                        SparklineGraph(
                            series = listOf(chronological to MaterialTheme.colorScheme.secondary),
                            minValue = 40f,
                            maxValue = 180f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(85.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            val dateStr = remember(log.createdAtMillis) {
                                logDateFormatter.format(Date(log.createdAtMillis))
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${log.bpm} BPM • ${log.activityTag}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = "${log.method} • $dateStr${if (log.note.isNotBlank()) " • ${log.note}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteLog(log.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete log", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveHeartRateLogCard(
    bpm: Int,
    method: String,
    selectedTag: String,
    onTagSelected: (String) -> Unit,
    noteInput: String,
    onNoteChanged: (String) -> Unit,
    onSave: () -> Unit
) {
    InstrumentCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Resting", "Walking", "Workout").forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { onTagSelected(tag) },
                        label = { Text(tag) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteChanged,
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hr_save_log_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Log $bpm BPM ($method)")
            }
        }
    }
}

private fun extractRedChannelSignal(image: ImageProxy): Double {
    val crPlane = image.planes.getOrNull(2) ?: return 0.0
    val buf = crPlane.buffer
    val len = buf.remaining()
    if (len == 0) return 0.0
    var sum = 0L
    var samples = 0
    val step = (len / 256).coerceAtLeast(1)
    var i = 0
    while (i < len) {
        sum += (buf.get(i).toInt() and 0xFF)
        samples++
        i += step
    }
    return if (samples > 0) sum.toDouble() / samples else 0.0
}

private fun computePpgBpm(samples: List<Pair<Long, Double>>): Int? {
    if (samples.size < 45) return null
    val durationMs = samples.last().first - samples.first().first
    if (durationMs < 3500L) return null

    val values = samples.map { it.second }
    val window = 12
    val detrended = DoubleArray(values.size) { idx ->
        val start = (idx - window).coerceAtLeast(0)
        val end = (idx + window).coerceAtMost(values.lastIndex)
        var sum = 0.0
        for (j in start..end) sum += values[j]
        values[idx] - (sum / (end - start + 1))
    }

    val peakTimes = mutableListOf<Long>()
    var lastPeakMs = 0L
    for (i in 2 until detrended.size - 2) {
        val cur = detrended[i]
        if (cur > 0.05 && cur > detrended[i - 1] && cur > detrended[i + 1]) {
            val t = samples[i].first
            if (t - lastPeakMs >= 320L) {
                peakTimes.add(t)
                lastPeakMs = t
            }
        }
    }
    if (peakTimes.size < 3) return null
    val intervals = peakTimes.zipWithNext { a, b -> (b - a).toDouble() }
    val avgInterval = intervals.average()
    if (avgInterval <= 0.0) return null
    val bpm = (60000.0 / avgInterval).roundToInt()
    return if (bpm in 40..200) bpm else null
}
