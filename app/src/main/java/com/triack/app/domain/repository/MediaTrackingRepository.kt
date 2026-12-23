package com.triack.app.domain.repository

import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.DeletedMediaSnapshot
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

interface MediaTrackingRepository {
    fun observeTrackedLibrary(): Flow<ImmutableList<MediaDetailBundle>>

    fun observeMediaDetail(mediaId: String): Flow<MediaDetailBundle?>

    suspend fun saveOrImportMedia(
        media: MediaItem,
        initialState: TrackingState = TrackingState.PLANNING,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): MediaItem

    suspend fun advanceTrackingAtomic(
        mediaId: String,
        targetUnit: Int,
        seasonNumber: Int,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): TrackingActionSnapshot

    suspend fun markRangeAtomic(
        mediaId: String,
        fromUnitInclusive: Int,
        toUnitInclusive: Int,
        seasonNumber: Int,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): TrackingActionSnapshot

    suspend fun toggleEpisodeUnitAtomic(
        mediaId: String,
        unitNumber: Int,
        seasonNumber: Int,
        markUpToHere: Boolean = false,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): TrackingActionSnapshot

    suspend fun rollbackTrackingAtomic(snapshot: TrackingActionSnapshot)

    suspend fun updateTrackingMetadataAtomic(
        mediaId: String,
        state: TrackingState? = null,
        userRating: Float? = null,
        clearUserRating: Boolean = false,
        isPinned: Boolean? = null,
        notes: String? = null,
        nowEpochMillis: Long = System.currentTimeMillis(),
    )

    suspend fun updateMediaDetailsAtomic(
        mediaId: String,
        title: String,
        totalUnits: Int?,
        totalPages: Int?,
        totalSeasons: Int?,
        posterUrl: String?,
        creatorOrStudio: String?,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): MediaItem

    suspend fun setBookUnitModeAtomic(
        mediaId: String,
        unitMode: BookTrackingUnit,
        nowEpochMillis: Long = System.currentTimeMillis(),
    )

    suspend fun updateMovieWatchedAtomic(
        mediaId: String,
        watched: Boolean,
        watchedAtEpochMillis: Long? = null,
        rewatchCount: Int? = null,
        nowEpochMillis: Long = System.currentTimeMillis(),
    )

    suspend fun startRewatchAtomic(
        mediaId: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
    )

    suspend fun removeMediaAtomic(mediaId: String): DeletedMediaSnapshot?

    suspend fun restoreDeletedMediaAtomic(snapshot: DeletedMediaSnapshot)

    suspend fun seedShowcaseLibraryIfEmpty(
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): Boolean
}
