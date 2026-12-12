package com.joshuaglenlee.toolkit.ui.screens.tracker

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joshuaglenlee.toolkit.data.local.TrackEntity
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val alt: Double,
    val timestampMs: Long
)

data class TrackerLiveState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMillis: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentSpeedKmh: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val minAltitude: Double = 0.0,
    val maxAltitude: Double = 0.0,
    val points: List<TrackPoint> = emptyList()
)

class TrackerViewModel(
    private val repository: ToolKitRepository
) : ViewModel() {

    val savedTracks: StateFlow<List<TrackEntity>> = repository.tracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    private val _liveState = MutableStateFlow(TrackerLiveState())
    val liveState: StateFlow<TrackerLiveState> = _liveState.asStateFlow()

    private var timerJob: Job? = null
    private var lastTickMs: Long = 0L

    fun startRecording() {
        lastTickMs = System.currentTimeMillis()
        _liveState.value = TrackerLiveState(isRecording = true, isPaused = false)
        startTimer()
    }

    fun togglePause() {
        val current = _liveState.value
        if (!current.isRecording) return
        val nextPaused = !current.isPaused
        _liveState.value = current.copy(isPaused = nextPaused)
        if (!nextPaused) {
            lastTickMs = System.currentTimeMillis()
            startTimer()
        } else {
            timerJob?.cancel()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val delta = now - lastTickMs
                lastTickMs = now
                val cur = _liveState.value
                if (cur.isRecording && !cur.isPaused) {
                    val newElapsed = cur.elapsedMillis + delta
                    val avgKmh = if (newElapsed > 0L) (cur.distanceMeters / 1000.0) / (newElapsed / 3600000.0) else 0.0
                    _liveState.value = cur.copy(
                        elapsedMillis = newElapsed,
                        avgSpeedKmh = avgKmh
                    )
                }
            }
        }
    }

    fun onLocationUpdate(location: Location) {
        val cur = _liveState.value
        if (!cur.isRecording || cur.isPaused) return

        val newPoint = TrackPoint(
            lat = location.latitude,
            lon = location.longitude,
            alt = location.altitude,
            timestampMs = System.currentTimeMillis()
        )
        val prev = cur.points.lastOrNull()
        val addedMeters = if (prev != null) {
            val results = FloatArray(1)
            Location.distanceBetween(prev.lat, prev.lon, newPoint.lat, newPoint.lon, results)
            results[0].toDouble()
        } else 0.0

        // Filter noisy < 1.5m jitter after first point
        if (prev != null && addedMeters < 1.5) return

        val totalDist = cur.distanceMeters + addedMeters
        val speedKmh = if (location.hasSpeed()) location.speed * 3.6 else cur.currentSpeedKmh
        val minAlt = if (cur.points.isEmpty()) newPoint.alt else minOf(cur.minAltitude, newPoint.alt)
        val maxAlt = if (cur.points.isEmpty()) newPoint.alt else maxOf(cur.maxAltitude, newPoint.alt)
        val avgKmh = if (cur.elapsedMillis > 0L) (totalDist / 1000.0) / (cur.elapsedMillis / 3600000.0) else 0.0

        _liveState.value = cur.copy(
            distanceMeters = totalDist,
            currentSpeedKmh = speedKmh,
            avgSpeedKmh = avgKmh,
            minAltitude = minAlt,
            maxAltitude = maxAlt,
            points = cur.points + newPoint
        )
    }

    fun stopAndSave(name: String, onSaved: () -> Unit) {
        val cur = _liveState.value
        timerJob?.cancel()
        val serialized = cur.points.joinToString(";") { "${it.lat},${it.lon},${it.alt},${it.timestampMs}" }
        val finalName = name.trim().ifEmpty { "GPS Route" }
        viewModelScope.launch {
            repository.saveTrack(
                TrackEntity(
                    name = finalName,
                    distanceMeters = cur.distanceMeters,
                    durationMillis = cur.elapsedMillis,
                    avgSpeedKmh = cur.avgSpeedKmh,
                    minAltitudeMeters = cur.minAltitude,
                    maxAltitudeMeters = cur.maxAltitude,
                    pointCount = cur.points.size,
                    pointsSerialized = serialized
                )
            )
            _liveState.value = TrackerLiveState()
            onSaved()
        }
    }

    fun discardRecording() {
        timerJob?.cancel()
        _liveState.value = TrackerLiveState()
    }

    fun deleteTrack(trackId: Long) {
        viewModelScope.launch {
            repository.deleteTrack(trackId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    companion object {
        fun parsePoints(serialized: String): List<TrackPoint> {
            if (serialized.isBlank()) return emptyList()
            return serialized.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size >= 4) {
                    val lat = parts[0].toDoubleOrNull() ?: return@mapNotNull null
                    val lon = parts[1].toDoubleOrNull() ?: return@mapNotNull null
                    val alt = parts[2].toDoubleOrNull() ?: 0.0
                    val ts = parts[3].toLongOrNull() ?: 0L
                    TrackPoint(lat, lon, alt, ts)
                } else null
            }
        }
    }
}
