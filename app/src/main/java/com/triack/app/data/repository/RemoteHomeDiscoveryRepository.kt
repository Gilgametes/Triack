package com.triack.app.data.repository

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.triack.app.BuildConfig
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
import com.triack.app.domain.model.HomeCatalogPage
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
import kotlinx.serialization.builtins.ListSerializer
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

    private fun hasEffectiveTmdbKey(): Boolean {
        val creds = secureKeyStore.credentialsFlow.value
        return creds.hasTmdbKey || BuildConfig.TMDB_API_KEY.isNotBlank()
    }

    private fun hasEffectiveGoogleBooksKey(): Boolean =
        secureKeyStore.credentialsFlow.value.hasGoogleBooksKey

    override suspend fun loadDiscoveryFeed(
        category: HomeDiscoveryCategory,
        forceRefresh: Boolean,
    ): HomeFeedBundle = withContext(ioDispatcher) {
        val credentials = secureKeyStore.credentialsFlow.value
        val requiredMissing = when (category) {
            HomeDiscoveryCategory.MOVIES, HomeDiscoveryCategory.TV ->
                if (!hasEffectiveTmdbKey()) MissingCategoryCredential.TMDB else null
            HomeDiscoveryCategory.COMICS ->
                if (!credentials.hasMetronCredentials) MissingCategoryCredential.METRON else null
            else -> null
        }

        if (requiredMissing != null) {
            return@withContext HomeFeedBundle(
                category = category,
                hasMoreCatalog = false,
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
                HomeDiscoveryCategory.BOOKS -> fetchBooks(category, hasEffectiveGoogleBooksKey())
            }

            persistFeed(cacheKey = cacheKey, category = category, bundle = bundle, now = now)
            bundle
        } catch (ce: CancellationException) {
            throw ce
        } catch (throwable: Throwable) {
            HomeFeedBundle(
                category = category,
                hasMoreCatalog = false,
                errorMessage = throwable.message ?: "Unable to load ${category.label} catalog",
            )
        }
    }

    override suspend fun loadCatalogPage(
        category: HomeDiscoveryCategory,
        page: Int,
    ): Result<HomeCatalogPage> = withContext(ioDispatcher) {
        val safePage = page.coerceAtLeast(1)
        val credentials = secureKeyStore.credentialsFlow.value
        val locked = when (category) {
            HomeDiscoveryCategory.MOVIES, HomeDiscoveryCategory.TV -> !hasEffectiveTmdbKey()
            HomeDiscoveryCategory.COMICS -> !credentials.hasMetronCredentials
            else -> false
        }
        if (locked) {
            return@withContext Result.success(HomeCatalogPage(page = safePage, hasMore = false))
        }

        val now = System.currentTimeMillis()
        val cacheKey = "home_catalog:${category.name}:p$safePage"
        val cached = runSuspendCatching {
            searchCacheDao.getFreshEntry(cacheKey = cacheKey, nowEpochMillis = now)
        }.getOrNull()
        if (cached != null) {
            val decoded = decodePage(cached.payloadJson)
            if (decoded != null) {
                return@withContext Result.success(
                    HomeCatalogPage(
                        items = decoded.items.toImmutableList(),
                        page = safePage,
                        hasMore = decoded.hasMore,
                    ),
                )
            }
        }

        runSuspendCatching {
            val (items, hasMore) = when (category) {
                HomeDiscoveryCategory.MOVIES -> {
                    val resp = tmdbApiService.getPopularMovies(page = safePage)
                    val mapped = resp.results.map { mapTmdbDto(it, isMovie = true) }
                    mapped to (safePage < resp.totalPages && mapped.isNotEmpty())
                }
                HomeDiscoveryCategory.TV -> {
                    val resp = tmdbApiService.getPopularTv(page = safePage)
                    val mapped = resp.results.map { mapTmdbDto(it, isMovie = false) }
                    mapped to (safePage < resp.totalPages && mapped.isNotEmpty())
                }
                HomeDiscoveryCategory.ANIME -> fetchAniListPage(
                    aniListType = AniListMediaType.ANIME,
                    countryOfOrigin = null,
                    page = safePage,
                )
                HomeDiscoveryCategory.MANGA -> fetchAniListPage(
                    aniListType = AniListMediaType.MANGA,
                    countryOfOrigin = null,
                    page = safePage,
                )
                HomeDiscoveryCategory.DONGHUA -> fetchAniListPage(
                    aniListType = AniListMediaType.ANIME,
                    countryOfOrigin = "CN",
                    page = safePage,
                )
                HomeDiscoveryCategory.COMICS -> {
                    val resp = metronApiService.listPopularSeries(page = safePage + 1)
                    val mapped = resp.results.map(::mapMetronDto)
                    mapped to (!resp.next.isNullOrBlank() || mapped.size >= 15)
                }
                HomeDiscoveryCategory.BOOKS -> fetchBooksPage(
                    page = safePage,
                    hasGoogleBooksKey = hasEffectiveGoogleBooksKey(),
                )
            }

            persistPage(cacheKey = cacheKey, category = category, items = items, hasMore = hasMore, now = now)
            HomeCatalogPage(
                items = items.toImmutableList(),
                page = safePage,
                hasMore = hasMore,
            )
        }
    }

    private suspend fun fetchAniListPage(
        aniListType: AniListMediaType,
        countryOfOrigin: String?,
        page: Int,
    ): Pair<List<UnifiedSearchResult>, Boolean> {
        val perPage = 24
        val resp = apolloClient.query(
            DiscoverAniListMediaQuery(
                type = aniListType,
                countryOfOrigin = if (countryOfOrigin != null) Optional.present(countryOfOrigin) else Optional.absent(),
                sort = listOf(MediaSort.POPULARITY_DESC),
                page = Optional.present(page),
                perPage = perPage,
            ),
        ).execute()
        val items = mapAniListDiscover(resp.data?.Page?.media.orEmpty())
        val hasNext = resp.data?.Page?.pageInfo?.hasNextPage ?: (items.size >= perPage)
        return items to hasNext
    }

    private suspend fun fetchBooksPage(
        page: Int,
        hasGoogleBooksKey: Boolean,
    ): Pair<List<UnifiedSearchResult>, Boolean> = coroutineScope {
        val queryTerm = when ((page - 1) % 4) {
            0 -> "subject:fiction"
            1 -> "subject:fantasy"
            2 -> "subject:mystery"
            else -> "subject:science_fiction"
        }
        val olPage = ((page - 1) / 4) + 1
        val olDeferred = async {
            openLibraryApiService.searchBooks(
                query = queryTerm,
                limit = 21,
                page = olPage,
            )
        }
        val googleDeferred = if (hasGoogleBooksKey) {
            async {
                runSuspendCatching {
                    googleBooksApiService.searchVolumes(
                        query = queryTerm,
                        maxResults = 15,
                        startIndex = (page - 1) * 15,
                    )
                }.getOrNull()
            }
        } else {
            null
        }

        val olBooks = olDeferred.await().docs
            .filter { it.title.isNotBlank() }
            .map(::mapOpenLibraryDoc)
        val googleBooks = googleDeferred?.await()?.items.orEmpty().mapNotNull(::mapGoogleBookVolume)
        val merged = MediaNormalizer.deduplicateAndRank("", olBooks + googleBooks)
        val hasMore = merged.isNotEmpty() || olBooks.isNotEmpty()
        merged to hasMore
    }

    private suspend fun fetchTmdbMovies(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val popularDeferred = async { tmdbApiService.getPopularMovies(page = 1) }
        val trendingDeferred = async { tmdbApiService.getTrendingMovies(page = 1) }

        val popularResp = popularDeferred.await()
        val popular = popularResp.results.map { mapTmdbDto(it, isMovie = true) }
        val trending = trendingDeferred.await().results.map { mapTmdbDto(it, isMovie = true) }

        val heroTop10 = popular.take(10).toImmutableList()
        val heroIds = heroTop10.mapTo(HashSet()) { it.id }
        val popularTail = (popular.drop(10) + trending.filterNot { it.id in heroIds })
            .distinctBy { it.id }
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trending.take(14).toImmutableList(),
            popularGrid = if (popularTail.isNotEmpty()) popularTail else trending.take(15).toImmutableList(),
            hasMoreCatalog = popularResp.totalPages > 1 || popular.isNotEmpty(),
        )
    }

    private suspend fun fetchTmdbTv(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val popularDeferred = async { tmdbApiService.getPopularTv(page = 1) }
        val trendingDeferred = async { tmdbApiService.getTrendingTv(page = 1) }

        val popularResp = popularDeferred.await()
        val popular = popularResp.results.map { mapTmdbDto(it, isMovie = false) }
        val trending = trendingDeferred.await().results.map { mapTmdbDto(it, isMovie = false) }

        val heroTop10 = popular.take(10).toImmutableList()
        val heroIds = heroTop10.mapTo(HashSet()) { it.id }
        val popularTail = (popular.drop(10) + trending.filterNot { it.id in heroIds })
            .distinctBy { it.id }
            .toImmutableList()

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trending.take(14).toImmutableList(),
            popularGrid = if (popularTail.isNotEmpty()) popularTail else trending.take(15).toImmutableList(),
            hasMoreCatalog = popularResp.totalPages > 1 || popular.isNotEmpty(),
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
                    page = Optional.present(1),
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
                    page = Optional.present(1),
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
                    page = Optional.present(1),
                    perPage = 18,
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
            .toImmutableList()

        val hasNext = popularRes.data?.Page?.pageInfo?.hasNextPage ?: (popularItems.size >= 20)

        HomeFeedBundle(
            category = category,
            topTenHero = heroTop10,
            trendingNow = trendingItems.take(14).toImmutableList(),
            popularGrid = if (mergedPopularGrid.isNotEmpty()) mergedPopularGrid else topRatedItems.toImmutableList(),
            hasMoreCatalog = hasNext,
        )
    }

    private suspend fun fetchMetronComics(category: HomeDiscoveryCategory): HomeFeedBundle = coroutineScope {
        val page1Deferred = async { metronApiService.listPopularSeries(page = 1) }
        val page2Deferred = async { runSuspendCatching { metronApiService.listPopularSeries(page = 2) }.getOrNull() }

        val p1Resp = page1Deferred.await()
        val p2Resp = page2Deferred.await()
        val p1 = p1Resp.results.map(::mapMetronDto)
        val p2 = p2Resp?.results.orEmpty().map(::mapMetronDto)

        val withCoversFirst = p1.sortedByDescending { it.posterUrl != null }
        HomeFeedBundle(
            category = category,
            topTenHero = withCoversFirst.take(10).toImmutableList(),
            trendingNow = (p1.drop(4) + p2).distinctBy { it.id }.take(12).toImmutableList(),
            popularGrid = (p1 + p2).distinctBy { it.id }.toImmutableList(),
            hasMoreCatalog = !(p2Resp?.next.isNullOrBlank()) || p2.isNotEmpty(),
        )
    }

    private suspend fun fetchBooks(
        category: HomeDiscoveryCategory,
        hasGoogleBooksKey: Boolean,
    ): HomeFeedBundle = coroutineScope {
        val trendingDeferred = async { openLibraryApiService.getTrendingBooks(limit = 18) }
        val popularDeferred = async { openLibraryApiService.searchBooks(query = "bestseller", limit = 18, page = 1) }
        val googleDeferred = if (hasGoogleBooksKey) {
            async { runSuspendCatching { googleBooksApiService.searchVolumes(query = "subject:fiction", maxResults = 15, startIndex = 0) }.getOrNull() }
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
            .map(::mapOpenLibraryDoc)

        val googleBooks = googleDeferred?.await()?.items.orEmpty().mapNotNull(::mapGoogleBookVolume)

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
            popularGrid = mergedPopular.take(18).toImmutableList(),
            hasMoreCatalog = true,
        )
    }

    private fun mapMetronDto(dto: com.triack.app.data.remote.metron.MetronSeriesSummaryDto): UnifiedSearchResult =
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

    private fun mapOpenLibraryDoc(doc: com.triack.app.data.remote.books.OpenLibraryBookDocDto): UnifiedSearchResult {
        val workId = doc.key.removePrefix("/works/").trim()
        return UnifiedSearchResult(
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

    private fun mapGoogleBookVolume(vol: com.triack.app.data.remote.books.GoogleBookVolumeDto): UnifiedSearchResult? {
        val info = vol.volumeInfo ?: return null
        val rawCover = info.imageLinks?.thumbnail ?: info.imageLinks?.smallThumbnail
        return UnifiedSearchResult(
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
            hasMore = bundle.hasMoreCatalog,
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
                hasMoreCatalog = payload.hasMore,
            )
        }.getOrNull()

    private suspend fun persistPage(
        cacheKey: String,
        category: HomeDiscoveryCategory,
        items: List<UnifiedSearchResult>,
        hasMore: Boolean,
        now: Long,
    ) {
        val payload = CachedHomePagePayload(
            items = items.map { it.toCacheDto() },
            hasMore = hasMore,
        )
        val encoded = json.encodeToString(CachedHomePagePayload.serializer(), payload)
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

    private fun decodePage(payloadJson: String): DecodedPage? =
        runCatching {
            val payload = json.decodeFromString(CachedHomePagePayload.serializer(), payloadJson)
            DecodedPage(
                items = payload.items.map { it.toSearchResult() },
                hasMore = payload.hasMore,
            )
        }.getOrNull()

    private data class DecodedPage(
        val items: List<UnifiedSearchResult>,
        val hasMore: Boolean,
    )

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
        @SerialName("has_more") val hasMore: Boolean = true,
    )

    @Serializable
    private data class CachedHomePagePayload(
        @SerialName("items") val items: List<CachedSearchItemDto> = emptyList(),
        @SerialName("has_more") val hasMore: Boolean = false,
    )

    private companion object {
        val DISCOVER_CACHE_TTL_MILLIS = TimeUnit.HOURS.toMillis(6)
        val HTML_STRIP_REGEX = Regex("<[^>]*>")
        const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
        const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
        const val OPEN_LIBRARY_COVER_BASE = "https://covers.openlibrary.org/b/id"
    }
}
