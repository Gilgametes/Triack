package com.triack.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class MediaItem(
    val id: String,
    val externalId: String,
    val source: MediaSource,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String? = null,
    val synopsis: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: Int? = null,
    val totalUnits: Int? = null,
    val totalSeasons: Int? = null,
    val unitRuntimeMinutes: Int = 24,
    val genres: ImmutableList<String> = persistentListOf(),
    val averageRating: Double? = null,
    val creatorOrStudio: String? = null,
    val createdAtEpochMillis: Long = 0L,
)

@Immutable
data class TrackingStatus(
    val mediaId: String,
    val state: TrackingState = TrackingState.PLANNING,
    val currentUnit: Int = 0,
    val currentSeason: Int = 1,
    val rewatchCount: Int = 0,
    val userRating: Float? = null,
    val isPinned: Boolean = false,
    val notes: String = "",
    val startedAtEpochMillis: Long? = null,
    val completedAtEpochMillis: Long? = null,
    val lastInteractedAtEpochMillis: Long = 0L,
)

@Immutable
data class TrackingLogItem(
    val id: Long,
    val mediaId: String,
    val unitNumber: Int,
    val seasonNumber: Int,
    val unitsDelta: Int,
    val runtimeMinutesSnapshot: Int,
    val loggedAtEpochMillis: Long,
)

@Immutable
data class MediaDetailBundle(
    val media: MediaItem,
    val status: TrackingStatus,
    val loggedUnits: ImmutableList<Int> = persistentListOf(),
    val recentLogs: ImmutableList<TrackingLogItem> = persistentListOf(),
) {
    val progressFraction: Float
        get() {
            val total = media.totalUnits ?: return if (status.currentUnit > 0) 0.5f else 0f
            if (total <= 0) return 0f
            return (status.currentUnit.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    val nextUnitNumber: Int
        get() {
            val candidate = status.currentUnit + 1
            val max = media.totalUnits
            return if (max != null) candidate.coerceAtMost(max) else candidate
        }

    val isAtFinalUnit: Boolean
        get() = media.totalUnits != null && status.currentUnit >= media.totalUnits
}

@Immutable
data class TrackingActionSnapshot(
    val mediaId: String,
    val previousStatus: TrackingStatus,
    val insertedLogIds: ImmutableList<Long>,
    val markedUnitsCount: Int,
    val newCurrentUnit: Int,
    val newState: TrackingState,
    val didComplete: Boolean,
)
