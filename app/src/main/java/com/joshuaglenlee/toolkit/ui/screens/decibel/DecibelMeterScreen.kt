package com.joshuaglenlee.toolkit.ui.screens.decibel

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.rememberUpdatedState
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
import com.joshuaglenlee.toolkit.R
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.PermissionRequestCard
import com.joshuaglenlee.toolkit.ui.components.SparklineGraph
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun DecibelMeterScreen(
    repository: ToolKitRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storedOffsetDb by repository.decibelOffsetDb.collectAsState(initial = 0f)
    var sliderOffsetDb by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(storedOffsetDb) {
        sliderOffsetDb = storedOffsetDb
    }
    val liveOffsetDb by rememberUpdatedState(sliderOffsetDb)

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPermission = granted }

    var currentDb by remember { mutableFloatStateOf(0f) }
    var minDb by remember { mutableFloatStateOf(120f) }
    var maxDb by remember { mutableFloatStateOf(0f) }
    var sumDb by remember { mutableFloatStateOf(0f) }
    var sampleCount by remember { mutableIntStateOf(0) }
    val historyBuf = remember { ArrayDeque<Float>(60).apply { repeat(60) { addLast(30f) } } }
    var history by remember { mutableStateOf(historyBuf.toList()) }

    @SuppressLint("MissingPermission")
    DisposableEffect(hasAudioPermission) {
        if (!hasAudioPermission) {
            onDispose {}
        } else {
            val job = scope.launch(Dispatchers.IO) {
                val sampleRate = 44100
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                var recorder: AudioRecord? = null
                try {
                    recorder = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                    if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                        recorder.startRecording()
                        val buffer = ShortArray(minBuf)
                        var smoothed = 35f
                        var lastUiUpdateMs = 0L
                        while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            val read = recorder.read(buffer, 0, buffer.size)
                            if (read < 0) break
                            if (read > 0) {
                                var sumSq = 0.0
                                for (i in 0 until read) {
                                    val s = buffer[i].toDouble()
                                    sumSq += s * s
                                }
                                val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                                val rawDb = (20.0 * log10(rms)).toFloat() + 10f + liveOffsetDb
                                val clamped = rawDb.coerceIn(15f, 125f)
                                smoothed = smoothed * 0.7f + clamped * 0.3f
                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdateMs >= 60L) {
                                    lastUiUpdateMs = now
                                    val snapshot = smoothed
                                    withContext(Dispatchers.Main) {
                                        currentDb = snapshot
                                        minDb = min(minDb, snapshot)
                                        maxDb = max(maxDb, snapshot)
                                        sumDb += snapshot
                                        sampleCount += 1
                                        historyBuf.removeFirst()
                                        historyBuf.addLast(snapshot)
                                        history = historyBuf.toList()
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    try {
                        if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            recorder.stop()
                        }
                        recorder?.release()
                    } catch (_: Exception) {
                    }
                }
            }
            onDispose { job.cancel() }
        }
    }

    val avgDb = if (sampleCount > 0) sumDb / sampleCount else 0f
    val zoneColor = when {
        currentDb < 45f -> MaterialTheme.colorScheme.tertiary
        currentDb < 75f -> MaterialTheme.colorScheme.primary
        currentDb < 90f -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }
    val zoneDesc = when {
        currentDb < 35f -> "Quiet Room / Whisper"
        currentDb < 55f -> "Library / Quiet Office"
        currentDb < 72f -> "Normal Conversation"
        currentDb < 85f -> "City Traffic / Vacuum"
        currentDb < 100f -> "Heavy Machinery (Prolonged Risk)"
        else -> "Hazardous Noise Level"
    }
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    ToolInstrumentScaffold(
        title = "Decibel Meter",
        subtitle = "ACOUSTIC dB SPL ANALYZER",
        onNavigateBack = onNavigateBack,
        actions = {
            if (hasAudioPermission) {
                IconButton(onClick = {
                    minDb = 120f
                    maxDb = 0f
                    sumDb = 0f
                    sampleCount = 0
                }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset stats")
                }
            }
        }
    ) {
        if (!hasAudioPermission) {
            PermissionRequestCard(
                icon = Icons.Filled.GraphicEq,
                title = "Microphone Permission Needed",
                description = stringResource(R.string.permission_audio_rationale),
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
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
                            .testTag("decibel_gauge_canvas")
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
                        val sweep = ((currentDb / 120f).coerceIn(0f, 1f)) * 180f
                        drawArc(
                            color = zoneColor,
                            startAngle = 180f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Text(
                        text = String.format(Locale.US, "%.1f dB", currentDb),
                        style = MaterialTheme.typography.displayMedium,
                        color = zoneColor
                    )
                    Text(
                        text = zoneDesc,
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
                    label = "Min",
                    value = if (sampleCount > 0) String.format(Locale.US, "%.1f", minDb) else "—",
                    modifier = Modifier.weight(1f),
                    unit = "dB",
                    accent = MaterialTheme.colorScheme.tertiary
                )
                MetricStatTile(
                    label = "Avg",
                    value = if (sampleCount > 0) String.format(Locale.US, "%.1f", avgDb) else "—",
                    modifier = Modifier.weight(1f),
                    unit = "dB",
                    accent = MaterialTheme.colorScheme.primary
                )
                MetricStatTile(
                    label = "Max",
                    value = if (sampleCount > 0) String.format(Locale.US, "%.1f", maxDb) else "—",
                    modifier = Modifier.weight(1f),
                    unit = "dB",
                    accent = MaterialTheme.colorScheme.error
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
                        text = "SOUND LEVEL TIMELINE (0–120 dB)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    SparklineGraph(
                        series = listOf(history to zoneColor),
                        minValue = 0f,
                        maxValue = 120f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = String.format(Locale.US, "Mic Calibration Offset: %+.1f dB", sliderOffsetDb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = sliderOffsetDb,
                        onValueChange = { sliderOffsetDb = it },
                        onValueChangeFinished = { scope.launch { repository.setDecibelOffsetDb(sliderOffsetDb) } },
                        valueRange = -15f..15f
                    )
                }
            }
        }
    }
}
