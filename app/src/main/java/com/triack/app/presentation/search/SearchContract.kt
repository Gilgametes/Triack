package com.triack.app.presentation.search

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.SourceSearchSection
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.security.ApiCredentialsSnapshot
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val selectedSourceFilter: MediaSource? = null,
    val sections: ImmutableList<SourceSearchSection> = persistentListOf(),
    val importedMediaIds: ImmutableSet<String> = persistentSetOf(),
    val credentials: ApiCredentialsSnapshot = ApiCredentialsSnapshot(),
    val aniListAuthState: AniListAuthState = AniListAuthState.Disconnected,
    val isVaultSheetOpen: Boolean = false,
    val visibleSections: ImmutableList<SourceSearchSection> = sections,
)

sealed interface SearchIntent {
    data class QueryChanged(val query: String) : SearchIntent
    data object SubmitSearch : SearchIntent
    data object ClearQuery : SearchIntent
    data class SelectSourceFilter(val source: MediaSource?) : SearchIntent
    data class ImportAndOpenMedia(val result: UnifiedSearchResult) : SearchIntent
    data object OpenVaultSheet : SearchIntent
    data object CloseVaultSheet : SearchIntent
    data class SaveTmdbKey(val key: String) : SearchIntent
    data class SaveMetronCredentials(val username: String, val password: String) : SearchIntent
    data class LaunchAniListOAuth(val clientId: String) : SearchIntent
    data class ValidateManualAniListToken(val token: String) : SearchIntent
    data object DisconnectAniList : SearchIntent
    data object ClearVaultKeys : SearchIntent
}

sealed interface SearchEffect {
    data class NavigateToMediaDetail(val mediaId: String) : SearchEffect
    data class LaunchAniListCustomTabs(val clientId: String) : SearchEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : SearchEffect
}
