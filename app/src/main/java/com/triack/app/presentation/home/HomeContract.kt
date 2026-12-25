package com.triack.app.presentation.home

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.presentation.search.MissingCategoryCredential
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class HomeUiState(
    val selectedCategory: HomeDiscoveryCategory = HomeDiscoveryCategory.ANIME,
    val isLoading: Boolean = true,
    val topTenHero: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val trendingNow: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val popularGrid: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val catalogPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val hasMoreCatalog: Boolean = true,
    val loadMoreError: String? = null,
    val importedMediaIds: ImmutableSet<String> = persistentSetOf(),
    val missingCredential: MissingCategoryCredential? = null,
    val errorMessage: String? = null,
)

sealed interface HomeIntent {
    data class SelectCategory(val category: HomeDiscoveryCategory) : HomeIntent
    data object RefreshFeed : HomeIntent
    data object LoadNextPage : HomeIntent
    data class QuickTrackItem(val item: UnifiedSearchResult) : HomeIntent
    data class OpenItemDetail(val item: UnifiedSearchResult) : HomeIntent
    data object OpenVaultSettings : HomeIntent
}

sealed interface HomeEffect {
    data class NavigateToMediaDetail(val mediaId: String) : HomeEffect
    data object NavigateToVaultSettings : HomeEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : HomeEffect
}
