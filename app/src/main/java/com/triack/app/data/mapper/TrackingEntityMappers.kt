package com.triack.app.data.mapper

import com.triack.app.data.local.MediaWithTracking
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.TrackingLogItem
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.TrackingStatus
import kotlinx.collections.immutable.toImmutableList

fun MediaEntity.toDomain(): MediaItem =
    MediaItem(
        id = id,
        externalId = externalId,
        source = source,
        mediaType = mediaType,
        title = title,
        originalTitle = originalTitle,
        synopsis = synopsis,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        totalUnits = totalUnits,
        totalPages = totalPages,
        totalSeasons = totalSeasons,
        unitRuntimeMinutes = unitRuntimeMinutes,
        genres = genres.toImmutableList(),
        averageRating = averageRating,
        creatorOrStudio = MediaNormalizer.sanitizeCreator(creatorOrStudio),
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun MediaItem.toEntity(): MediaEntity =
    MediaEntity(
        id = id,
        externalId = externalId,
        source = source,
        mediaType = mediaType,
        title = title,
        originalTitle = originalTitle,
        synopsis = synopsis,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        totalUnits = totalUnits,
        totalPages = totalPages,
        totalSeasons = totalSeasons,
        unitRuntimeMinutes = unitRuntimeMinutes,
        genres = genres,
        averageRating = averageRating,
        creatorOrStudio = MediaNormalizer.sanitizeCreator(creatorOrStudio),
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun TrackingStatusEntity.toDomain(): TrackingStatus =
    TrackingStatus(
        mediaId = mediaId,
        state = state,
        currentUnit = currentUnit,
        currentSeason = currentSeason,
        bookUnitMode = bookUnitMode,
        rewatchCount = rewatchCount,
        userRating = userRating,
        isPinned = isPinned,
        notes = notes,
        startedAtEpochMillis = startedAtEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        lastInteractedAtEpochMillis = lastInteractedAtEpochMillis,
    )

fun TrackingStatus.toEntity(): TrackingStatusEntity =
    TrackingStatusEntity(
        mediaId = mediaId,
        state = state,
        currentUnit = currentUnit,
        currentSeason = currentSeason,
        bookUnitMode = bookUnitMode,
        rewatchCount = rewatchCount,
        userRating = userRating,
        isPinned = isPinned,
        notes = notes,
        startedAtEpochMillis = startedAtEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        lastInteractedAtEpochMillis = lastInteractedAtEpochMillis,
    )

fun TrackingLogEntity.toDomain(): TrackingLogItem =
    TrackingLogItem(
        id = id,
        mediaId = mediaId,
        unitNumber = unitNumber,
        seasonNumber = seasonNumber,
        unitsDelta = unitsDelta,
        runtimeMinutesSnapshot = runtimeMinutesSnapshot,
        loggedAtEpochMillis = loggedAtEpochMillis,
    )

fun MediaWithTracking.toBundle(
    loggedUnits: List<Int> = emptyList(),
    recentLogs: List<TrackingLogEntity> = emptyList(),
): MediaDetailBundle {
    val domainMedia = media.toDomain()
    val domainStatus = tracking?.toDomain() ?: TrackingStatus(
        mediaId = domainMedia.id,
        state = TrackingState.PLANNING,
        currentUnit = 0,
        currentSeason = 1,
        lastInteractedAtEpochMillis = domainMedia.createdAtEpochMillis,
    )
    return MediaDetailBundle(
        media = domainMedia,
        status = domainStatus,
        loggedUnits = loggedUnits.distinct().toImmutableList(),
        recentLogs = recentLogs.map { it.toDomain() }.toImmutableList(),
    )
}
