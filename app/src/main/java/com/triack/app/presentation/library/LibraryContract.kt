package com.triack.app.presentation.library

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.DeletedMediaSnapshot
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.preferences.LibraryLayoutMode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
enum class LibraryStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    PLANNING("Plan to Start"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped"),
}

@Immutable
enum class LibrarySortOption(val label: String) {
    RECENTLY_UPDATED("Recently Updated"),
    PROGRESS_PERCENT("Progress %"),
    TITLE_AZ("Title A–Z"),
    MY_RATING("My Rating"),
}

@Immutable
data class LibraryUiState(
    val isLoading: Boolean = true,
    val allItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val filteredItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val upNextItems: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val activeCount: Int = 0,
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.POSTER_GRID,
    val selectedTypeFilter: MediaType? = null,
    val selectedStatusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val selectedSort: LibrarySortOption = LibrarySortOption.RECENTLY_UPDATED,
    val quickProgressTarget: MediaDetailBundle? = null,
    val pendingRestoreSnapshot: DeletedMediaSnapshot? = null,
    val isCustomAddOpen: Boolean = false,
)

sealed interface LibraryIntent {
    data class FilterByType(val mediaType: MediaType?) : LibraryIntent
    data class FilterByStatus(val statusFilter: LibraryStatusFilter) : LibraryIntent
    data class SelectSort(val sortOption: LibrarySortOption) : LibraryIntent
    data class SetLayoutMode(val layoutMode: LibraryLayoutMode) : LibraryIntent
    data class QuickAdvanceNext(val bundle: MediaDetailBundle) : LibraryIntent
    data class OpenQuickProgress(val bundle: MediaDetailBundle) : LibraryIntent
    data object CloseQuickProgress : LibraryIntent
    data class QuickJumpToUnit(
        val mediaId: String,
        val targetUnit: Int,
        val seasonNumber: Int,
    ) : LibraryIntent

    data class QuickUpdateState(
        val mediaId: String,
        val state: TrackingState,
    ) : LibraryIntent

    data class QuickToggleBookUnit(
        val mediaId: String,
        val unitMode: BookTrackingUnit,
    ) : LibraryIntent

    data class RemoveMediaFromLibrary(val mediaId: String) : LibraryIntent
    data object UndoRemoveMedia : LibraryIntent
    data object LoadShowcaseLibrary : LibraryIntent
    data object OpenCustomAdd : LibraryIntent
    data object CloseCustomAdd : LibraryIntent
    data class CreateCustomMedia(
        val title: String,
        val mediaType: MediaType,
        val totalUnits: Int?,
        val unitRuntimeMinutes: Int,
        val genre: String,
        val posterUrl: String? = null,
    ) : LibraryIntent
}

sealed interface LibraryEffect {
    data class OpenMediaDetail(val mediaId: String) : LibraryEffect
    data class ShowMessage(
        val message: String,
        val canUndoDelete: Boolean = false,
    ) : LibraryEffect
}
