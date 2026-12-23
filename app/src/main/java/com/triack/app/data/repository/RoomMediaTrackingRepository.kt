package com.triack.app.data.repository

import androidx.room.withTransaction
import com.triack.app.core.di.DefaultDispatcher
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.local.TrackingDao
import com.triack.app.data.local.TriackDatabase
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity
import com.triack.app.data.mapper.toBundle
import com.triack.app.data.mapper.toDomain
import com.triack.app.data.mapper.toEntity
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.DeletedMediaSnapshot
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.TrackingStatus
import com.triack.app.domain.repository.MediaTrackingRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class RoomMediaTrackingRepository @Inject constructor(
    private val database: TriackDatabase,
    private val trackingDao: TrackingDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : MediaTrackingRepository {

    override fun observeTrackedLibrary(): Flow<ImmutableList<MediaDetailBundle>> =
        trackingDao.observeTrackedLibrary()
            .map { rows -> rows.map { it.toBundle() }.toImmutableList() }
            .flowOn(defaultDispatcher)

    override fun observeMediaDetail(mediaId: String): Flow<MediaDetailBundle?> =
        combine(
            trackingDao.observeMediaWithTracking(mediaId),
            trackingDao.observeLoggedUnitsForMedia(mediaId),
            trackingDao.observeLogsForMedia(mediaId, limit = 40),
        ) { mediaWithTracking, loggedUnits, recentLogs ->
            mediaWithTracking?.toBundle(
                loggedUnits = loggedUnits,
                recentLogs = recentLogs,
            )
        }.flowOn(defaultDispatcher)

    override suspend fun saveOrImportMedia(
        media: MediaItem,
        initialState: TrackingState,
        nowEpochMillis: Long,
    ): MediaItem = withContext(ioDispatcher) {
        database.withTransaction {
            val existingMedia = trackingDao.getMediaById(media.id)
            val resolvedCreated = existingMedia?.createdAtEpochMillis
                ?: media.createdAtEpochMillis.takeIf { it > 0L }
                ?: nowEpochMillis
            val entity = media.copy(createdAtEpochMillis = resolvedCreated).toEntity()
            trackingDao.upsertMedia(entity)

            if (trackingDao.getTrackingStatusByMediaId(media.id) == null) {
                trackingDao.upsertTrackingStatus(
                    TrackingStatusEntity(
                        mediaId = media.id,
                        state = initialState,
                        currentUnit = 0,
                        currentSeason = 1,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                )
            }
            entity.toDomain()
        }
    }

    override suspend fun advanceTrackingAtomic(
        mediaId: String,
        targetUnit: Int,
        seasonNumber: Int,
        nowEpochMillis: Long,
    ): TrackingActionSnapshot = withContext(ioDispatcher) {
        database.withTransaction {
            val media = requireNotNull(trackingDao.getMediaById(mediaId)) {
                "Media not found for id=$mediaId"
            }
            val currentEntity = trackingDao.getTrackingStatusByMediaId(mediaId)
                ?: TrackingStatusEntity(
                    mediaId = mediaId,
                    state = TrackingState.PLANNING,
                    currentUnit = 0,
                    currentSeason = 1,
                    lastInteractedAtEpochMillis = nowEpochMillis,
                )
            val previousStatus = currentEntity.toDomain()

            val effectiveMaxUnits = if (
                media.mediaType == MediaType.BOOK &&
                currentEntity.bookUnitMode == com.triack.app.domain.model.BookTrackingUnit.PAGES
            ) {
                media.totalPages ?: media.totalUnits
            } else {
                media.totalUnits
            }

            val clampedUnit = effectiveMaxUnits?.let { maxUnits ->
                targetUnit.coerceIn(0, maxUnits)
            } ?: targetUnit.coerceAtLeast(0)

            val safeSeason = seasonNumber.coerceIn(1, media.totalSeasons ?: 999)
            val deltaUnits = (clampedUnit - currentEntity.currentUnit).coerceAtLeast(0)

            val insertedLogIds = if (deltaUnits > 0) {
                val startUnit = currentEntity.currentUnit + 1
                val logs = (startUnit..clampedUnit).map { unitIdx ->
                    TrackingLogEntity(
                        mediaId = mediaId,
                        unitNumber = unitIdx,
                        seasonNumber = safeSeason,
                        unitsDelta = 1,
                        runtimeMinutesSnapshot = media.unitRuntimeMinutes.coerceAtLeast(1),
                        loggedAtEpochMillis = nowEpochMillis,
                    )
                }
                trackingDao.insertLogs(logs).toImmutableList()
            } else {
                if (clampedUnit < currentEntity.currentUnit) {
                    trackingDao.deleteLogsAboveUnit(mediaId, clampedUnit)
                }
                persistentListOf()
            }

            val didComplete = effectiveMaxUnits != null && clampedUnit >= effectiveMaxUnits
            val nextState = when {
                didComplete -> TrackingState.COMPLETED
                clampedUnit > 0 && currentEntity.state == TrackingState.PLANNING -> TrackingState.IN_PROGRESS
                clampedUnit < (effectiveMaxUnits ?: Int.MAX_VALUE) &&
                    currentEntity.state == TrackingState.COMPLETED -> TrackingState.IN_PROGRESS
                else -> currentEntity.state
            }

            val nextEntity = currentEntity.copy(
                state = nextState,
                currentUnit = clampedUnit,
                currentSeason = safeSeason,
                rewatchCount = if (
                    didComplete &&
                    currentEntity.state == TrackingState.REWATCHING
                ) {
                    currentEntity.rewatchCount + 1
                } else {
                    currentEntity.rewatchCount
                },
                startedAtEpochMillis = currentEntity.startedAtEpochMillis
                    ?: nowEpochMillis.takeIf { clampedUnit > 0 },
                completedAtEpochMillis = if (didComplete) nowEpochMillis else null,
                lastInteractedAtEpochMillis = nowEpochMillis,
            )
            trackingDao.upsertTrackingStatus(nextEntity)

            TrackingActionSnapshot(
                mediaId = mediaId,
                previousStatus = previousStatus,
                insertedLogIds = insertedLogIds,
                markedUnitsCount = deltaUnits,
                newCurrentUnit = clampedUnit,
                newState = nextState,
                didComplete = didComplete,
            )
        }
    }

    override suspend fun markRangeAtomic(
        mediaId: String,
        fromUnitInclusive: Int,
        toUnitInclusive: Int,
        seasonNumber: Int,
        nowEpochMillis: Long,
    ): TrackingActionSnapshot = withContext(ioDispatcher) {
        database.withTransaction {
            val media = requireNotNull(trackingDao.getMediaById(mediaId)) {
                "Media not found for id=$mediaId"
            }
            val currentEntity = trackingDao.getTrackingStatusByMediaId(mediaId)
                ?: TrackingStatusEntity(
                    mediaId = mediaId,
                    state = TrackingState.PLANNING,
                    currentUnit = 0,
                    currentSeason = 1,
                    lastInteractedAtEpochMillis = nowEpochMillis,
                )
            val previousStatus = currentEntity.toDomain()

            val effectiveMaxUnits = if (
                media.mediaType == MediaType.BOOK &&
                currentEntity.bookUnitMode == com.triack.app.domain.model.BookTrackingUnit.PAGES
            ) {
                media.totalPages ?: media.totalUnits
            } else {
                media.totalUnits
            }

            val low = minOf(fromUnitInclusive, toUnitInclusive).coerceAtLeast(1)
            val upperLimit = effectiveMaxUnits ?: maxOf(fromUnitInclusive, toUnitInclusive)
            val high = maxOf(fromUnitInclusive, toUnitInclusive).coerceAtMost(upperLimit)

            val rangeLogs = if (high >= low) {
                (low..high).map { unitNum ->
                    TrackingLogEntity(
                        mediaId = mediaId,
                        unitNumber = unitNum,
                        seasonNumber = seasonNumber.coerceAtLeast(1),
                        unitsDelta = 1,
                        runtimeMinutesSnapshot = media.unitRuntimeMinutes.coerceAtLeast(1),
                        loggedAtEpochMillis = nowEpochMillis,
                    )
                }
            } else {
                emptyList()
            }

            val insertedIds = if (rangeLogs.isNotEmpty()) {
                trackingDao.insertLogs(rangeLogs).toImmutableList()
            } else {
                persistentListOf()
            }

            val newCurrent = maxOf(currentEntity.currentUnit, high)
                .let { effectiveMaxUnits?.let { total -> it.coerceAtMost(total) } ?: it }
            val didComplete = effectiveMaxUnits != null && newCurrent >= effectiveMaxUnits
            val nextState = when {
                didComplete -> TrackingState.COMPLETED
                newCurrent > 0 && currentEntity.state == TrackingState.PLANNING -> TrackingState.IN_PROGRESS
                else -> currentEntity.state
            }

            val updated = currentEntity.copy(
                state = nextState,
                currentUnit = newCurrent,
                currentSeason = seasonNumber.coerceAtLeast(1),
                startedAtEpochMillis = currentEntity.startedAtEpochMillis ?: nowEpochMillis,
                completedAtEpochMillis = if (didComplete) nowEpochMillis else currentEntity.completedAtEpochMillis,
                lastInteractedAtEpochMillis = nowEpochMillis,
            )
            trackingDao.upsertTrackingStatus(updated)

            TrackingActionSnapshot(
                mediaId = mediaId,
                previousStatus = previousStatus,
                insertedLogIds = insertedIds,
                markedUnitsCount = rangeLogs.size,
                newCurrentUnit = newCurrent,
                newState = nextState,
                didComplete = didComplete,
            )
        }
    }

    override suspend fun toggleEpisodeUnitAtomic(
        mediaId: String,
        unitNumber: Int,
        seasonNumber: Int,
        markUpToHere: Boolean,
        nowEpochMillis: Long,
    ): TrackingActionSnapshot {
        if (markUpToHere) {
            return markRangeAtomic(
                mediaId = mediaId,
                fromUnitInclusive = 1,
                toUnitInclusive = unitNumber,
                seasonNumber = seasonNumber,
                nowEpochMillis = nowEpochMillis,
            )
        }
        return withContext(ioDispatcher) {
            database.withTransaction {
                val media = requireNotNull(trackingDao.getMediaById(mediaId)) {
                    "Media not found for id=$mediaId"
                }
                val currentEntity = trackingDao.getTrackingStatusByMediaId(mediaId)
                    ?: TrackingStatusEntity(
                        mediaId = mediaId,
                        state = TrackingState.PLANNING,
                        currentUnit = 0,
                        currentSeason = 1,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    )
                val previousStatus = currentEntity.toDomain()
                val existingLogs = trackingDao.getLogsForMediaOnce(mediaId)
                val existingUnitLogs = existingLogs.filter { it.unitNumber == unitNumber }
                val isCurrentlyDone = unitNumber <= currentEntity.currentUnit || existingUnitLogs.isNotEmpty()

                if (isCurrentlyDone) {
                    trackingDao.deleteLogsForUnit(mediaId, unitNumber)
                    val remainingMax = existingLogs
                        .filter { it.unitNumber != unitNumber }
                        .maxOfOrNull { it.unitNumber }
                        ?: 0
                    val nextCurrent = if (unitNumber <= currentEntity.currentUnit) {
                        maxOf(remainingMax, (unitNumber - 1).coerceAtLeast(0))
                            .coerceAtMost((currentEntity.currentUnit - 1).coerceAtLeast(0))
                    } else {
                        currentEntity.currentUnit
                    }
                    val nextState = when {
                        nextCurrent == 0 -> TrackingState.PLANNING
                        currentEntity.state == TrackingState.COMPLETED -> TrackingState.IN_PROGRESS
                        else -> currentEntity.state
                    }
                    trackingDao.upsertTrackingStatus(
                        currentEntity.copy(
                            state = nextState,
                            currentUnit = nextCurrent,
                            currentSeason = seasonNumber.coerceAtLeast(1),
                            completedAtEpochMillis = if (nextState == TrackingState.COMPLETED) {
                                currentEntity.completedAtEpochMillis
                            } else {
                                null
                            },
                            lastInteractedAtEpochMillis = nowEpochMillis,
                        ),
                    )
                    TrackingActionSnapshot(
                        mediaId = mediaId,
                        previousStatus = previousStatus,
                        insertedLogIds = persistentListOf(),
                        markedUnitsCount = 0,
                        newCurrentUnit = nextCurrent,
                        newState = nextState,
                        didComplete = false,
                    )
                } else {
                    val inserted = trackingDao.insertLogs(
                        listOf(
                            TrackingLogEntity(
                                mediaId = mediaId,
                                unitNumber = unitNumber,
                                seasonNumber = seasonNumber.coerceAtLeast(1),
                                unitsDelta = 1,
                                runtimeMinutesSnapshot = media.unitRuntimeMinutes.coerceAtLeast(1),
                                loggedAtEpochMillis = nowEpochMillis,
                            ),
                        ),
                    ).toImmutableList()

                    val effectiveMax = if (
                        media.mediaType == MediaType.BOOK &&
                        currentEntity.bookUnitMode == BookTrackingUnit.PAGES
                    ) {
                        media.totalPages ?: media.totalUnits
                    } else {
                        media.totalUnits
                    }
                    val newCurrent = maxOf(currentEntity.currentUnit, unitNumber)
                        .let { effectiveMax?.let { cap -> it.coerceAtMost(cap) } ?: it }
                    val didComplete = effectiveMax != null && newCurrent >= effectiveMax
                    val nextState = when {
                        didComplete -> TrackingState.COMPLETED
                        newCurrent > 0 && currentEntity.state == TrackingState.PLANNING -> TrackingState.IN_PROGRESS
                        else -> currentEntity.state
                    }
                    trackingDao.upsertTrackingStatus(
                        currentEntity.copy(
                            state = nextState,
                            currentUnit = newCurrent,
                            currentSeason = seasonNumber.coerceAtLeast(1),
                            startedAtEpochMillis = currentEntity.startedAtEpochMillis ?: nowEpochMillis,
                            completedAtEpochMillis = if (didComplete) nowEpochMillis else currentEntity.completedAtEpochMillis,
                            lastInteractedAtEpochMillis = nowEpochMillis,
                        ),
                    )
                    TrackingActionSnapshot(
                        mediaId = mediaId,
                        previousStatus = previousStatus,
                        insertedLogIds = inserted,
                        markedUnitsCount = 1,
                        newCurrentUnit = newCurrent,
                        newState = nextState,
                        didComplete = didComplete,
                    )
                }
            }
        }
    }

    override suspend fun rollbackTrackingAtomic(snapshot: TrackingActionSnapshot) {
        withContext(ioDispatcher) {
            database.withTransaction {
                if (snapshot.insertedLogIds.isNotEmpty()) {
                    trackingDao.deleteLogsByIds(snapshot.insertedLogIds)
                }
                trackingDao.upsertTrackingStatus(snapshot.previousStatus.toEntity())
            }
        }
    }

    override suspend fun updateTrackingMetadataAtomic(
        mediaId: String,
        state: TrackingState?,
        userRating: Float?,
        clearUserRating: Boolean,
        isPinned: Boolean?,
        notes: String?,
        nowEpochMillis: Long,
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                val current = trackingDao.getTrackingStatusByMediaId(mediaId) ?: return@withTransaction
                val updated = current.copy(
                    state = state ?: current.state,
                    userRating = if (clearUserRating) null else (userRating ?: current.userRating),
                    isPinned = isPinned ?: current.isPinned,
                    notes = notes ?: current.notes,
                    lastInteractedAtEpochMillis = nowEpochMillis,
                )
                trackingDao.upsertTrackingStatus(updated)
            }
        }
    }

    override suspend fun updateMediaDetailsAtomic(
        mediaId: String,
        title: String,
        totalUnits: Int?,
        totalPages: Int?,
        totalSeasons: Int?,
        posterUrl: String?,
        creatorOrStudio: String?,
        nowEpochMillis: Long,
    ): MediaItem = withContext(ioDispatcher) {
        database.withTransaction {
            val current = requireNotNull(trackingDao.getMediaById(mediaId)) {
                "Media not found for id=$mediaId"
            }
            val updated = current.copy(
                title = title.trim().ifEmpty { current.title },
                totalUnits = totalUnits?.takeIf { it > 0 },
                totalPages = totalPages?.takeIf { it > 0 },
                totalSeasons = totalSeasons?.coerceAtLeast(1) ?: current.totalSeasons,
                posterUrl = posterUrl?.trim()?.takeIf { it.isNotEmpty() },
                creatorOrStudio = MediaNormalizer.sanitizeCreator(creatorOrStudio),
            )
            trackingDao.upsertMedia(updated)

            trackingDao.getTrackingStatusByMediaId(mediaId)?.let { status ->
                val effectiveCap = if (
                    updated.mediaType == MediaType.BOOK &&
                    status.bookUnitMode == BookTrackingUnit.PAGES
                ) {
                    updated.totalPages ?: updated.totalUnits
                } else {
                    updated.totalUnits
                }
                val clampedUnit = effectiveCap?.let { status.currentUnit.coerceAtMost(it) } ?: status.currentUnit
                val didComplete = effectiveCap != null && clampedUnit >= effectiveCap
                val nextState = when {
                    didComplete -> TrackingState.COMPLETED
                    status.state == TrackingState.COMPLETED && effectiveCap != null && clampedUnit < effectiveCap ->
                        TrackingState.IN_PROGRESS
                    else -> status.state
                }
                trackingDao.upsertTrackingStatus(
                    status.copy(
                        currentUnit = clampedUnit,
                        state = nextState,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                )
            }
            updated.toDomain()
        }
    }

    override suspend fun setBookUnitModeAtomic(
        mediaId: String,
        unitMode: BookTrackingUnit,
        nowEpochMillis: Long,
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                val status = trackingDao.getTrackingStatusByMediaId(mediaId) ?: return@withTransaction
                val media = trackingDao.getMediaById(mediaId)
                val targetCap = if (unitMode == BookTrackingUnit.PAGES) {
                    media?.totalPages ?: media?.totalUnits
                } else {
                    media?.totalUnits
                }
                val clampedUnit = targetCap?.let { status.currentUnit.coerceAtMost(it) } ?: status.currentUnit
                trackingDao.upsertTrackingStatus(
                    status.copy(
                        bookUnitMode = unitMode,
                        currentUnit = clampedUnit,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                )
            }
        }
    }

    override suspend fun updateMovieWatchedAtomic(
        mediaId: String,
        watched: Boolean,
        watchedAtEpochMillis: Long?,
        rewatchCount: Int?,
        nowEpochMillis: Long,
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                val media = trackingDao.getMediaById(mediaId) ?: return@withTransaction
                val status = trackingDao.getTrackingStatusByMediaId(mediaId) ?: return@withTransaction
                val resolvedWatchedAt = watchedAtEpochMillis ?: status.completedAtEpochMillis ?: nowEpochMillis
                val resolvedRewatches = (rewatchCount ?: status.rewatchCount).coerceAtLeast(0)
                if (watched && trackingDao.getLogsForMediaOnce(mediaId).isEmpty()) {
                    trackingDao.insertLog(
                        TrackingLogEntity(
                            mediaId = mediaId,
                            unitNumber = 1,
                            seasonNumber = 1,
                            unitsDelta = 1,
                            runtimeMinutesSnapshot = media.unitRuntimeMinutes.coerceAtLeast(1),
                            loggedAtEpochMillis = resolvedWatchedAt,
                        ),
                    )
                } else if (!watched) {
                    trackingDao.deleteLogsAboveUnit(mediaId, 0)
                }
                trackingDao.upsertTrackingStatus(
                    status.copy(
                        state = if (watched) TrackingState.COMPLETED else TrackingState.PLANNING,
                        currentUnit = if (watched) (media.totalUnits ?: 1) else 0,
                        rewatchCount = resolvedRewatches,
                        startedAtEpochMillis = if (watched) (status.startedAtEpochMillis ?: resolvedWatchedAt) else null,
                        completedAtEpochMillis = if (watched) resolvedWatchedAt else null,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                )
            }
        }
    }

    override suspend fun removeMediaAtomic(mediaId: String): DeletedMediaSnapshot? =
        withContext(ioDispatcher) {
            database.withTransaction {
                val media = trackingDao.getMediaById(mediaId) ?: return@withTransaction null
                val status = trackingDao.getTrackingStatusByMediaId(mediaId)?.toDomain()
                    ?: TrackingStatus(mediaId = mediaId)
                val logs = trackingDao.getLogsForMediaOnce(mediaId).map { it.toDomain() }.toImmutableList()
                trackingDao.deleteMediaById(mediaId)
                DeletedMediaSnapshot(
                    media = media.toDomain(),
                    status = status,
                    logs = logs,
                )
            }
        }

    override suspend fun restoreDeletedMediaAtomic(snapshot: DeletedMediaSnapshot) {
        withContext(ioDispatcher) {
            database.withTransaction {
                trackingDao.upsertMedia(snapshot.media.toEntity())
                trackingDao.upsertTrackingStatus(snapshot.status.toEntity())
                if (snapshot.logs.isNotEmpty()) {
                    trackingDao.insertLogs(
                        snapshot.logs.map { log ->
                            TrackingLogEntity(
                                mediaId = log.mediaId,
                                unitNumber = log.unitNumber,
                                seasonNumber = log.seasonNumber,
                                unitsDelta = log.unitsDelta,
                                runtimeMinutesSnapshot = log.runtimeMinutesSnapshot,
                                loggedAtEpochMillis = log.loggedAtEpochMillis,
                            )
                        },
                    )
                }
            }
        }
    }

    override suspend fun startRewatchAtomic(
        mediaId: String,
        nowEpochMillis: Long,
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                val current = trackingDao.getTrackingStatusByMediaId(mediaId) ?: return@withTransaction
                val nextRewatches = if (current.state == TrackingState.COMPLETED) {
                    current.rewatchCount + 1
                } else {
                    current.rewatchCount
                }
                trackingDao.upsertTrackingStatus(
                    current.copy(
                        state = TrackingState.REWATCHING,
                        currentUnit = 0,
                        currentSeason = 1,
                        rewatchCount = nextRewatches,
                        completedAtEpochMillis = null,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                )
            }
        }
    }

    override suspend fun seedShowcaseLibraryIfEmpty(nowEpochMillis: Long): Boolean =
        withContext(ioDispatcher) {
            database.withTransaction {
                if (trackingDao.getMediaCount() > 0) {
                    return@withTransaction false
                }
                val dayMs = TimeUnit.DAYS.toMillis(1)
                val items = listOf(
                    MediaEntity(
                        id = "anilist_anime_154587",
                        externalId = "154587",
                        source = MediaSource.ANILIST,
                        mediaType = MediaType.ANIME,
                        title = "Frieren: Beyond Journey's End",
                        originalTitle = "葬送のフリーレン",
                        synopsis = "After a ten-year quest to defeat the Demon King, elven mage Frieren begins a reflective journey to understand mortality, memory, and the fleeting bonds forged along the road.",
                        posterUrl = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587-qQTzQnEJJ3oB.jpg",
                        backdropUrl = "https://s4.anilist.co/file/anilistcdn/media/anime/banner/154587-ivXNJ23SM1xB.jpg",
                        releaseYear = 2023,
                        totalUnits = 28,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 24,
                        genres = listOf("Adventure", "Drama", "Fantasy"),
                        averageRating = 9.3,
                        creatorOrStudio = "Madhouse",
                        createdAtEpochMillis = nowEpochMillis - 12 * dayMs,
                    ),
                    MediaEntity(
                        id = "tmdb_tv_95396",
                        externalId = "95396",
                        source = MediaSource.TMDB,
                        mediaType = MediaType.TV,
                        title = "Severance",
                        originalTitle = "Severance",
                        synopsis = "Employees at Lumon Industries undergo a surgical procedure separating work memories from personal life while uncovering the company's inner workings.",
                        posterUrl = "https://static.tvmaze.com/uploads/images/original_untouched/548/1371406.jpg",
                        releaseYear = 2022,
                        totalUnits = 19,
                        totalSeasons = 2,
                        unitRuntimeMinutes = 52,
                        genres = listOf("Sci-Fi", "Mystery", "Thriller"),
                        averageRating = 8.8,
                        creatorOrStudio = "Red Hour / Apple TV+",
                        createdAtEpochMillis = nowEpochMillis - 10 * dayMs,
                    ),
                    MediaEntity(
                        id = "anilist_manga_30002",
                        externalId = "30002",
                        source = MediaSource.ANILIST,
                        mediaType = MediaType.MANGA,
                        title = "Berserk",
                        originalTitle = "ベルセルク",
                        synopsis = "Branded for sacrifice, Guts the Black Swordsman traverses a dark medieval world of apostles and fate armed only with iron resolve and the Dragonslayer.",
                        posterUrl = "https://s4.anilist.co/file/anilistcdn/media/manga/cover/large/bx30002-Cul4OeN7bYtn.jpg",
                        backdropUrl = "https://s4.anilist.co/file/anilistcdn/media/manga/banner/30002-3TuoSMl20fUX.jpg",
                        releaseYear = 1989,
                        totalUnits = 376,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 12,
                        genres = listOf("Dark Fantasy", "Action", "Drama"),
                        averageRating = 9.5,
                        creatorOrStudio = "Kentaro Miura",
                        createdAtEpochMillis = nowEpochMillis - 8 * dayMs,
                    ),
                    MediaEntity(
                        id = "anilist_manhwa_105398",
                        externalId = "105398",
                        source = MediaSource.ANILIST,
                        mediaType = MediaType.MANHWA,
                        title = "Solo Leveling",
                        originalTitle = "나 혼자만 레벨업",
                        synopsis = "In a world connected to monster-filled dungeons by mysterious gates, the weakest hunter Sung Jinwoo awakens an enigmatic leveling system.",
                        posterUrl = "https://s4.anilist.co/file/anilistcdn/media/manga/cover/large/bx105398-b673Vt5ZSuz3.jpg",
                        backdropUrl = "https://s4.anilist.co/file/anilistcdn/media/manga/banner/105398-4UrEhdqZukrg.jpg",
                        releaseYear = 2018,
                        totalUnits = 200,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 8,
                        genres = listOf("Action", "Adventure", "Fantasy"),
                        averageRating = 8.7,
                        creatorOrStudio = "DUBU (REDICE Studio)",
                        createdAtEpochMillis = nowEpochMillis - 6 * dayMs,
                    ),
                    MediaEntity(
                        id = "tmdb_movie_693134",
                        externalId = "693134",
                        source = MediaSource.TMDB,
                        mediaType = MediaType.MOVIE,
                        title = "Dune: Part Two",
                        originalTitle = "Dune: Part Two",
                        synopsis = "Paul Atreides unites with the Fremen of Arrakis to wage war against House Harkonnen while wrestling with the prophetic shadow hanging over the desert.",
                        releaseYear = 2024,
                        totalUnits = 1,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 166,
                        genres = listOf("Sci-Fi", "Adventure", "Drama"),
                        averageRating = 8.5,
                        creatorOrStudio = "Denis Villeneuve",
                        createdAtEpochMillis = nowEpochMillis - 4 * dayMs,
                    ),
                    MediaEntity(
                        id = "metron_comic_4012",
                        externalId = "4012",
                        source = MediaSource.METRON,
                        mediaType = MediaType.COMIC,
                        title = "Saga",
                        originalTitle = "Saga",
                        synopsis = "Caught in a sprawling galactic war, two soldiers from rival species fight across fractured worlds to raise their newborn daughter.",
                        releaseYear = 2012,
                        totalUnits = 66,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 15,
                        genres = listOf("Sci-Fi", "Fantasy", "Drama"),
                        averageRating = 9.0,
                        creatorOrStudio = "Brian K. Vaughan & Fiona Staples",
                        createdAtEpochMillis = nowEpochMillis - 3 * dayMs,
                    ),
                    MediaEntity(
                        id = "openlibrary_book_OL24382373W",
                        externalId = "OL24382373W",
                        source = MediaSource.OPEN_LIBRARY,
                        mediaType = MediaType.BOOK,
                        title = "Project Hail Mary",
                        originalTitle = "Project Hail Mary",
                        synopsis = "A lone astronaut awakens from a coma millions of miles from Earth and must piece together scientific clues to save humanity from extinction.",
                        releaseYear = 2021,
                        totalUnits = 496,
                        totalPages = 496,
                        totalSeasons = 1,
                        unitRuntimeMinutes = 2,
                        genres = listOf("Sci-Fi", "Thriller"),
                        averageRating = 9.1,
                        creatorOrStudio = "Andy Weir",
                        createdAtEpochMillis = nowEpochMillis - 2 * dayMs,
                    ),
                )
                trackingDao.upsertMediaList(items)

                val statuses = listOf(
                    TrackingStatusEntity(
                        mediaId = "anilist_anime_154587",
                        state = TrackingState.IN_PROGRESS,
                        currentUnit = 16,
                        currentSeason = 1,
                        userRating = 9.5f,
                        isPinned = true,
                        startedAtEpochMillis = nowEpochMillis - 6 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis,
                    ),
                    TrackingStatusEntity(
                        mediaId = "tmdb_tv_95396",
                        state = TrackingState.IN_PROGRESS,
                        currentUnit = 11,
                        currentSeason = 2,
                        userRating = 9.0f,
                        isPinned = true,
                        startedAtEpochMillis = nowEpochMillis - 5 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis - dayMs,
                    ),
                    TrackingStatusEntity(
                        mediaId = "anilist_manga_30002",
                        state = TrackingState.IN_PROGRESS,
                        currentUnit = 94,
                        currentSeason = 1,
                        userRating = 9.8f,
                        isPinned = false,
                        startedAtEpochMillis = nowEpochMillis - 8 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                    ),
                    TrackingStatusEntity(
                        mediaId = "anilist_manhwa_105398",
                        state = TrackingState.IN_PROGRESS,
                        currentUnit = 62,
                        currentSeason = 1,
                        userRating = 8.6f,
                        isPinned = false,
                        startedAtEpochMillis = nowEpochMillis - 4 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis - 3 * dayMs,
                    ),
                    TrackingStatusEntity(
                        mediaId = "openlibrary_book_OL24382373W",
                        state = TrackingState.IN_PROGRESS,
                        currentUnit = 184,
                        currentSeason = 1,
                        bookUnitMode = com.triack.app.domain.model.BookTrackingUnit.PAGES,
                        userRating = 9.4f,
                        isPinned = false,
                        startedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis - dayMs,
                    ),
                    TrackingStatusEntity(
                        mediaId = "tmdb_movie_693134",
                        state = TrackingState.COMPLETED,
                        currentUnit = 1,
                        currentSeason = 1,
                        userRating = 9.2f,
                        isPinned = false,
                        startedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                        completedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                        lastInteractedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                    ),
                    TrackingStatusEntity(
                        mediaId = "metron_comic_4012",
                        state = TrackingState.PLANNING,
                        currentUnit = 0,
                        currentSeason = 1,
                        isPinned = false,
                        lastInteractedAtEpochMillis = nowEpochMillis - 3 * dayMs,
                    ),
                )
                trackingDao.upsertTrackingStatusList(statuses)

                val logs = buildList {
                    for (dayOffset in 0..6) {
                        val stamp = nowEpochMillis - dayOffset * dayMs
                        add(
                            TrackingLogEntity(
                                mediaId = "anilist_anime_154587",
                                unitNumber = 16 - dayOffset,
                                seasonNumber = 1,
                                unitsDelta = 1,
                                runtimeMinutesSnapshot = 24,
                                loggedAtEpochMillis = stamp,
                            ),
                        )
                        if (dayOffset % 2 == 0) {
                            add(
                                TrackingLogEntity(
                                    mediaId = "tmdb_tv_95396",
                                    unitNumber = 11 - (dayOffset / 2),
                                    seasonNumber = 2,
                                    unitsDelta = 1,
                                    runtimeMinutesSnapshot = 52,
                                    loggedAtEpochMillis = stamp - 3600_000L,
                                ),
                            )
                        }
                    }
                    add(
                        TrackingLogEntity(
                            mediaId = "tmdb_movie_693134",
                            unitNumber = 1,
                            seasonNumber = 1,
                            unitsDelta = 1,
                            runtimeMinutesSnapshot = 166,
                            loggedAtEpochMillis = nowEpochMillis - 2 * dayMs,
                        ),
                    )
                    for (ch in 88..94) {
                        add(
                            TrackingLogEntity(
                                mediaId = "anilist_manga_30002",
                                unitNumber = ch,
                                seasonNumber = 1,
                                unitsDelta = 1,
                                runtimeMinutesSnapshot = 12,
                                loggedAtEpochMillis = nowEpochMillis - ((94 - ch) * dayMs),
                            ),
                        )
                    }
                }
                trackingDao.insertLogs(logs)
                true
            }
        }
}
