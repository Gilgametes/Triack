package com.triack.app.presentation.library

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class LibraryUiState(
    val isLoading: Boolean = true,
    val allItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val filteredItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val upNextItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val activeCount: Int = 0,
    val selectedTypeFilter: MediaType? = null,
    val selectedStateFilter: TrackingState? = null,
    val isCustomAddOpen: Boolean = false,
)

sealed interface LibraryIntent {
    data class FilterByType(val mediaType: MediaType?) : LibraryIntent
    data class FilterByState(val state: TrackingState?) : LibraryIntent
    data class QuickAdvanceNext(val bundle: MediaDetailBundle) : LibraryIntent
    data object LoadShowcaseLibrary : LibraryIntent
    data object OpenCustomAdd : LibraryIntent
    data object CloseCustomAdd : LibraryIntent
    data class CreateCustomMedia(
        val title: String,
        val mediaType: MediaType,
        val totalUnits: Int?,
        val unitRuntimeMinutes: Int,
        val genre: String,
    ) : LibraryIntent
}

sealed interface LibraryEffect {
    data class OpenMediaDetail(val mediaId: String) : LibraryEffect
    data class ShowMessage(val message: String) : LibraryEffect
}
