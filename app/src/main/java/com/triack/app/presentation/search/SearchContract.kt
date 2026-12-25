package com.triack.app.presentation.search

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.security.ApiCredentialsSnapshot
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
enum class SearchMediaCategory(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    TV("TV"),
    ANIME("Anime"),
    MANGA("Manga"),
    COMICS("Comics"),
    BOOKS("Books"),
    DONGHUA("Donghua"),
    ;

    fun matches(mediaType: MediaType): Boolean =
        when (this) {
            ALL -> true
            MOVIES -> mediaType == MediaType.MOVIE
            TV -> mediaType == MediaType.TV
            ANIME -> mediaType == MediaType.ANIME
            MANGA -> mediaType == MediaType.MANGA || mediaType == MediaType.MANHWA
            COMICS -> mediaType == MediaType.COMIC
            BOOKS -> mediaType == MediaType.BOOK
            DONGHUA -> mediaType == MediaType.DONGHUA
        }
}

@Immutable
enum class MissingCategoryCredential(
    val message: String,
    val actionLabel: String,
) {
    TMDB(
        message = "Connect your free TMDB key to search this category",
        actionLabel = "Connect Account",
    ),
    METRON(
        message = "Connect your free Metron key to search this category",
        actionLabel = "Connect Account",
    ),
}

@Immutable
data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val selectedCategory: SearchMediaCategory = SearchMediaCategory.ALL,
    val allResults: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val visibleResults: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val currentPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val hasMoreResults: Boolean = false,
    val loadMoreError: String? = null,
    val missingCategoryPrompt: MissingCategoryCredential? = null,
    val importedMediaIds: ImmutableSet<String> = persistentSetOf(),
    val credentials: ApiCredentialsSnapshot = ApiCredentialsSnapshot(),
)

sealed interface SearchIntent {
    data class QueryChanged(val query: String) : SearchIntent
    data object SubmitSearch : SearchIntent
    data object ClearQuery : SearchIntent
    data object LoadNextPage : SearchIntent
    data class SelectCategory(val category: SearchMediaCategory) : SearchIntent
    data class ImportAndOpenMedia(val result: UnifiedSearchResult) : SearchIntent
    data object OpenVaultSettings : SearchIntent
}

sealed interface SearchEffect {
    data class NavigateToMediaDetail(val mediaId: String) : SearchEffect
    data object NavigateToVaultSettings : SearchEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : SearchEffect
}
