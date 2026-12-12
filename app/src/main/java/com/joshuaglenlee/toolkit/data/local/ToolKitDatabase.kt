package com.joshuaglenlee.toolkit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrackEntity::class, HeartRateLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ToolKitDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun heartRateLogDao(): HeartRateLogDao

    companion object {
        @Volatile
        private var instance: ToolKitDatabase? = null

        fun getInstance(context: Context): ToolKitDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ToolKitDatabase::class.java,
                    "toolkit_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
