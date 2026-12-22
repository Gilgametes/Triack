package com.triack.app.domain.usecase

import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.repository.MediaTrackingRepository
import javax.inject.Inject

class TrackMediaUseCase @Inject constructor(
    private val repository: MediaTrackingRepository,
) {
    suspend fun markNextUnit(bundle: MediaDetailBundle): TrackingActionSnapshot {
        val total = bundle.media.totalUnits
        val next = if (total != null) {
            (bundle.status.currentUnit + 1).coerceAtMost(total)
        } else {
            bundle.status.currentUnit + 1
        }
        return repository.advanceTrackingAtomic(
            mediaId = bundle.media.id,
            targetUnit = next,
            seasonNumber = bundle.status.currentSeason,
        )
    }

    suspend fun jumpToUnit(
        mediaId: String,
        targetUnit: Int,
        seasonNumber: Int,
    ): TrackingActionSnapshot =
        repository.advanceTrackingAtomic(
            mediaId = mediaId,
            targetUnit = targetUnit,
            seasonNumber = seasonNumber,
        )

    suspend fun markRange(
        mediaId: String,
        fromUnitInclusive: Int,
        toUnitInclusive: Int,
        seasonNumber: Int,
    ): TrackingActionSnapshot =
        repository.markRangeAtomic(
            mediaId = mediaId,
            fromUnitInclusive = fromUnitInclusive,
            toUnitInclusive = toUnitInclusive,
            seasonNumber = seasonNumber,
        )

    suspend fun undo(snapshot: TrackingActionSnapshot) {
        repository.rollbackTrackingAtomic(snapshot)
    }

    suspend fun updateState(mediaId: String, state: TrackingState) {
        repository.updateTrackingMetadataAtomic(mediaId = mediaId, state = state)
    }

    suspend fun togglePin(mediaId: String, pinned: Boolean) {
        repository.updateTrackingMetadataAtomic(mediaId = mediaId, isPinned = pinned)
    }

    suspend fun updateRating(mediaId: String, rating: Float?) {
        repository.updateTrackingMetadataAtomic(
            mediaId = mediaId,
            userRating = rating,
            clearUserRating = rating == null,
        )
    }

    suspend fun startRewatch(mediaId: String) {
        repository.startRewatchAtomic(mediaId = mediaId)
    }
}
