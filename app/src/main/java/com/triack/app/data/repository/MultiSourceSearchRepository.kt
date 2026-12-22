package com.triack.app.data.repository

import com.apollographql.apollo.ApolloClient
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.local.dao.SearchCacheDao
import com.triack.app.data.local.entity.SearchCacheEntity
import com.triack.app.data.local.model.CachedSearchItemDto
import com.triack.app.data.remote.anilist.graphql.SearchAniListMediaQuery
import com.triack.app.data.remote.anilist.graphql.type.MediaType as AniListMediaType
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.SourceSearchSection
import com.triack.app.domain.model.SourceStatusState
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.SecureKeyStore
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Singleton
class MultiSourceSearchRepository @Inject constructor(
    private val tmdbApiService: TmdbApiService,
    private val metronApiService: MetronApiService,
    private val apolloClient: ApolloClient,
    private val searchCacheDao: SearchCacheDao,
    private val secureKeyStore: SecureKeyStore,
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UnifiedSearchRepository {

    override fun searchAllSources(query: String): Flow<UnifiedSearchBundle> = flow {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            emit(UnifiedSearchBundle(query = trimmed, sections = persistentListOf()))
            return@flow
        }

        val normalized = trimmed.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        searchCacheDao.evictExpired(now)

        val credentials = secureKeyStore.credentialsFlow.value

        val sections = coroutineScope {
            val aniListDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.ANILIST,
                    sectionTitle = "Anime, Manga & Manhwa · AniList",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = true,
                    missingMessage = "",
                ) {
                    queryAniList(trimmed)
                }
            }

            val tmdbDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.TMDB,
                    sectionTitle = "Cinema & Television · TMDB",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = credentials.hasTmdbKey,
                    missingMessage = "Add a TMDB API key in Vault to enable Film & TV search.",
                ) {
                    queryTmdb(trimmed)
                }
            }

            val metronDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.METRON,
                    sectionTitle = "Western Comics · Metron",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = credentials.hasMetronCredentials,
                    missingMessage = "Add Metron credentials in Vault to enable Comics search.",
                ) {
                    queryMetron(trimmed)
                }
            }

            listOf(
                aniListDeferred.await(),
                tmdbDeferred.await(),
                metronDeferred.await(),
            ).toImmutableList()
        }

        emit(UnifiedSearchBundle(query = trimmed, sections = sections))
    }.flowOn(ioDispatcher)

    override suspend fun importSearchResult(result: UnifiedSearchResult): MediaItem =
        mediaTrackingRepository.saveOrImportMedia(
            media = result.toMediaItem(),
            initialState = TrackingState.PLANNING,
        )

    override suspend fun clearExpiredSearchCache() {
        searchCacheDao.evictExpired(System.currentTimeMillis())
    }

    private suspend fun fetchWithRoomCache(
        source: MediaSource,
        sectionTitle: String,
        normalizedQuery: String,
        nowEpochMillis: Long,
        hasCredentials: Boolean,
        missingMessage: String,
        networkFetch: suspend () -> List<UnifiedSearchResult>,
    ): SourceSearchSection {
        val cacheKey = "${source.name}:$normalizedQuery"
        val cachedEntry = runSuspendCatching {
            searchCacheDao.getFreshEntry(cacheKey = cacheKey, nowEpochMillis = nowEpochMillis)
        }.getOrNull()

        if (cachedEntry != null) {
            val decoded = decodeCachePayload(cachedEntry.payloadJson)
            if (decoded != null) {
                return SourceSearchSection(
                    source = source,
                    title = sectionTitle,
                    results = decoded.toImmutableList(),
                    status = SourceStatusState.FROM_CACHE,
                    message = "Cached (24h TTL)",
                )
            }
        }

        if (!hasCredentials) {
            return SourceSearchSection(
                source = source,
                title = sectionTitle,
                results = persistentListOf(),
                status = SourceStatusState.MISSING_CREDENTIALS,
                message = missingMessage,
            )
        }

        return try {
            val remoteResults = networkFetch()
            persistToCache(
                cacheKey = cacheKey,
                source = source,
                normalizedQuery = normalizedQuery,
                items = remoteResults,
                nowEpochMillis = nowEpochMillis,
            )
            SourceSearchSection(
                source = source,
                title = sectionTitle,
                results = remoteResults.toImmutableList(),
                status = SourceStatusState.READY,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (throwable: Throwable) {
            SourceSearchSection(
                source = source,
                title = sectionTitle,
                results = persistentListOf(),
                status = SourceStatusState.ERROR,
                message = throwable.message ?: "${source.displayName} request unavailable",
            )
        }
    }

    private suspend fun queryAniList(query: String): List<UnifiedSearchResult> {
        val response = apolloClient.query(
            SearchAniListMediaQuery(search = query, perPage = 12),
        ).execute()

        if (response.hasErrors() && response.data == null) {
            val message = response.errors?.firstOrNull()?.message ?: "AniList GraphQL error"
            throw IllegalStateException(message)
        }

        val mediaList = response.data?.Page?.media.orEmpty().filterNotNull()
        return mediaList.map { media ->
            val resolvedType = when {
                media.type == AniListMediaType.ANIME &&
                    media.countryOfOrigin.equals("CN", ignoreCase = true) -> MediaType.DONGHUA
                media.type == AniListMediaType.ANIME -> MediaType.ANIME
                media.type == AniListMediaType.MANGA &&
                    media.countryOfOrigin.equals("KR", ignoreCase = true) -> MediaType.MANHWA
                media.type == AniListMediaType.MANGA -> MediaType.MANGA
                else -> MediaType.OTHER
            }
            val displayTitle = media.title?.english?.takeIf { it.isNotBlank() }
                ?: media.title?.userPreferred?.takeIf { it.isNotBlank() }
                ?: media.title?.romaji
                ?: "Untitled"

            val unitCount = if (media.type == AniListMediaType.ANIME) media.episodes else media.chapters
            val runtimeEstimate = when (resolvedType) {
                MediaType.MOVIE -> 105
                MediaType.ANIME, MediaType.DONGHUA -> 24
                MediaType.MANHWA -> 8
                else -> 12
            }

            UnifiedSearchResult(
                id = "anilist_${resolvedType.name.lowercase(Locale.US)}_${media.id}",
                externalId = media.id.toString(),
                source = MediaSource.ANILIST,
                mediaType = resolvedType,
                title = displayTitle,
                originalTitle = media.title?.native,
                synopsis = media.description?.replace(HTML_STRIP_REGEX, "")?.trim().orEmpty(),
                posterUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
                backdropUrl = media.bannerImage,
                releaseYear = media.seasonYear,
                totalUnits = unitCount,
                totalSeasons = 1,
                unitRuntimeMinutes = runtimeEstimate,
                genres = media.genres.orEmpty().filterNotNull().take(4).toImmutableList(),
                averageRating = media.averageScore?.let { it / 10.0 },
                creatorOrStudio = media.studios?.nodes.orEmpty().firstOrNull()?.name,
            )
        }
    }

    private suspend fun queryTmdb(query: String): List<UnifiedSearchResult> {
        val response = tmdbApiService.searchMulti(query = query)
        return response.results
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .take(12)
            .map { dto ->
                val isMovie = dto.mediaType == "movie"
                val type = if (isMovie) MediaType.MOVIE else MediaType.TV
                val resolvedTitle = (if (isMovie) dto.title else dto.name)?.takeIf { it.isNotBlank() }
                    ?: dto.originalTitle
                    ?: dto.originalName
                    ?: "Untitled"
                val dateRaw = if (isMovie) dto.releaseDate else dto.firstAirDate
                val year = dateRaw?.take(4)?.toIntOrNull()

                UnifiedSearchResult(
                    id = "tmdb_${type.name.lowercase(Locale.US)}_${dto.id}",
                    externalId = dto.id.toString(),
                    source = MediaSource.TMDB,
                    mediaType = type,
                    title = resolvedTitle,
                    originalTitle = if (isMovie) dto.originalTitle else dto.originalName,
                    synopsis = dto.overview.orEmpty(),
                    posterUrl = dto.posterPath?.let { "$TMDB_IMAGE_BASE$it" },
                    backdropUrl = dto.backdropPath?.let { "$TMDB_BACKDROP_BASE$it" },
                    releaseYear = year,
                    totalUnits = if (isMovie) 1 else null,
                    totalSeasons = if (isMovie) 1 else null,
                    unitRuntimeMinutes = if (isMovie) 120 else 45,
                    genres = dto.genreIds.mapNotNull(::resolveTmdbGenreLabel).take(4).toImmutableList(),
                    averageRating = dto.voteAverage?.takeIf { it > 0.0 },
                    creatorOrStudio = "TMDB",
                )
            }
    }

    private suspend fun queryMetron(query: String): List<UnifiedSearchResult> {
        val response = metronApiService.searchSeries(name = query)
        return response.results.take(12).map { dto ->
            UnifiedSearchResult(
                id = "metron_comic_${dto.id}",
                externalId = dto.id.toString(),
                source = MediaSource.METRON,
                mediaType = MediaType.COMIC,
                title = dto.seriesName,
                posterUrl = dto.imageUrl,
                releaseYear = dto.yearBegan,
                totalUnits = dto.issueCount,
                totalSeasons = dto.volume ?: 1,
                unitRuntimeMinutes = 15,
                genres = persistentListOf("Comics"),
                creatorOrStudio = dto.publisher?.name ?: "Metron",
            )
        }
    }

    private suspend fun persistToCache(
        cacheKey: String,
        source: MediaSource,
        normalizedQuery: String,
        items: List<UnifiedSearchResult>,
        nowEpochMillis: Long,
    ) {
        val dtos = items.map { item ->
            CachedSearchItemDto(
                id = item.id,
                externalId = item.externalId,
                sourceName = item.source.name,
                mediaTypeName = item.mediaType.name,
                title = item.title,
                originalTitle = item.originalTitle,
                synopsis = item.synopsis,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                releaseYear = item.releaseYear,
                totalUnits = item.totalUnits,
                totalSeasons = item.totalSeasons,
                unitRuntimeMinutes = item.unitRuntimeMinutes,
                genres = item.genres,
                averageRating = item.averageRating,
                creatorOrStudio = item.creatorOrStudio,
            )
        }
        val serialized = json.encodeToString(ListSerializer(CachedSearchItemDto.serializer()), dtos)
        searchCacheDao.upsertEntry(
            SearchCacheEntity(
                cacheKey = cacheKey,
                source = source,
                normalizedQuery = normalizedQuery,
                payloadJson = serialized,
                cachedAtEpochMillis = nowEpochMillis,
                expiresAtEpochMillis = nowEpochMillis + CACHE_TTL_MILLIS,
            ),
        )
    }

    private fun decodeCachePayload(payloadJson: String): List<UnifiedSearchResult>? =
        runCatching {
            val dtos = json.decodeFromString(
                ListSerializer(CachedSearchItemDto.serializer()),
                payloadJson,
            )
            dtos.map { dto ->
                UnifiedSearchResult(
                    id = dto.id,
                    externalId = dto.externalId,
                    source = dto.resolveSource(),
                    mediaType = dto.resolveMediaType(),
                    title = dto.title,
                    originalTitle = dto.originalTitle,
                    synopsis = dto.synopsis,
                    posterUrl = dto.posterUrl,
                    backdropUrl = dto.backdropUrl,
                    releaseYear = dto.releaseYear,
                    totalUnits = dto.totalUnits,
                    totalSeasons = dto.totalSeasons,
                    unitRuntimeMinutes = dto.unitRuntimeMinutes,
                    genres = dto.genres.toImmutableList(),
                    averageRating = dto.averageRating,
                    creatorOrStudio = dto.creatorOrStudio,
                    fromCache = true,
                )
            }
        }.getOrNull()

    private fun resolveTmdbGenreLabel(genreId: Int): String? =
        when (genreId) {
            12 -> "Adventure"
            14 -> "Fantasy"
            16 -> "Animation"
            18 -> "Drama"
            27 -> "Horror"
            28 -> "Action"
            35 -> "Comedy"
            36 -> "History"
            53 -> "Thriller"
            80 -> "Crime"
            99 -> "Documentary"
            878 -> "Sci-Fi"
            9648 -> "Mystery"
            10749 -> "Romance"
            10751 -> "Family"
            10759 -> "Action"
            10765 -> "Sci-Fi & Fantasy"
            else -> null
        }

    private companion object {
        val CACHE_TTL_MILLIS = TimeUnit.HOURS.toMillis(24)
        val HTML_STRIP_REGEX = Regex("<[^>]*>")
        const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
        const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
    }
}
