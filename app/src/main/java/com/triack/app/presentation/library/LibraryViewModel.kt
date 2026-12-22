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
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.usecase.TrackMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val trackMediaUseCase: TrackMediaUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private data class ComputedLibraryLists(
        val all: ImmutableList<MediaDetailBundle>,
        val filtered: ImmutableList<MediaDetailBundle>,
        val upNext: ImmutableList<MediaDetailBundle>,
        val activeCount: Int,
        val typeFilter: MediaType?,
        val stateFilter: TrackingState?,
    )

    private val typeFilterFlow = MutableStateFlow<MediaType?>(null)
    private val stateFilterFlow = MutableStateFlow<TrackingState?>(null)

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LibraryEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LibraryEffect> = _effects.asSharedFlow()

    init {
        combine(
            mediaTrackingRepository.observeTrackedLibrary(),
            typeFilterFlow,
            stateFilterFlow,
        ) { all, typeFilter, stateFilter ->
            val filtered = applyFilters(all, typeFilter, stateFilter)
            val upNext = filtered.filter { item ->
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
                typeFilter = typeFilter,
                stateFilter = stateFilter,
            )
        }
            .flowOn(defaultDispatcher)
            .onEach { computed ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allItems = computed.all,
                        filteredItems = computed.filtered,
                        upNextItems = computed.upNext,
                        activeCount = computed.activeCount,
                        selectedTypeFilter = computed.typeFilter,
                        selectedStateFilter = computed.stateFilter,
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

            is LibraryIntent.FilterByState -> {
                stateFilterFlow.value = if (stateFilterFlow.value == intent.state) null else intent.state
            }

            is LibraryIntent.QuickAdvanceNext -> handleQuickAdvance(intent.bundle)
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
                        "${bundle.media.title}: ${bundle.media.mediaType.unitSingular} ${snap.newCurrentUnit}",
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
            val id = "local_${intent.mediaType.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
            val genres = intent.genre.trim().takeIf { it.isNotEmpty() }?.let { persistentListOf(it) }
                ?: persistentListOf(intent.mediaType.displayName)
            val saved = mediaTrackingRepository.saveOrImportMedia(
                media = MediaItem(
                    id = id,
                    externalId = id,
                    source = MediaSource.LOCAL,
                    mediaType = intent.mediaType,
                    title = cleanTitle,
                    totalUnits = intent.totalUnits?.takeIf { it > 0 },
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

    private fun applyFilters(
        all: List<MediaDetailBundle>,
        typeFilter: MediaType?,
        stateFilter: TrackingState?,
    ): ImmutableList<MediaDetailBundle> =
        all.filter { item ->
            (typeFilter == null || item.media.mediaType == typeFilter) &&
                (stateFilter == null || item.status.state == stateFilter)
        }.toImmutableList()
}
