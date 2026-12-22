package com.triack.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity

@Database(
    entities = [
        MediaEntity::class,
        TrackingStatusEntity::class,
        TrackingLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(TriackTypeConverters::class)
abstract class TriackDatabase : RoomDatabase() {
    abstract fun trackingDao(): TrackingDao
}
