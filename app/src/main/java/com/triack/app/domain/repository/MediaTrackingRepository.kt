package com.triack.app.domain.repository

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

    suspend fun startRewatchAtomic(
        mediaId: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
    )

    suspend fun seedShowcaseLibraryIfEmpty(
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): Boolean
}
