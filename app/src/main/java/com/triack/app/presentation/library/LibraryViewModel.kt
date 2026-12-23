package com.triack.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.DefaultDispatcher
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.usecase.TrackMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val trackMediaUseCase: TrackMediaUseCase,
    private val userPreferencesStore: UserPreferencesStore,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private data class ComputedLibraryLists(
        val all: ImmutableList<MediaDetailBundle>,
        val filtered: ImmutableList<MediaDetailBundle>,
        val upNext: ImmutableList<MediaDetailBundle>,
        val activeCount: Int,
        val layoutMode: LibraryLayoutMode,
        val typeFilter: MediaType?,
        val statusFilter: LibraryStatusFilter,
        val sortOption: LibrarySortOption,
    )

    private val typeFilterFlow = MutableStateFlow<MediaType?>(null)
    private val statusFilterFlow = MutableStateFlow(LibraryStatusFilter.ALL)
    private val sortOptionFlow = MutableStateFlow(LibrarySortOption.RECENTLY_UPDATED)

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LibraryEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LibraryEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            userPreferencesStore.awaitInitialized()
        }

        val layoutFlow = userPreferencesStore.preferencesFlow
            .map { it.libraryLayoutMode }
            .distinctUntilChanged()

        combine(
            mediaTrackingRepository.observeTrackedLibrary(),
            typeFilterFlow,
            statusFilterFlow,
            sortOptionFlow,
            layoutFlow,
        ) { all, typeFilter, statusFilter, sortOption, layoutMode ->
            val filtered = applyFiltersAndSort(all, typeFilter, statusFilter, sortOption)
            val upNext = all.filter { item ->
                (item.status.isPinned ||
                    item.status.state == TrackingState.IN_PROGRESS ||
                    item.status.state == TrackingState.REWATCHING) &&
                    !item.isAtFinalUnit
            }.take(10).toImmutableList()
            val activeCount = all.count { item ->
                item.status.state == TrackingState.IN_PROGRESS ||
                    item.status.state == TrackingState.REWATCHING
            }
            ComputedLibraryLists(
                all = all,
                filtered = filtered,
                upNext = upNext,
                activeCount = activeCount,
                layoutMode = layoutMode,
                typeFilter = typeFilter,
                statusFilter = statusFilter,
                sortOption = sortOption,
            )
        }
            .flowOn(defaultDispatcher)
            .onEach { computed ->
                _uiState.update { current ->
                    val liveQuickTarget = current.quickProgressTarget?.let { target ->
                        computed.all.firstOrNull { it.media.id == target.media.id }
                    }
                    current.copy(
                        isLoading = false,
                        allItems = computed.all,
                        filteredItems = computed.filtered,
                        upNextItems = computed.upNext,
                        activeCount = computed.activeCount,
                        layoutMode = computed.layoutMode,
                        selectedTypeFilter = computed.typeFilter,
                        selectedStatusFilter = computed.statusFilter,
                        selectedSort = computed.sortOption,
                        quickProgressTarget = liveQuickTarget,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun onIntent(intent: LibraryIntent) {
        when (intent) {
            is LibraryIntent.FilterByType -> {
                typeFilterFlow.value = if (typeFilterFlow.value == intent.mediaType) null else intent.mediaType
            }

            is LibraryIntent.FilterByStatus -> {
                statusFilterFlow.value = intent.statusFilter
            }

            is LibraryIntent.SelectSort -> {
                sortOptionFlow.value = intent.sortOption
            }

            is LibraryIntent.SetLayoutMode -> {
                viewModelScope.launch {
                    userPreferencesStore.setLibraryLayoutMode(intent.layoutMode)
                }
            }

            is LibraryIntent.QuickAdvanceNext -> handleQuickAdvance(intent.bundle)
            is LibraryIntent.OpenQuickProgress -> {
                _uiState.update { it.copy(quickProgressTarget = intent.bundle) }
            }

            is LibraryIntent.CloseQuickProgress -> {
                _uiState.update { it.copy(quickProgressTarget = null) }
            }

            is LibraryIntent.QuickJumpToUnit -> handleQuickJump(intent.mediaId, intent.targetUnit, intent.seasonNumber)
            is LibraryIntent.QuickUpdateState -> {
                viewModelScope.launch {
                    trackMediaUseCase.updateState(intent.mediaId, intent.state)
                }
            }

            is LibraryIntent.QuickToggleBookUnit -> {
                viewModelScope.launch {
                    trackMediaUseCase.setBookUnitMode(intent.mediaId, intent.unitMode)
                }
            }

            is LibraryIntent.RemoveMediaFromLibrary -> handleRemoveMedia(intent.mediaId)
            is LibraryIntent.UndoRemoveMedia -> handleUndoRemove()
            is LibraryIntent.LoadShowcaseLibrary -> handleLoadShowcase()
            is LibraryIntent.OpenCustomAdd -> _uiState.update { it.copy(isCustomAddOpen = true) }
            is LibraryIntent.CloseCustomAdd -> _uiState.update { it.copy(isCustomAddOpen = false) }
            is LibraryIntent.CreateCustomMedia -> handleCreateCustomMedia(intent)
        }
    }

    private fun handleQuickAdvance(bundle: MediaDetailBundle) {
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.markNextUnit(bundle)
            }.onSuccess { snap ->
                _effects.emit(
                    LibraryEffect.ShowMessage(
                        "${bundle.media.title}: ${bundle.activeUnitSingular} ${snap.newCurrentUnit}",
                    ),
                )
            }.onFailure { error ->
                _effects.emit(
                    LibraryEffect.ShowMessage(
                        error.message ?: "Unable to update ${bundle.media.title}",
                    ),
                )
            }
        }
    }

    private fun handleQuickJump(mediaId: String, targetUnit: Int, seasonNumber: Int) {
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.jumpToUnit(mediaId = mediaId, targetUnit = targetUnit, seasonNumber = seasonNumber)
            }.onFailure { error ->
                _effects.emit(LibraryEffect.ShowMessage(error.message ?: "Unable to update progress"))
            }
        }
    }

    private fun handleRemoveMedia(mediaId: String) {
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.removeMedia(mediaId)
            }.onSuccess { deletedSnapshot ->
                _uiState.update {
                    it.copy(
                        quickProgressTarget = null,
                        pendingRestoreSnapshot = deletedSnapshot,
                    )
                }
                if (deletedSnapshot != null) {
                    _effects.emit(
                        LibraryEffect.ShowMessage(
                            message = "Removed ${deletedSnapshot.media.title} from Library",
                            canUndoDelete = true,
                        ),
                    )
                }
            }.onFailure { error ->
                _effects.emit(LibraryEffect.ShowMessage(error.message ?: "Unable to remove title"))
            }
        }
    }

    private fun handleUndoRemove() {
        val snapshot = _uiState.value.pendingRestoreSnapshot ?: return
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.restoreDeletedMedia(snapshot)
            }.onSuccess {
                _uiState.update { it.copy(pendingRestoreSnapshot = null) }
                _effects.emit(LibraryEffect.ShowMessage("Restored ${snapshot.media.title}"))
            }
        }
    }

    private fun handleLoadShowcase() {
        viewModelScope.launch {
            val inserted = mediaTrackingRepository.seedShowcaseLibraryIfEmpty()
            val msg = if (inserted) {
                "Sample library loaded"
            } else {
                "Library already contains tracked entries"
            }
            _effects.emit(LibraryEffect.ShowMessage(msg))
        }
    }

    private fun handleCreateCustomMedia(intent: LibraryIntent.CreateCustomMedia) {
        val cleanTitle = intent.title.trim()
        if (cleanTitle.isEmpty()) {
            viewModelScope.launch {
                _effects.emit(LibraryEffect.ShowMessage("Please enter a title"))
            }
            return
        }
        viewModelScope.launch {
            val id = "local_${intent.mediaType.name.lowercase(Locale.US)}_${UUID.randomUUID().toString().take(8)}"
            val genres = intent.genre.trim().takeIf { it.isNotEmpty() }?.let { persistentListOf(it) }
                ?: persistentListOf(intent.mediaType.displayName)
            val resolvedPages = if (intent.mediaType == MediaType.BOOK) intent.totalUnits?.takeIf { it > 0 } else null
            val saved = mediaTrackingRepository.saveOrImportMedia(
                media = MediaItem(
                    id = id,
                    externalId = id,
                    source = MediaSource.LOCAL,
                    mediaType = intent.mediaType,
                    title = cleanTitle,
                    posterUrl = intent.posterUrl?.trim()?.takeIf { it.isNotEmpty() },
                    totalUnits = intent.totalUnits?.takeIf { it > 0 },
                    totalPages = resolvedPages,
                    totalSeasons = 1,
                    unitRuntimeMinutes = intent.unitRuntimeMinutes.coerceIn(1, 360),
                    genres = genres,
                ),
                initialState = TrackingState.IN_PROGRESS,
            )
            _uiState.update { it.copy(isCustomAddOpen = false) }
            _effects.emit(LibraryEffect.OpenMediaDetail(saved.id))
        }
    }

    private fun applyFiltersAndSort(
        all: List<MediaDetailBundle>,
        typeFilter: MediaType?,
        statusFilter: LibraryStatusFilter,
        sortOption: LibrarySortOption,
    ): ImmutableList<MediaDetailBundle> {
        val filtered = all.filter { item ->
            val typeOk = typeFilter == null || item.media.mediaType == typeFilter
            val stateOk = when (statusFilter) {
                LibraryStatusFilter.ALL -> true
                LibraryStatusFilter.ACTIVE ->
                    item.status.state == TrackingState.IN_PROGRESS || item.status.state == TrackingState.REWATCHING
                LibraryStatusFilter.COMPLETED -> item.status.state == TrackingState.COMPLETED
                LibraryStatusFilter.PLANNING -> item.status.state == TrackingState.PLANNING
                LibraryStatusFilter.ON_HOLD -> item.status.state == TrackingState.PAUSED
                LibraryStatusFilter.DROPPED -> item.status.state == TrackingState.DROPPED
            }
            typeOk && stateOk
        }

        val sorted = when (sortOption) {
            LibrarySortOption.RECENTLY_UPDATED -> filtered.sortedWith(
                compareByDescending<MediaDetailBundle> { it.status.isPinned }
                    .thenByDescending { it.status.lastInteractedAtEpochMillis },
            )

            LibrarySortOption.PROGRESS_PERCENT -> filtered.sortedWith(
                compareByDescending<MediaDetailBundle> { it.status.isPinned }
                    .thenByDescending { it.progressFraction }
                    .thenByDescending { it.status.lastInteractedAtEpochMillis },
            )

            LibrarySortOption.TITLE_AZ -> filtered.sortedBy { it.media.title.lowercase(Locale.US) }

            LibrarySortOption.MY_RATING -> filtered.sortedWith(
                compareByDescending<MediaDetailBundle> { it.status.userRating ?: -1f }
                    .thenByDescending { it.media.averageRating ?: -1.0 }
                    .thenBy { it.media.title.lowercase(Locale.US) },
            )
        }
        return sorted.toImmutableList()
    }
}
