package com.triack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.triack.app.data.local.entity.SearchCacheEntity

@Dao
interface SearchCacheDao {

    @Query(
        """
        SELECT * FROM search_cache
        WHERE cache_key = :cacheKey
          AND expires_at_epoch_millis > :nowEpochMillis
        LIMIT 1
        """,
    )
    suspend fun getFreshEntry(
        cacheKey: String,
        nowEpochMillis: Long,
    ): SearchCacheEntity?

    @Upsert
    suspend fun upsertEntry(entry: SearchCacheEntity)

    @Query("DELETE FROM search_cache WHERE expires_at_epoch_millis <= :nowEpochMillis")
    suspend fun evictExpired(nowEpochMillis: Long): Int

    @Query("DELETE FROM search_cache")
    suspend fun clearAll()
}
