package com.joshuaglenlee.toolkit.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "gps_tracks")
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val distanceMeters: Double,
    val durationMillis: Long,
    val avgSpeedKmh: Double,
    val minAltitudeMeters: Double,
    val maxAltitudeMeters: Double,
    val pointCount: Int,
    /** Semicolon-separated trail of "lat,lon,alt,timestampMs". */
    val pointsSerialized: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "heart_rate_logs")
data class HeartRateLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bpm: Int,
    val method: String,
    val activityTag: String,
    val note: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
