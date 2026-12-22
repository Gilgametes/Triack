package com.triack.app.domain.repository

import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import kotlinx.coroutines.flow.Flow

interface UnifiedSearchRepository {
    fun searchAllSources(query: String): Flow<UnifiedSearchBundle>

    suspend fun importSearchResult(result: UnifiedSearchResult): MediaItem

    suspend fun clearExpiredSearchCache()
}
