package com.triack.app.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.DefaultDispatcher
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.usecase.TrackMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class MediaDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    mediaTrackingRepository: MediaTrackingRepository,
    private val trackMediaUseCase: TrackMediaUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val mediaId: String = savedStateHandle.get<String>(ARG_MEDIA_ID).orEmpty()

    private val expandedSeasonsFlow = MutableStateFlow<Set<Int>>(emptySet())
    private val _uiState = MutableStateFlow(MediaDetailUiState())
    val uiState: StateFlow<MediaDetailUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<MediaDetailEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<MediaDetailEffect> = _effects.asSharedFlow()

    init {
        if (mediaId.isBlank()) {
            _uiState.update { it.copy(isLoading = false, isMissing = true) }
        } else {
            mediaTrackingRepository.observeMediaDetail(mediaId)
                .map { bundle ->
                    bundle to bundle?.let { buildSeasonGroups(it, expandedSeasonsFlow.value) }
                }
                .flowOn(defaultDispatcher)
                .onEach { (bundle, seasons) ->
                    if (bundle == null) {
                        _uiState.update { it.copy(isLoading = false, isMissing = true, bundle = null) }
                    } else {
                        if (expandedSeasonsFlow.value.isEmpty() && !seasons.isNullOrEmpty()) {
                            expandedSeasonsFlow.value = setOf(bundle.status.currentSeason.coerceIn(1, seasons.size))
                        }
                        val resolvedSeasons = buildSeasonGroups(bundle, expandedSeasonsFlow.value)
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                isMissing = false,
                                bundle = bundle,
                                seasons = resolvedSeasons,
                                loggedUnitsSet = bundle.loggedUnits.toImmutableSet(),
                            )
                        }
                    }
                }
                .launchIn(viewModelScope)
        }
    }

    fun onIntent(intent: MediaDetailIntent) {
        when (intent) {
            is MediaDetailIntent.SwipeMarkNext -> handleSwipeMarkNext()
            is MediaDetailIntent.OpenPrecisionStepper -> _uiState.update { it.copy(isStepperSheetOpen = true) }
            is MediaDetailIntent.ClosePrecisionStepper -> _uiState.update { it.copy(isStepperSheetOpen = false) }
            is MediaDetailIntent.JumpToUnit -> handleJumpToUnit(intent.targetUnit, intent.seasonNumber)
            is MediaDetailIntent.ToggleSeasonAccordion -> handleToggleSeason(intent.seasonNumber)
            is MediaDetailIntent.MarkSingleEpisode -> handleMarkSingleEpisode(intent.unitNumber, intent.seasonNumber)
            is MediaDetailIntent.SelectChapterCell -> handleChapterSelection(intent.chapterNumber)
            is MediaDetailIntent.ClearChapterAnchor -> _uiState.update { it.copy(chapterAnchorUnit = null) }
            is MediaDetailIntent.UndoLastAction -> handleUndo()
            is MediaDetailIntent.TogglePin -> handleTogglePin()
            is MediaDetailIntent.UpdateState -> handleUpdateState(intent.state)
            is MediaDetailIntent.UpdateRating -> handleUpdateRating(intent.rating)
            is MediaDetailIntent.StartRewatch -> handleStartRewatch()
            is MediaDetailIntent.PaletteExtracted -> _uiState.update { it.copy(ambientPalette = intent.palette) }
        }
    }

    private fun handleSwipeMarkNext() {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.markNextUnit(bundle)
            }.onSuccess { snapshot ->
                _uiState.update { it.copy(pendingUndoSnapshot = snapshot) }
                if (snapshot.didComplete) {
                    _effects.emit(MediaDetailEffect.TriggerCompletionHaptic)
                }
                val unitLabel = bundle.media.mediaType.unitSingular
                val msg = if (snapshot.didComplete) {
                    "Completed ${bundle.media.title}"
                } else {
                    "Marked $unitLabel ${snapshot.newCurrentUnit}"
                }
                _effects.emit(MediaDetailEffect.ShowUndoSnackbar(msg, snapshot))
            }.onFailure { err ->
                _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Failed to record progress"))
            }
        }
    }

    private fun handleJumpToUnit(targetUnit: Int, seasonNumber: Int) {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.jumpToUnit(
                    mediaId = bundle.media.id,
                    targetUnit = targetUnit,
                    seasonNumber = seasonNumber,
                )
            }.onSuccess { snapshot ->
                _uiState.update {
                    it.copy(
                        isStepperSheetOpen = false,
                        pendingUndoSnapshot = snapshot,
                    )
                }
                if (snapshot.didComplete) {
                    _effects.emit(MediaDetailEffect.TriggerCompletionHaptic)
                }
                _effects.emit(
                    MediaDetailEffect.ShowUndoSnackbar(
                        message = "Updated to ${bundle.media.mediaType.unitSingular} ${snapshot.newCurrentUnit}",
                        snapshot = snapshot,
                    ),
                )
            }.onFailure { err ->
                _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Unable to update progress"))
            }
        }
    }

    private fun handleToggleSeason(seasonNumber: Int) {
        val nextSet = expandedSeasonsFlow.value.toMutableSet().apply {
            if (!add(seasonNumber)) remove(seasonNumber)
        }
        expandedSeasonsFlow.value = nextSet
        val bundle = _uiState.value.bundle ?: return
        _uiState.update { current ->
            current.copy(seasons = buildSeasonGroups(bundle, nextSet))
        }
    }

    private fun handleMarkSingleEpisode(unitNumber: Int, seasonNumber: Int) {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.markRange(
                    mediaId = bundle.media.id,
                    fromUnitInclusive = unitNumber,
                    toUnitInclusive = unitNumber,
                    seasonNumber = seasonNumber,
                )
            }.onSuccess { snapshot ->
                _uiState.update { it.copy(pendingUndoSnapshot = snapshot) }
                if (snapshot.didComplete) {
                    _effects.emit(MediaDetailEffect.TriggerCompletionHaptic)
                }
                _effects.emit(
                    MediaDetailEffect.ShowUndoSnackbar(
                        message = "Logged ${bundle.media.mediaType.unitSingular} $unitNumber",
                        snapshot = snapshot,
                    ),
                )
            }.onFailure { err ->
                _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Could not mark episode"))
            }
        }
    }

    private fun handleChapterSelection(chapterNumber: Int) {
        val currentState = _uiState.value
        val bundle = currentState.bundle ?: return
        val anchor = currentState.chapterAnchorUnit
        if (anchor == null) {
            _uiState.update { it.copy(chapterAnchorUnit = chapterNumber) }
            return
        }
        if (anchor == chapterNumber) {
            _uiState.update { it.copy(chapterAnchorUnit = null) }
            viewModelScope.launch {
                runSuspendCatching {
                    trackMediaUseCase.markRange(
                        mediaId = bundle.media.id,
                        fromUnitInclusive = chapterNumber,
                        toUnitInclusive = chapterNumber,
                        seasonNumber = 1,
                    )
                }.onSuccess { snapshot ->
                    _uiState.update { it.copy(pendingUndoSnapshot = snapshot) }
                    _effects.emit(
                        MediaDetailEffect.ShowUndoSnackbar(
                            message = "Logged ${bundle.media.mediaType.unitSingular} $chapterNumber",
                            snapshot = snapshot,
                        ),
                    )
                }.onFailure { err ->
                    _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Could not log chapter"))
                }
            }
            return
        }

        val low = minOf(anchor, chapterNumber)
        val high = maxOf(anchor, chapterNumber)
        _uiState.update { it.copy(chapterAnchorUnit = null) }
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.markRange(
                    mediaId = bundle.media.id,
                    fromUnitInclusive = low,
                    toUnitInclusive = high,
                    seasonNumber = 1,
                )
            }.onSuccess { snapshot ->
                _uiState.update { it.copy(pendingUndoSnapshot = snapshot) }
                if (snapshot.didComplete) {
                    _effects.emit(MediaDetailEffect.TriggerCompletionHaptic)
                }
                val unitPlural = bundle.media.mediaType.unitPlural
                _effects.emit(
                    MediaDetailEffect.ShowUndoSnackbar(
                        message = "Marked $unitPlural $low–$high (${high - low + 1})",
                        snapshot = snapshot,
                    ),
                )
            }.onFailure { err ->
                _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Range update failed"))
            }
        }
    }

    private fun handleUndo() {
        val snapshot = _uiState.value.pendingUndoSnapshot ?: return
        viewModelScope.launch {
            runSuspendCatching {
                trackMediaUseCase.undo(snapshot)
            }.onSuccess {
                _uiState.update { it.copy(pendingUndoSnapshot = null) }
            }.onFailure { err ->
                _effects.emit(MediaDetailEffect.ShowError(err.message ?: "Undo failed"))
            }
        }
    }

    private fun handleTogglePin() {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            trackMediaUseCase.togglePin(bundle.media.id, !bundle.status.isPinned)
        }
    }

    private fun handleUpdateState(state: com.triack.app.domain.model.TrackingState) {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            trackMediaUseCase.updateState(bundle.media.id, state)
        }
    }

    private fun handleUpdateRating(rating: Float?) {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            trackMediaUseCase.updateRating(bundle.media.id, rating)
        }
    }

    private fun handleStartRewatch() {
        val bundle = _uiState.value.bundle ?: return
        viewModelScope.launch {
            trackMediaUseCase.startRewatch(bundle.media.id)
        }
    }

    private fun buildSeasonGroups(
        bundle: MediaDetailBundle,
        expandedSet: Set<Int>,
    ): ImmutableList<SeasonGroupUi> {
        if (!bundle.media.mediaType.isEpisodicScreen) {
            return emptyList<SeasonGroupUi>().toImmutableList()
        }
        val totalUnits = (bundle.media.totalUnits ?: maxOf(bundle.status.currentUnit + 6, 12))
            .coerceAtLeast(1)
        val totalSeasons = (bundle.media.totalSeasons ?: 1).coerceIn(1, totalUnits)
        val perSeason = ceil(totalUnits.toDouble() / totalSeasons.toDouble()).toInt().coerceAtLeast(1)

        return (1..totalSeasons).map { seasonIndex ->
            val start = (seasonIndex - 1) * perSeason + 1
            val end = if (seasonIndex == totalSeasons) totalUnits else (seasonIndex * perSeason).coerceAtMost(totalUnits)
            SeasonGroupUi(
                seasonNumber = seasonIndex,
                title = if (bundle.media.mediaType == com.triack.app.domain.model.MediaType.MOVIE) {
                    "Feature Presentation"
                } else {
                    "Season $seasonIndex"
                },
                startUnit = start,
                endUnit = maxOf(start, end),
                isExpanded = seasonIndex in expandedSet,
            )
        }.toImmutableList()
    }

    companion object {
        const val ARG_MEDIA_ID = "mediaId"
    }
}
