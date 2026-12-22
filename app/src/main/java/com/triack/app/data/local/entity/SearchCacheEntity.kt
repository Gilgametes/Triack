package com.triack.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.triack.app.domain.model.MediaSource

@Entity(
    tableName = "search_cache",
    indices = [
        Index(value = ["expires_at_epoch_millis"]),
    ],
)
data class SearchCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "cache_key")
    val cacheKey: String,
    @ColumnInfo(name = "source")
    val source: MediaSource,
    @ColumnInfo(name = "normalized_query")
    val normalizedQuery: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "cached_at_epoch_millis")
    val cachedAtEpochMillis: Long,
    @ColumnInfo(name = "expires_at_epoch_millis")
    val expiresAtEpochMillis: Long,
)
