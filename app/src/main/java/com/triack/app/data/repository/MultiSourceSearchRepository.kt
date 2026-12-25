package com.triack.app.data.repository

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.triack.app.BuildConfig
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.local.dao.SearchCacheDao
import com.triack.app.data.local.entity.SearchCacheEntity
import com.triack.app.data.local.model.CachedSearchItemDto
import com.triack.app.data.remote.anilist.graphql.SearchAniListMediaQuery
import com.triack.app.data.remote.anilist.graphql.type.MediaType as AniListMediaType
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.books.OpenLibraryApiService
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.SourceSearchSection
import com.triack.app.domain.model.SourceStatusState
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.SearchPageResult
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.presentation.search.SearchMediaCategory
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
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Singleton
class MultiSourceSearchRepository @Inject constructor(
    private val tmdbApiService: TmdbApiService,
    private val metronApiService: MetronApiService,
    private val openLibraryApiService: OpenLibraryApiService,
    private val googleBooksApiService: GoogleBooksApiService,
    private val apolloClient: ApolloClient,
    private val searchCacheDao: SearchCacheDao,
    private val secureKeyStore: SecureKeyStore,
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UnifiedSearchRepository {

    private fun hasEffectiveTmdbKey(): Boolean =
        secureKeyStore.credentialsFlow.value.hasTmdbKey || BuildConfig.TMDB_API_KEY.isNotBlank()

    override fun searchAllSources(query: String): Flow<UnifiedSearchBundle> = flow {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            emit(
                UnifiedSearchBundle(
                    query = trimmed,
                    sections = persistentListOf(),
                    unifiedResults = persistentListOf(),
                ),
            )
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
                    sectionTitle = "Anime, Manga & Donghua",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = true,
                    missingMessage = "",
                ) {
                    queryAniList(trimmed, page = 1)
                }
            }

            val tmdbDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.TMDB,
                    sectionTitle = "Movies & Television",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = hasEffectiveTmdbKey(),
                    missingMessage = "Connect your free TMDB key to search this category.",
                ) {
                    queryTmdb(trimmed, page = 1)
                }
            }

            val metronDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.METRON,
                    sectionTitle = "Comics",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = credentials.hasMetronCredentials,
                    missingMessage = "Connect your free Metron key to search this category.",
                ) {
                    queryMetron(trimmed, page = 1)
                }
            }

            val openLibraryDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.OPEN_LIBRARY,
                    sectionTitle = "Books",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = true,
                    missingMessage = "",
                ) {
                    queryOpenLibrary(trimmed, page = 1)
                }
            }

            val googleBooksDeferred = async {
                fetchWithRoomCache(
                    source = MediaSource.GOOGLE_BOOKS,
                    sectionTitle = "Books",
                    normalizedQuery = normalized,
                    nowEpochMillis = now,
                    hasCredentials = credentials.hasGoogleBooksKey,
                    missingMessage = "",
                ) {
                    queryGoogleBooks(trimmed, page = 1)
                }
            }

            listOf(
                aniListDeferred.await(),
                tmdbDeferred.await(),
                metronDeferred.await(),
                openLibraryDeferred.await(),
                googleBooksDeferred.await(),
            ).toImmutableList()
        }

        val unified = MediaNormalizer.deduplicateAndRank(
            query = trimmed,
            candidates = sections.flatMap { it.results },
        )

        emit(
            UnifiedSearchBundle(
                query = trimmed,
                sections = sections,
                unifiedResults = unified,
            ),
        )
    }.flowOn(ioDispatcher)

    override suspend fun searchCategoryPage(
        query: String,
        category: SearchMediaCategory,
        page: Int,
    ): Result<SearchPageResult> = withContext(ioDispatcher) {
        val trimmed = query.trim()
        val safePage = page.coerceAtLeast(1)
        if (trimmed.length < 2) {
            return@withContext Result.success(SearchPageResult(page = safePage, hasMore = false))
        }

        val normalized = "${trimmed.lowercase(Locale.US)}:p$safePage"
        val now = System.currentTimeMillis()
        val credentials = secureKeyStore.credentialsFlow.value

        runSuspendCatching {
            val needAniList = category in setOf(
                SearchMediaCategory.ALL,
                SearchMediaCategory.ANIME,
                SearchMediaCategory.MANGA,
                SearchMediaCategory.DONGHUA,
            )
            val needTmdb = hasEffectiveTmdbKey() && category in setOf(
                SearchMediaCategory.ALL,
                SearchMediaCategory.MOVIES,
                SearchMediaCategory.TV,
            )
            val needMetron = credentials.hasMetronCredentials && category in setOf(
                SearchMediaCategory.ALL,
                SearchMediaCategory.COMICS,
            )
            val needBooks = category in setOf(
                SearchMediaCategory.ALL,
                SearchMediaCategory.BOOKS,
            )

            val fetched = coroutineScope {
                val aniTask = if (needAniList) {
                    async {
                        runSuspendCatching {
                            queryAniListPage(trimmed, safePage)
                        }.getOrDefault(PagedResults(emptyList(), false))
                    }
                } else null

                val tmdbTask = if (needTmdb) {
                    async {
                        runSuspendCatching {
                            queryTmdbPage(trimmed, safePage)
                        }.getOrDefault(PagedResults(emptyList(), false))
                    }
                } else null

                val metronTask = if (needMetron) {
                    async {
                        runSuspendCatching {
                            queryMetronPage(trimmed, safePage)
                        }.getOrDefault(PagedResults(emptyList(), false))
                    }
                } else null

                val olTask = if (needBooks) {
                    async {
                        runSuspendCatching {
                            val list = queryOpenLibrary(trimmed, safePage)
                            PagedResults(list, list.size >= 15)
                        }.getOrDefault(PagedResults(emptyList(), false))
                    }
                } else null

                val googleTask = if (needBooks && credentials.hasGoogleBooksKey) {
                    async {
                        runSuspendCatching {
                            val list = queryGoogleBooks(trimmed, safePage)
                            PagedResults(list, list.size >= 12)
                        }.getOrDefault(PagedResults(emptyList(), false))
                    }
                } else null

                listOfNotNull(
                    aniTask?.await(),
                    tmdbTask?.await(),
                    metronTask?.await(),
                    olTask?.await(),
                    googleTask?.await(),
                )
            }

            val allCandidates = fetched.flatMap { it.items }
            val filtered = if (category == SearchMediaCategory.ALL) {
                allCandidates
            } else {
                allCandidates.filter { category.matches(it.mediaType) }
            }
            val unified = MediaNormalizer.deduplicateAndRank(query = trimmed, candidates = filtered)
            val hasMore = fetched.any { it.hasMore } && allCandidates.isNotEmpty()
            SearchPageResult(
                items = unified,
                page = safePage,
                hasMore = hasMore,
            )
        }
    }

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
                message = throwable.message ?: "Catalog request unavailable",
            )
        }
    }

    private suspend fun queryAniList(query: String, page: Int): List<UnifiedSearchResult> =
        queryAniListPage(query, page).items

    private suspend fun queryAniListPage(query: String, page: Int): PagedResults {
        val perPage = 15
        val response = apolloClient.query(
            SearchAniListMediaQuery(
                search = query,
                page = Optional.present(page),
                perPage = perPage,
            ),
        ).execute()

        if (response.hasErrors() && response.data == null) {
            val message = response.errors?.firstOrNull()?.message ?: "Anime catalog error"
            throw IllegalStateException(message)
        }

        val mediaList = response.data?.Page?.media.orEmpty().filterNotNull()
        val hasNext = response.data?.Page?.pageInfo?.hasNextPage ?: (mediaList.size >= perPage)
        val mapped = mediaList.map { media ->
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
                creatorOrStudio = MediaNormalizer.sanitizeCreator(
                    media.studios?.nodes.orEmpty().firstOrNull()?.name,
                ),
                popularityScore = (media.averageScore ?: 65).toDouble() * 3.0,
            )
        }
        return PagedResults(items = mapped, hasMore = hasNext)
    }

    private suspend fun queryTmdb(query: String, page: Int): List<UnifiedSearchResult> =
        queryTmdbPage(query, page).items

    private suspend fun queryTmdbPage(query: String, page: Int): PagedResults {
        val response = tmdbApiService.searchMulti(query = query, page = page)
        val mapped = response.results
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .take(18)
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
                    unitRuntimeMinutes = if (isMovie) 0 else 45,
                    genres = dto.genreIds.mapNotNull(::resolveTmdbGenreLabel).take(4).toImmutableList(),
                    averageRating = dto.voteAverage?.takeIf { it > 0.0 },
                    creatorOrStudio = null,
                    popularityScore = dto.popularity ?: ((dto.voteCount ?: 0) * 0.1),
                )
            }
        return PagedResults(
            items = mapped,
            hasMore = page < response.totalPages && response.results.isNotEmpty(),
        )
    }

    private suspend fun queryMetron(query: String, page: Int): List<UnifiedSearchResult> =
        queryMetronPage(query, page).items

    private suspend fun queryMetronPage(query: String, page: Int): PagedResults {
        val response = metronApiService.searchSeries(name = query, page = page)
        val mapped = response.results.take(15).map { dto ->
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
                creatorOrStudio = MediaNormalizer.sanitizeCreator(dto.publisher?.name),
                popularityScore = (dto.issueCount ?: 1).coerceAtMost(200).toDouble(),
            )
        }
        return PagedResults(
            items = mapped,
            hasMore = !response.next.isNullOrBlank(),
        )
    }

    private suspend fun queryOpenLibrary(query: String, page: Int): List<UnifiedSearchResult> {
        val response = openLibraryApiService.searchBooks(query = query, limit = 15, page = page)
        return response.docs
            .filter { it.title.isNotBlank() }
            .take(15)
            .map { doc ->
                val workId = doc.key.removePrefix("/works/").trim().ifEmpty {
                    doc.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_")
                }
                val coverUrl = doc.coverId?.let { "$OPEN_LIBRARY_COVER_BASE/$it-L.jpg" }
                val author = MediaNormalizer.sanitizeCreator(doc.authorNames.take(2).joinToString(", "))
                val ratingNormalized = doc.ratingsAverage?.let { avg ->
                    if (avg <= 5.0) avg * 2.0 else avg
                }
                UnifiedSearchResult(
                    id = "openlibrary_book_$workId",
                    externalId = workId,
                    source = MediaSource.OPEN_LIBRARY,
                    mediaType = MediaType.BOOK,
                    title = doc.title.trim(),
                    posterUrl = coverUrl,
                    releaseYear = doc.firstPublishYear,
                    totalUnits = doc.medianPages,
                    totalPages = doc.medianPages,
                    totalSeasons = 1,
                    unitRuntimeMinutes = 2,
                    genres = doc.subjects.filter { it.length in 2..22 }.take(3).toImmutableList(),
                    averageRating = ratingNormalized,
                    creatorOrStudio = author,
                    popularityScore = ((doc.ratingsCount ?: 0) * 0.5).coerceAtMost(450.0),
                )
            }
    }

    private suspend fun queryGoogleBooks(query: String, page: Int): List<UnifiedSearchResult> {
        val response = googleBooksApiService.searchVolumes(
            query = query,
            maxResults = 12,
            startIndex = (page - 1).coerceAtLeast(0) * 12,
        )
        return response.items.mapNotNull { volume ->
            val info = volume.volumeInfo ?: return@mapNotNull null
            val rawCover = info.imageLinks?.thumbnail ?: info.imageLinks?.smallThumbnail
            val httpsCover = rawCover?.replace("http://", "https://")
                ?.replace("zoom=5", "zoom=1")
            val author = MediaNormalizer.sanitizeCreator(info.authors.take(2).joinToString(", "))
            val year = info.publishedDate?.take(4)?.toIntOrNull()
            val ratingNormalized = info.averageRating?.let { avg ->
                if (avg <= 5.0) avg * 2.0 else avg
            }
            UnifiedSearchResult(
                id = "googlebooks_book_${volume.id}",
                externalId = volume.id,
                source = MediaSource.GOOGLE_BOOKS,
                mediaType = MediaType.BOOK,
                title = info.title.trim(),
                synopsis = info.description.orEmpty(),
                posterUrl = httpsCover,
                releaseYear = year,
                totalUnits = info.pageCount,
                totalPages = info.pageCount,
                totalSeasons = 1,
                unitRuntimeMinutes = 2,
                genres = info.categories.take(3).toImmutableList(),
                averageRating = ratingNormalized,
                creatorOrStudio = author,
                popularityScore = ((info.ratingsCount ?: 0) * 0.6).coerceAtMost(480.0),
            )
        }
    }

    private data class PagedResults(
        val items: List<UnifiedSearchResult>,
        val hasMore: Boolean,
    )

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
                totalPages = item.totalPages,
                totalSeasons = item.totalSeasons,
                unitRuntimeMinutes = item.unitRuntimeMinutes,
                genres = item.genres,
                averageRating = item.averageRating,
                creatorOrStudio = MediaNormalizer.sanitizeCreator(item.creatorOrStudio),
                popularityScore = item.popularityScore,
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
                    totalPages = dto.totalPages,
                    totalSeasons = dto.totalSeasons,
                    unitRuntimeMinutes = dto.unitRuntimeMinutes,
                    genres = dto.genres.toImmutableList(),
                    averageRating = dto.averageRating,
                    creatorOrStudio = MediaNormalizer.sanitizeCreator(dto.creatorOrStudio),
                    popularityScore = dto.popularityScore,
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
        const val OPEN_LIBRARY_COVER_BASE = "https://covers.openlibrary.org/b/id"
    }
}
