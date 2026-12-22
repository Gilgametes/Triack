package com.triack.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.triack.app.data.local.dao.SearchCacheDao
import com.triack.app.data.local.entity.SearchCacheEntity

@Database(
    entities = [SearchCacheEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(TriackTypeConverters::class)
abstract class TriackSearchCacheDatabase : RoomDatabase() {
    abstract fun searchCacheDao(): SearchCacheDao
}
