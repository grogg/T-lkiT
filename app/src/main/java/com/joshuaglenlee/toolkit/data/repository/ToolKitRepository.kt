package com.joshuaglenlee.toolkit.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.joshuaglenlee.toolkit.data.local.HeartRateLogDao
import com.joshuaglenlee.toolkit.data.local.HeartRateLogEntity
import com.joshuaglenlee.toolkit.data.local.TrackDao
import com.joshuaglenlee.toolkit.data.local.TrackEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.toolKitDataStore: DataStore<Preferences> by preferencesDataStore(name = "toolkit_prefs")

class ToolKitRepository(
    private val trackDao: TrackDao,
    private val heartRateLogDao: HeartRateLogDao,
    context: Context
) {
    private val dataStore = context.applicationContext.toolKitDataStore

    val tracks: Flow<List<TrackEntity>> = trackDao.observeAllTracks()
    val heartRateLogs: Flow<List<HeartRateLogEntity>> = heartRateLogDao.observeAllLogs()

    val compassStyleIndex: Flow<Int> = dataStore.data.map { it[KEY_COMPASS_STYLE] ?: 0 }
    val rulerScaleFactor: Flow<Float> = dataStore.data.map { it[KEY_RULER_SCALE] ?: 1.0f }
    val decibelOffsetDb: Flow<Float> = dataStore.data.map { it[KEY_DECIBEL_OFFSET] ?: 0.0f }

    suspend fun setCompassStyleIndex(index: Int) {
        dataStore.edit { it[KEY_COMPASS_STYLE] = index }
    }

    suspend fun setRulerScaleFactor(factor: Float) {
        dataStore.edit { it[KEY_RULER_SCALE] = factor.coerceIn(0.75f, 1.25f) }
    }

    suspend fun setDecibelOffsetDb(offset: Float) {
        dataStore.edit { it[KEY_DECIBEL_OFFSET] = offset.coerceIn(-20f, 20f) }
    }

    suspend fun saveTrack(track: TrackEntity): Long = trackDao.insertTrack(track)

    suspend fun deleteTrack(trackId: Long) = trackDao.deleteTrackById(trackId)

    suspend fun saveHeartRateLog(log: HeartRateLogEntity): Long = heartRateLogDao.insertLog(log)

    suspend fun deleteHeartRateLog(logId: Long) = heartRateLogDao.deleteLogById(logId)

    private companion object {
        val KEY_COMPASS_STYLE = intPreferencesKey("compass_style_index")
        val KEY_RULER_SCALE = floatPreferencesKey("ruler_scale_factor")
        val KEY_DECIBEL_OFFSET = floatPreferencesKey("decibel_offset_db")
    }
}
