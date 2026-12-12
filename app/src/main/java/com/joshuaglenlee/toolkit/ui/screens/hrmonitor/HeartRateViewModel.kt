package com.joshuaglenlee.toolkit.ui.screens.hrmonitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joshuaglenlee.toolkit.data.local.HeartRateLogEntity
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HeartRateViewModel(
    private val repository: ToolKitRepository
) : ViewModel() {

    val logs: StateFlow<List<HeartRateLogEntity>> = repository.heartRateLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    fun saveReading(bpm: Int, method: String, activityTag: String, note: String) {
        val clampedBpm = bpm.coerceIn(30, 230)
        viewModelScope.launch {
            repository.saveHeartRateLog(
                HeartRateLogEntity(
                    bpm = clampedBpm,
                    method = method,
                    activityTag = activityTag,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteLog(id: Long) {
        viewModelScope.launch {
            repository.deleteHeartRateLog(id)
        }
    }
}
