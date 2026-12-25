package com.triack.app.domain.repository

import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.presentation.search.SearchMediaCategory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow

data class SearchPageResult(
    val items: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val page: Int = 1,
    val hasMore: Boolean = false,
)

interface UnifiedSearchRepository {
    fun searchAllSources(query: String): Flow<UnifiedSearchBundle>

    suspend fun searchCategoryPage(
        query: String,
        category: SearchMediaCategory,
        page: Int,
    ): Result<SearchPageResult> = Result.success(SearchPageResult(page = page, hasMore = false))

    suspend fun importSearchResult(result: UnifiedSearchResult): MediaItem

    suspend fun clearExpiredSearchCache()
}
