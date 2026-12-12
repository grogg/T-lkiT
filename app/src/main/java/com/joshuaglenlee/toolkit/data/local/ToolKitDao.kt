package com.joshuaglenlee.toolkit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM gps_tracks ORDER BY createdAtMillis DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity): Long

    @Query("DELETE FROM gps_tracks WHERE id = :trackId")
    suspend fun deleteTrackById(trackId: Long)
}

@Dao
interface HeartRateLogDao {
    @Query("SELECT * FROM heart_rate_logs ORDER BY createdAtMillis DESC")
    fun observeAllLogs(): Flow<List<HeartRateLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: HeartRateLogEntity): Long

    @Query("DELETE FROM heart_rate_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)
}
