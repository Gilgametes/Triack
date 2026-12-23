package com.triack.app.domain.usecase

import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.DeletedMediaSnapshot
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.repository.MediaTrackingRepository
import javax.inject.Inject

class TrackMediaUseCase @Inject constructor(
    private val repository: MediaTrackingRepository,
) {
    suspend fun markNextUnit(bundle: MediaDetailBundle): TrackingActionSnapshot {
        val total = bundle.effectiveTotalUnits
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

    suspend fun stepUnitBy(bundle: MediaDetailBundle, delta: Int): TrackingActionSnapshot {
        val total = bundle.effectiveTotalUnits
        val target = (bundle.status.currentUnit + delta).let { raw ->
            if (total != null) raw.coerceIn(0, total) else raw.coerceAtLeast(0)
        }
        return repository.advanceTrackingAtomic(
            mediaId = bundle.media.id,
            targetUnit = target,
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

    suspend fun toggleEpisodeUnit(
        mediaId: String,
        unitNumber: Int,
        seasonNumber: Int,
        markUpToHere: Boolean = false,
    ): TrackingActionSnapshot =
        repository.toggleEpisodeUnitAtomic(
            mediaId = mediaId,
            unitNumber = unitNumber,
            seasonNumber = seasonNumber,
            markUpToHere = markUpToHere,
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

    suspend fun updateNotes(mediaId: String, notes: String) {
        repository.updateTrackingMetadataAtomic(
            mediaId = mediaId,
            notes = notes,
        )
    }

    suspend fun updateMediaDetails(
        mediaId: String,
        title: String,
        totalUnits: Int?,
        totalPages: Int?,
        totalSeasons: Int?,
        posterUrl: String?,
        creatorOrStudio: String?,
    ): MediaItem =
        repository.updateMediaDetailsAtomic(
            mediaId = mediaId,
            title = title,
            totalUnits = totalUnits,
            totalPages = totalPages,
            totalSeasons = totalSeasons,
            posterUrl = posterUrl,
            creatorOrStudio = creatorOrStudio,
        )

    suspend fun setBookUnitMode(mediaId: String, unitMode: BookTrackingUnit) {
        repository.setBookUnitModeAtomic(mediaId = mediaId, unitMode = unitMode)
    }

    suspend fun updateMovieWatched(
        mediaId: String,
        watched: Boolean,
        watchedAtEpochMillis: Long? = null,
        rewatchCount: Int? = null,
    ) {
        repository.updateMovieWatchedAtomic(
            mediaId = mediaId,
            watched = watched,
            watchedAtEpochMillis = watchedAtEpochMillis,
            rewatchCount = rewatchCount,
        )
    }

    suspend fun startRewatch(mediaId: String) {
        repository.startRewatchAtomic(mediaId = mediaId)
    }

    suspend fun removeMedia(mediaId: String): DeletedMediaSnapshot? =
        repository.removeMediaAtomic(mediaId)

    suspend fun restoreDeletedMedia(snapshot: DeletedMediaSnapshot) {
        repository.restoreDeletedMediaAtomic(snapshot)
    }
}
