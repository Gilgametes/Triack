package com.triack.app.presentation.detail

import androidx.compose.runtime.Immutable
import com.triack.app.core.designsystem.components.PosterAmbientPalette
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class SeasonGroupUi(
    val seasonNumber: Int,
    val title: String,
    val startUnit: Int,
    val endUnit: Int,
    val isExpanded: Boolean,
) {
    val episodeCount: Int
        get() = (endUnit - startUnit + 1).coerceAtLeast(0)
}

@Immutable
data class MediaDetailUiState(
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val bundle: MediaDetailBundle? = null,
    val ambientPalette: PosterAmbientPalette = PosterAmbientPalette(),
    val seasons: ImmutableList<SeasonGroupUi> = persistentListOf(),
    val loggedUnitsSet: ImmutableSet<Int> = persistentSetOf(),
    val chapterAnchorUnit: Int? = null,
    val isStepperSheetOpen: Boolean = false,
    val pendingUndoSnapshot: TrackingActionSnapshot? = null,
)

sealed interface MediaDetailIntent {
    data object SwipeMarkNext : MediaDetailIntent
    data object OpenPrecisionStepper : MediaDetailIntent
    data object ClosePrecisionStepper : MediaDetailIntent
    data class JumpToUnit(val targetUnit: Int, val seasonNumber: Int) : MediaDetailIntent
    data class ToggleSeasonAccordion(val seasonNumber: Int) : MediaDetailIntent
    data class MarkSingleEpisode(val unitNumber: Int, val seasonNumber: Int) : MediaDetailIntent
    data class SelectChapterCell(val chapterNumber: Int) : MediaDetailIntent
    data object ClearChapterAnchor : MediaDetailIntent
    data object UndoLastAction : MediaDetailIntent
    data object TogglePin : MediaDetailIntent
    data class UpdateState(val state: TrackingState) : MediaDetailIntent
    data class UpdateRating(val rating: Float?) : MediaDetailIntent
    data object StartRewatch : MediaDetailIntent
    data class PaletteExtracted(val palette: PosterAmbientPalette) : MediaDetailIntent
}

sealed interface MediaDetailEffect {
    data class ShowUndoSnackbar(
        val message: String,
        val snapshot: TrackingActionSnapshot,
    ) : MediaDetailEffect

    data object TriggerCompletionHaptic : MediaDetailEffect
    data class ShowError(val message: String) : MediaDetailEffect
}
