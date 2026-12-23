package com.triack.app.data.repository

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.local.dao.SearchCacheDao
import com.triack.app.data.local.entity.SearchCacheEntity
import com.triack.app.data.local.model.CachedSearchItemDto
import com.triack.app.data.remote.anilist.graphql.DiscoverAniListMediaQuery
import com.triack.app.data.remote.anilist.graphql.type.MediaSort
import com.triack.app.data.remote.anilist.graphql.type.MediaType as AniListMediaType
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.books.OpenLibraryApiService
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.data.remote.tmdb.TmdbSearchResultDto
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.HomeFeedBundle
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.repository.HomeDiscoveryRepository
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.presentation.search.MissingCategoryCredential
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
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Singleton
class RemoteHomeDiscoveryRepository @Inject constructor(
    private val tmdbApiService: TmdbApiService,
    private val metronApiService: MetronApiService,
    private val openLibraryApiService: OpenLibraryApiService,
    private val googleBooksApiService: GoogleBooksApiService,
    private val apolloClient: ApolloClient,
    private val searchCacheDao: SearchCacheDao,
    private val secureKeyStore: SecureKeyStore,
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : HomeDiscoveryRepository {

    override suspend fun loadDiscoveryFeed(
        category: HomeDiscoveryCategory,
        forceRefresh: Boolean,
    ): HomeFeedBundle = withContext(ioDispatcher) {
        val credentials = secureKeyStore.credentialsFlow.value
        val requiredMissing = when (category) {
            HomeDiscoveryCategory.MOVIES, HomeDiscoveryCategory.TV ->
                if (!credentials.hasTmdbKey) MissingCategoryCredential.TMDB else null
            HomeDiscoveryCategory.COMICS ->
                if (!credentials.hasMetronCredentials) MissingCategoryCredential.METRON else null
            else -> null
        }

        if (requiredMissing != null) {
            return@withContext HomeFeedBundle(
                category = category,
                missingCredential = requiredMissing,
            )
        }

        val now = System.currentTimeMillis()
        val cacheKey = "home_feed:${category.name}"

        if (!forceRefresh) {
            val cached = runSuspendCatching {
                searchCacheDao.getFreshEntry(cacheKey = cacheKey, nowEpochMillis = now)
            }.getOrNull()
            if (cached != null) {
                val decoded = decodeFeed(category, cached.payloadJson)
                if (decoded != null) return@withContext decoded
            }
        }

        try {
            val bundle = when (category) {
                HomeDiscoveryCategory.MOVIES -> fetchTmdbMovies(category)
                HomeDiscoveryCategory.TV -> fetchTmdbTv(category)
                HomeDiscoveryCategory.ANIME -> fetchAniListCategory(
                    category = category,
                    aniListType = AniListMediaType.ANIME,
                    countryOfOrigin = null,
                )
                HomeDiscoveryCategory.MANGA -> fetchAniListCategory(
                    category = category,
                    aniListType = AniListMediaType.MANGA,
                    countryOfOrigin = null,
                )
                HomeDiscoveryCategory.DONGHUA -> fetchAniListCategory(
                    category = category,
                    aniListType = AniListMediaType.ANIME,
                    countryOfOrigin = "CN",
                )
                HomeDiscoveryCategory.COMICS -> fetchMetronComics(category)
                HomeDiscoveryCategory.BOOKS -> fetchBooks(category, credentials.hasGoogleBooksKey)
            }

            persistFeed(cacheKey = cacheKey, category = category, bundle = bundle, now = now)
            bundle
        } catch (ce: CancellationException) {
            throw ce
        } catch (throwable: Throwable) {
            HomeFeedBundle(
                category = category,
                errorMessage = throwable.message ?: "Unable to load ${category.label} catalog",
            )
        }
    }

    private suspend fun fetchTmdbMovies(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val popularDeferred = async { tmdbApiService.getPopularMovies(page = 1) }
        val trendingDeferred = async { tmdbApiService.getTrendingMovies(page = 1) }

        val popular = popularDeferred.await().results.map { mapTmdbDto(it, isMovie = true) }
        val trending = trendingDeferred.await().results.map { mapTmdbDto(it, isMovie = true) }

        val heroTop10 = popular.take(10).toImmutableList()
        val heroIds = heroTop10.mapTo(HashSet()) { it.id }
        val popularTail = (popular.drop(10) + trending.filterNot { it.id in heroIds })
            .distinctBy { it.id }
            .take(15)
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trending.take(14).toImmutableList(),
            popularGrid = if (popularTail.isNotEmpty()) popularTail else trending.take(12).toImmutableList(),
        )
    }

    private suspend fun fetchTmdbTv(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val popularDeferred = async { tmdbApiService.getPopularTv(page = 1) }
        val trendingDeferred = async { tmdbApiService.getTrendingTv(page = 1) }

        val popular = popularDeferred.await().results.map { mapTmdbDto(it, isMovie = false) }
        val trending = trendingDeferred.await().results.map { mapTmdbDto(it, isMovie = false) }

        val heroTop10 = popular.take(10).toImmutableList()
        val heroIds = heroTop10.mapTo(HashSet()) { it.id }
        val popularTail = (popular.drop(10) + trending.filterNot { it.id in heroIds })
            .distinctBy { it.id }
            .take(15)
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trending.take(14).toImmutableList(),
            popularGrid = if (popularTail.isNotEmpty()) popularTail else trending.take(12).toImmutableList(),
        )
    }

    private suspend fun fetchAniListCategory(
        category: HomeDiscoveryCategory,
        aniListType: AniListMediaType,
        countryOfOrigin: String?,
    ): HomeFeedBundle = coroutineScope {
        val popularDeferred = async {
            apolloClient.query(
                DiscoverAniListMediaQuery(
                    type = aniListType,
                    countryOfOrigin = if (countryOfOrigin != null) Optional.present(countryOfOrigin) else Optional.absent(),
                    sort = listOf(MediaSort.POPULARITY_DESC),
                    perPage = 22,
                ),
            ).execute()
        }
        val trendingDeferred = async {
            apolloClient.query(
                DiscoverAniListMediaQuery(
                    type = aniListType,
                    countryOfOrigin = if (countryOfOrigin != null) Optional.present(countryOfOrigin) else Optional.absent(),
                    sort = listOf(MediaSort.TRENDING_DESC),
                    perPage = 16,
                ),
            ).execute()
        }
        val scoreDeferred = async {
            apolloClient.query(
                DiscoverAniListMediaQuery(
                    type = aniListType,
                    countryOfOrigin = if (countryOfOrigin != null) Optional.present(countryOfOrigin) else Optional.absent(),
                    sort = listOf(MediaSort.SCORE_DESC),
                    perPage = 15,
                ),
            ).execute()
        }

        val popularRes = popularDeferred.await()
        val trendingRes = trendingDeferred.await()
        val scoreRes = scoreDeferred.await()

        val popularItems = mapAniListDiscover(popularRes.data?.Page?.media.orEmpty())
        val trendingItems = mapAniListDiscover(trendingRes.data?.Page?.media.orEmpty())
        val topRatedItems = mapAniListDiscover(scoreRes.data?.Page?.media.orEmpty())

        val heroTop10 = popularItems.take(10).toImmutableList()
        val mergedPopularGrid = (popularItems.drop(10) + topRatedItems)
            .distinctBy { it.id }
            .take(15)
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trendingItems.take(14).toImmutableList(),
            popularGrid = if (mergedPopularGrid.isNotEmpty()) mergedPopularGrid else topRatedItems.toImmutableList(),
        )
    }

    private suspend fun fetchMetronComics(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val page1Deferred = async { metronApiService.listPopularSeries(page = 1) }
        val page2Deferred = async { runSuspendCatching { metronApiService.listPopularSeries(page = 2) }.getOrNull() }

        val p1 = page1Deferred.await().results.map { dto ->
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
            )
        }
        val p2 = page2Deferred.await()?.results.orEmpty().map { dto ->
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
            )
        }

        val withCoversFirst = p1.sortedByDescending { it.posterUrl != null }
        HomeFeedBundle(
            category = category,
            topTenHero = withCoversFirst.take(10).toImmutableList(),
            trendingNow = (p1.drop(4) + p2).distinctBy { it.id }.take(12).toImmutableList(),
            popularGrid = (p1 + p2).distinctBy { it.id }.take(15).toImmutableList(),
        )
    }

    private suspend fun fetchBooks(
        category: HomeDiscoveryCategory,
        hasGoogleBooksKey: Boolean,
    ): HomeFeedBundle = coroutineScope {
        val trendingDeferred = async { openLibraryApiService.getTrendingBooks(limit = 18) }
        val popularDeferred = async { openLibraryApiService.searchBooks(query = "bestseller", limit = 18) }
        val googleDeferred = if (hasGoogleBooksKey) {
            async { runSuspendCatching { googleBooksApiService.searchVolumes(query = "subject:fiction", maxResults = 12) }.getOrNull() }
        } else {
            null
        }

        val trendingBooks = trendingDeferred.await().works
            .filter { it.title.isNotBlank() }
            .map { work ->
                val workId = work.key.removePrefix("/works/").trim()
                UnifiedSearchResult(
                    id = "openlibrary_book_$workId",
                    externalId = workId,
                    source = MediaSource.OPEN_LIBRARY,
                    mediaType = MediaType.BOOK,
                    title = work.title.trim(),
                    posterUrl = work.coverId?.let { "$OPEN_LIBRARY_COVER_BASE/$it-L.jpg" },
                    releaseYear = work.firstPublishYear,
                    genres = work.subjects.filter { it.length in 2..22 }.take(3).toImmutableList(),
                    creatorOrStudio = MediaNormalizer.sanitizeCreator(work.authorNames.take(2).joinToString(", ")),
                )
            }

        val popularBooks = popularDeferred.await().docs
            .filter { it.title.isNotBlank() }
            .map { doc ->
                val workId = doc.key.removePrefix("/works/").trim()
                UnifiedSearchResult(
                    id = "openlibrary_book_$workId",
                    externalId = workId,
                    source = MediaSource.OPEN_LIBRARY,
                    mediaType = MediaType.BOOK,
                    title = doc.title.trim(),
                    posterUrl = doc.coverId?.let { "$OPEN_LIBRARY_COVER_BASE/$it-L.jpg" },
                    releaseYear = doc.firstPublishYear,
                    totalUnits = doc.medianPages,
                    totalPages = doc.medianPages,
                    unitRuntimeMinutes = 2,
                    genres = doc.subjects.filter { it.length in 2..22 }.take(3).toImmutableList(),
                    averageRating = doc.ratingsAverage?.let { if (it <= 5.0) it * 2.0 else it },
                    creatorOrStudio = MediaNormalizer.sanitizeCreator(doc.authorNames.take(2).joinToString(", ")),
                )
            }

        val googleBooks = googleDeferred?.await()?.items.orEmpty().mapNotNull { vol ->
            val info = vol.volumeInfo ?: return@mapNotNull null
            val rawCover = info.imageLinks?.thumbnail ?: info.imageLinks?.smallThumbnail
            UnifiedSearchResult(
                id = "googlebooks_book_${vol.id}",
                externalId = vol.id,
                source = MediaSource.GOOGLE_BOOKS,
                mediaType = MediaType.BOOK,
                title = info.title.trim(),
                synopsis = info.description.orEmpty(),
                posterUrl = rawCover?.replace("http://", "https://")?.replace("zoom=5", "zoom=1"),
                releaseYear = info.publishedDate?.take(4)?.toIntOrNull(),
                totalUnits = info.pageCount,
                totalPages = info.pageCount,
                unitRuntimeMinutes = 2,
                genres = info.categories.take(3).toImmutableList(),
                averageRating = info.averageRating?.let { if (it <= 5.0) it * 2.0 else it },
                creatorOrStudio = MediaNormalizer.sanitizeCreator(info.authors.take(2).joinToString(", ")),
            )
        }

        val mergedPopular = MediaNormalizer.deduplicateAndRank("", popularBooks + googleBooks)
        val mergedTrending = MediaNormalizer.deduplicateAndRank("", trendingBooks)
        val hero = (mergedTrending.filter { it.posterUrl != null } + mergedPopular.filter { it.posterUrl != null } + mergedTrending)
            .distinctBy { MediaNormalizer.normalizeTitleKey(it.title) }
            .take(10)
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = hero,
            trendingNow = mergedTrending.take(14).toImmutableList(),
            popularGrid = mergedPopular.take(15).toImmutableList(),
        )
    }

    private fun mapAniListDiscover(
        nodes: List<DiscoverAniListMediaQuery.Medium?>,
    ): List<UnifiedSearchResult> =
        nodes.filterNotNull().map { media ->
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
            val runtime = when (resolvedType) {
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
                unitRuntimeMinutes = runtime,
                genres = media.genres.orEmpty().filterNotNull().take(3).toImmutableList(),
                averageRating = media.averageScore?.let { it / 10.0 },
                creatorOrStudio = MediaNormalizer.sanitizeCreator(
                    media.studios?.nodes.orEmpty().firstOrNull()?.name,
                ),
            )
        }

    private fun mapTmdbDto(dto: TmdbSearchResultDto, isMovie: Boolean): UnifiedSearchResult {
        val type = if (isMovie) MediaType.MOVIE else MediaType.TV
        val resolvedTitle = (if (isMovie) dto.title else dto.name)?.takeIf { it.isNotBlank() }
            ?: dto.originalTitle
            ?: dto.originalName
            ?: "Untitled"
        val year = (if (isMovie) dto.releaseDate else dto.firstAirDate)?.take(4)?.toIntOrNull()
        return UnifiedSearchResult(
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
            genres = dto.genreIds.mapNotNull(::resolveTmdbGenreLabel).take(3).toImmutableList(),
            averageRating = dto.voteAverage?.takeIf { it > 0.0 },
            creatorOrStudio = null,
            popularityScore = dto.popularity,
        )
    }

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

    private suspend fun persistFeed(
        cacheKey: String,
        category: HomeDiscoveryCategory,
        bundle: HomeFeedBundle,
        now: Long,
    ) {
        val payload = CachedHomeFeedPayload(
            hero = bundle.topTenHero.map { it.toCacheDto() },
            trending = bundle.trendingNow.map { it.toCacheDto() },
            popular = bundle.popularGrid.map { it.toCacheDto() },
        )
        val encoded = json.encodeToString(CachedHomeFeedPayload.serializer(), payload)
        searchCacheDao.upsertEntry(
            SearchCacheEntity(
                cacheKey = cacheKey,
                source = MediaSource.LOCAL,
                normalizedQuery = category.name,
                payloadJson = encoded,
                cachedAtEpochMillis = now,
                expiresAtEpochMillis = now + DISCOVER_CACHE_TTL_MILLIS,
            ),
        )
    }

    private fun decodeFeed(category: HomeDiscoveryCategory, payloadJson: String): HomeFeedBundle? =
        runCatching {
            val payload = json.decodeFromString(CachedHomeFeedPayload.serializer(), payloadJson)
            HomeFeedBundle(
                category = category,
                topTenHero = payload.hero.map { it.toSearchResult() }.toImmutableList(),
                trendingNow = payload.trending.map { it.toSearchResult() }.toImmutableList(),
                popularGrid = payload.popular.map { it.toSearchResult() }.toImmutableList(),
            )
        }.getOrNull()

    private fun UnifiedSearchResult.toCacheDto(): CachedSearchItemDto =
        CachedSearchItemDto(
            id = id,
            externalId = externalId,
            sourceName = source.name,
            mediaTypeName = mediaType.name,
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
            popularityScore = popularityScore,
        )

    private fun CachedSearchItemDto.toSearchResult(): UnifiedSearchResult =
        UnifiedSearchResult(
            id = id,
            externalId = externalId,
            source = resolveSource(),
            mediaType = resolveMediaType(),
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
            popularityScore = popularityScore,
            fromCache = true,
        )

    @Serializable
    private data class CachedHomeFeedPayload(
        @SerialName("hero") val hero: List<CachedSearchItemDto> = emptyList(),
        @SerialName("trending") val trending: List<CachedSearchItemDto> = emptyList(),
        @SerialName("popular") val popular: List<CachedSearchItemDto> = emptyList(),
    )

    private companion object {
        val DISCOVER_CACHE_TTL_MILLIS = TimeUnit.HOURS.toMillis(6)
        val HTML_STRIP_REGEX = Regex("<[^>]*>")
        const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
        const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
        const val OPEN_LIBRARY_COVER_BASE = "https://covers.openlibrary.org/b/id"
    }
}
