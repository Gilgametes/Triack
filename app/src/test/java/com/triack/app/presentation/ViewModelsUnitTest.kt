package com.triack.app.presentation

import app.cash.turbine.test
import androidx.lifecycle.SavedStateHandle
import com.apollographql.apollo.ApolloClient
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.DashboardSnapshot
import com.triack.app.domain.model.DeletedMediaSnapshot
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.HomeFeedBundle
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.SourceSearchSection
import com.triack.app.domain.model.SourceStatusState
import com.triack.app.domain.model.TrackingActionSnapshot
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.TrackingStatus
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import com.triack.app.domain.repository.HomeDiscoveryRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import com.triack.app.domain.usecase.TrackMediaUseCase
import com.triack.app.presentation.dashboard.DashboardIntent
import com.triack.app.presentation.dashboard.DashboardViewModel
import com.triack.app.presentation.detail.MediaDetailEffect
import com.triack.app.presentation.detail.MediaDetailIntent
import com.triack.app.presentation.detail.MediaDetailViewModel
import com.triack.app.presentation.home.HomeEffect
import com.triack.app.presentation.home.HomeIntent
import com.triack.app.presentation.home.HomeViewModel
import com.triack.app.presentation.library.LibraryEffect
import com.triack.app.presentation.library.LibraryIntent
import com.triack.app.presentation.library.LibrarySortOption
import com.triack.app.presentation.library.LibraryStatusFilter
import com.triack.app.presentation.library.LibraryViewModel
import com.triack.app.presentation.search.SearchIntent
import com.triack.app.presentation.search.SearchViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class ViewModelsUnitTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    @Test
    fun `MediaDetailViewModel SwipeMarkNext updates chapter anchor emits undo snackbar and rolls back cleanly`() =
        runTest(dispatcherRule.dispatcher) {
            val repo = InMemoryTrackingRepository()
            val useCase = TrackMediaUseCase(repo)
            val savedState = SavedStateHandle(mapOf(MediaDetailViewModel.ARG_MEDIA_ID to "manga_1"))
            val vm = MediaDetailViewModel(
                savedStateHandle = savedState,
                mediaTrackingRepository = repo,
                trackMediaUseCase = useCase,
                defaultDispatcher = dispatcherRule.dispatcher,
            )

            advanceUntilIdle()
            assertEquals(3, vm.uiState.value.bundle?.status?.currentUnit)

            vm.effects.test {
                vm.onIntent(MediaDetailIntent.SwipeMarkNext)
                advanceUntilIdle()

                val effect = awaitItem()
                assertTrue(effect is MediaDetailEffect.ShowUndoSnackbar)
                assertEquals(4, vm.uiState.value.bundle?.status?.currentUnit)

                vm.onIntent(MediaDetailIntent.UndoLastAction)
                advanceUntilIdle()
                assertEquals(3, vm.uiState.value.bundle?.status?.currentUnit)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `MediaDetailViewModel two-tap Chapter range selection anchors then marks range atomically`() =
        runTest(dispatcherRule.dispatcher) {
            val repo = InMemoryTrackingRepository()
            val useCase = TrackMediaUseCase(repo)
            val vm = MediaDetailViewModel(
                savedStateHandle = SavedStateHandle(mapOf(MediaDetailViewModel.ARG_MEDIA_ID to "manga_1")),
                mediaTrackingRepository = repo,
                trackMediaUseCase = useCase,
                defaultDispatcher = dispatcherRule.dispatcher,
            )

            advanceUntilIdle()
            vm.onIntent(MediaDetailIntent.SelectChapterCell(10))
            assertEquals(10, vm.uiState.value.chapterAnchorUnit)

            vm.onIntent(MediaDetailIntent.SelectChapterCell(14))
            advanceUntilIdle()

            assertEquals(null, vm.uiState.value.chapterAnchorUnit)
            assertEquals(14, vm.uiState.value.bundle?.status?.currentUnit)
        }

    @Test
    fun `DashboardViewModel manages Profile customization, Favorite 4 cap, Yearly Goal, and showcase seed`() =
        runTest(dispatcherRule.dispatcher) {
            val repo = InMemoryTrackingRepository()
            val prefsStore = InMemoryUserPreferencesStore()
            val analyticsRepo = object : DashboardAnalyticsRepository {
                override fun observeDashboardSnapshot(): Flow<DashboardSnapshot> =
                    flowOf(DashboardSnapshot(currentStreakDays = 4, totalHoursConsumed = 6.5f))
            }
            val vm = DashboardViewModel(
                analyticsRepository = analyticsRepo,
                mediaTrackingRepository = repo,
                userPreferencesStore = prefsStore,
                cloudSyncRepository = FakeCloudSyncRepository(),
                defaultDispatcher = dispatcherRule.dispatcher,
            )

            advanceUntilIdle()
            assertEquals(4, vm.uiState.value.snapshot.currentStreakDays)

            vm.onIntent(DashboardIntent.SelectGenreSlice(1))
            assertEquals(1, vm.uiState.value.selectedGenreIndex)
            vm.onIntent(DashboardIntent.SelectGenreSlice(1))
            assertEquals(null, vm.uiState.value.selectedGenreIndex)

            vm.onIntent(DashboardIntent.SaveProfile("Sam", "samreads", "Loves sci-fi", null))
            vm.onIntent(DashboardIntent.SaveYearlyGoal(75))
            vm.onIntent(DashboardIntent.ToggleFavoriteMedia("manga_1"))
            advanceUntilIdle()
            assertEquals("Sam", vm.uiState.value.preferences.displayName)
            assertEquals("@samreads", vm.uiState.value.preferences.handle)
            assertEquals(75, vm.uiState.value.preferences.yearlyGoalTarget)
            assertEquals(1, vm.uiState.value.favoriteBundles.size)

            vm.onIntent(DashboardIntent.LoadShowcaseData)
            advanceUntilIdle()
            assertTrue(repo.seedRequested)
        }

    @Test(expected = CancellationException::class)
    fun `runSuspendCatching rethrows CancellationException while catching normal failures`() {
        val caught = runSuspendCatching { error("recoverable") }
        assertTrue(caught.isFailure)

        runSuspendCatching { throw CancellationException("cancelled") }
    }

    @Test
    fun `SearchViewModel precomputes visibleSections on filter change and executes immediate submit`() =
        runTest(dispatcherRule.dispatcher) {
            val searchRepo = object : UnifiedSearchRepository {
                override fun searchAllSources(query: String): Flow<UnifiedSearchBundle> = flow {
                    emit(
                        UnifiedSearchBundle(
                            query = query,
                            sections = persistentListOf(
                                SourceSearchSection(
                                    source = MediaSource.ANILIST,
                                    title = "AniList",
                                    results = persistentListOf(
                                        UnifiedSearchResult(
                                            id = "ani_1",
                                            externalId = "1",
                                            source = MediaSource.ANILIST,
                                            mediaType = MediaType.ANIME,
                                            title = "Frieren",
                                        ),
                                    ),
                                    status = SourceStatusState.READY,
                                ),
                                SourceSearchSection(
                                    source = MediaSource.TMDB,
                                    title = "TMDB",
                                    results = persistentListOf(
                                        UnifiedSearchResult(
                                            id = "tmdb_1",
                                            externalId = "2",
                                            source = MediaSource.TMDB,
                                            mediaType = MediaType.MOVIE,
                                            title = "Arrival",
                                        ),
                                    ),
                                    status = SourceStatusState.READY,
                                ),
                            ),
                        ),
                    )
                }

                override suspend fun importSearchResult(result: UnifiedSearchResult): MediaItem =
                    result.toMediaItem()

                override suspend fun clearExpiredSearchCache() = Unit
            }

            val fakeKeyStore = object : SecureKeyStore {
                override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> =
                    MutableStateFlow(ApiCredentialsSnapshot(isLoaded = true))

                override suspend fun awaitInitialized() = Unit
                override suspend fun getCredential(key: VaultKey): String? = null
                override suspend fun saveCredential(key: VaultKey, value: String) = Unit
                override suspend fun removeCredential(key: VaultKey) = Unit
                override suspend fun clearAll() = Unit
            }

            val vm = SearchViewModel(
                searchRepository = searchRepo,
                mediaTrackingRepository = InMemoryTrackingRepository(),
                secureKeyStore = fakeKeyStore,
            )

            vm.onIntent(SearchIntent.QueryChanged("frieren"))
            vm.onIntent(SearchIntent.SubmitSearch)
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.visibleResults.size)

            vm.onIntent(SearchIntent.SelectCategory(com.triack.app.presentation.search.SearchMediaCategory.MOVIES))
            assertEquals(1, vm.uiState.value.visibleResults.size)
            assertEquals(MediaType.MOVIE, vm.uiState.value.visibleResults.first().mediaType)

            vm.onIntent(SearchIntent.ClearQuery)
            assertEquals(0, vm.uiState.value.visibleResults.size)
        }

    @Test
    fun `HomeViewModel loads saved category persists switches and handles QuickTrackItem`() =
        runTest(dispatcherRule.dispatcher) {
            val prefsStore = InMemoryUserPreferencesStore(
                initial = UserPreferencesSnapshot(
                    selectedHomeCategory = HomeDiscoveryCategory.BOOKS,
                    isLoaded = true,
                ),
            )
            val trackingRepo = InMemoryTrackingRepository()
            val fakeKeyStore = object : SecureKeyStore {
                override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> =
                    MutableStateFlow(ApiCredentialsSnapshot(isLoaded = true))

                override suspend fun awaitInitialized() = Unit
                override suspend fun getCredential(key: VaultKey): String? = null
                override suspend fun saveCredential(key: VaultKey, value: String) = Unit
                override suspend fun removeCredential(key: VaultKey) = Unit
                override suspend fun clearAll() = Unit
            }

            val bookHit = UnifiedSearchResult(
                id = "openlibrary_book_OL45804W",
                externalId = "OL45804W",
                source = MediaSource.OPEN_LIBRARY,
                mediaType = MediaType.BOOK,
                title = "Project Hail Mary",
                releaseYear = 2021,
                totalUnits = 496,
                totalPages = 496,
                creatorOrStudio = "Andy Weir",
            )
            val animeHit = UnifiedSearchResult(
                id = "anilist_anime_154587",
                externalId = "154587",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Frieren",
                releaseYear = 2023,
                totalUnits = 28,
                creatorOrStudio = "Madhouse",
            )
            val homeRepo = object : HomeDiscoveryRepository {
                override suspend fun loadDiscoveryFeed(
                    category: HomeDiscoveryCategory,
                    forceRefresh: Boolean,
                ): HomeFeedBundle =
                    when (category) {
                        HomeDiscoveryCategory.BOOKS -> HomeFeedBundle(
                            category = category,
                            topTenHero = persistentListOf(bookHit),
                            trendingNow = persistentListOf(bookHit),
                            popularGrid = persistentListOf(bookHit),
                        )
                        HomeDiscoveryCategory.ANIME -> HomeFeedBundle(
                            category = category,
                            topTenHero = persistentListOf(animeHit),
                            trendingNow = persistentListOf(animeHit),
                            popularGrid = persistentListOf(animeHit),
                        )
                        else -> HomeFeedBundle(category = category)
                    }
            }

            val vm = HomeViewModel(
                homeDiscoveryRepository = homeRepo,
                mediaTrackingRepository = trackingRepo,
                userPreferencesStore = prefsStore,
                secureKeyStore = fakeKeyStore,
            )

            advanceUntilIdle()
            assertEquals(HomeDiscoveryCategory.BOOKS, vm.uiState.value.selectedCategory)
            assertEquals("Project Hail Mary", vm.uiState.value.topTenHero.first().title)

            vm.effects.test {
                vm.onIntent(HomeIntent.QuickTrackItem(bookHit))
                advanceUntilIdle()
                val effect = awaitItem()
                assertTrue(effect is HomeEffect.ShowMessage)
                assertTrue(bookHit.id in vm.uiState.value.importedMediaIds)

                vm.onIntent(HomeIntent.SelectCategory(HomeDiscoveryCategory.ANIME))
                advanceUntilIdle()
                assertEquals(HomeDiscoveryCategory.ANIME, vm.uiState.value.selectedCategory)
                assertEquals(HomeDiscoveryCategory.ANIME, prefsStore.preferencesFlow.value.selectedHomeCategory)
                assertEquals("Frieren", vm.uiState.value.topTenHero.first().title)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `HomeViewModel LoadNextPage appends paginated items without duplicating existing titles`() =
        runTest(dispatcherRule.dispatcher) {
            val page1Item = UnifiedSearchResult(
                id = "anilist_anime_1",
                externalId = "1",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Cowboy Bebop",
            )
            val page2DupAndNew = persistentListOf(
                page1Item,
                UnifiedSearchResult(
                    id = "anilist_anime_2",
                    externalId = "2",
                    source = MediaSource.ANILIST,
                    mediaType = MediaType.ANIME,
                    title = "Samurai Champloo",
                ),
            )
            val homeRepo = object : HomeDiscoveryRepository {
                override suspend fun loadDiscoveryFeed(
                    category: HomeDiscoveryCategory,
                    forceRefresh: Boolean,
                ): HomeFeedBundle = HomeFeedBundle(
                    category = category,
                    topTenHero = persistentListOf(page1Item),
                    popularGrid = persistentListOf(page1Item),
                    hasMoreCatalog = true,
                )

                override suspend fun loadCatalogPage(
                    category: HomeDiscoveryCategory,
                    page: Int,
                ): Result<com.triack.app.domain.model.HomeCatalogPage> =
                    Result.success(
                        com.triack.app.domain.model.HomeCatalogPage(
                            items = page2DupAndNew,
                            page = page,
                            hasMore = false,
                        ),
                    )
            }
            val fakeKeyStore = object : SecureKeyStore {
                override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> =
                    MutableStateFlow(ApiCredentialsSnapshot(isLoaded = true))

                override suspend fun awaitInitialized() = Unit
                override suspend fun getCredential(key: VaultKey): String? = null
                override suspend fun saveCredential(key: VaultKey, value: String) = Unit
                override suspend fun removeCredential(key: VaultKey) = Unit
                override suspend fun clearAll() = Unit
            }

            val vm = HomeViewModel(
                homeDiscoveryRepository = homeRepo,
                mediaTrackingRepository = InMemoryTrackingRepository(),
                userPreferencesStore = InMemoryUserPreferencesStore(),
                secureKeyStore = fakeKeyStore,
            )

            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.popularGrid.size)
            assertTrue(vm.uiState.value.hasMoreCatalog)

            vm.onIntent(HomeIntent.LoadNextPage)
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.catalogPage)
            assertEquals(2, vm.uiState.value.popularGrid.size)
            assertEquals("Samurai Champloo", vm.uiState.value.popularGrid.last().title)
            assertEquals(false, vm.uiState.value.hasMoreCatalog)
        }

    @Test
    fun `SearchViewModel LoadNextPage appends paginated category results and deduplicates`() =
        runTest(dispatcherRule.dispatcher) {
            val hit1 = UnifiedSearchResult(
                id = "al_1",
                externalId = "1",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Frieren",
            )
            val hit2 = UnifiedSearchResult(
                id = "al_2",
                externalId = "2",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Frieren OVA",
            )
            val searchRepo = object : UnifiedSearchRepository {
                override fun searchAllSources(query: String): Flow<UnifiedSearchBundle> = flow {
                    emit(
                        UnifiedSearchBundle(
                            query = query,
                            sections = persistentListOf(
                                SourceSearchSection(
                                    source = MediaSource.ANILIST,
                                    title = "AniList",
                                    results = persistentListOf(hit1),
                                    status = SourceStatusState.READY,
                                ),
                            ),
                        ),
                    )
                }

                override suspend fun searchCategoryPage(
                    query: String,
                    category: com.triack.app.presentation.search.SearchMediaCategory,
                    page: Int,
                ): Result<com.triack.app.domain.repository.SearchPageResult> =
                    Result.success(
                        com.triack.app.domain.repository.SearchPageResult(
                            items = persistentListOf(hit1, hit2),
                            page = page,
                            hasMore = false,
                        ),
                    )

                override suspend fun importSearchResult(result: UnifiedSearchResult): MediaItem =
                    result.toMediaItem()

                override suspend fun clearExpiredSearchCache() = Unit
            }
            val fakeKeyStore = object : SecureKeyStore {
                override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> =
                    MutableStateFlow(ApiCredentialsSnapshot(isLoaded = true))

                override suspend fun awaitInitialized() = Unit
                override suspend fun getCredential(key: VaultKey): String? = null
                override suspend fun saveCredential(key: VaultKey, value: String) = Unit
                override suspend fun removeCredential(key: VaultKey) = Unit
                override suspend fun clearAll() = Unit
            }

            val vm = SearchViewModel(
                searchRepository = searchRepo,
                mediaTrackingRepository = InMemoryTrackingRepository(),
                secureKeyStore = fakeKeyStore,
            )

            vm.onIntent(SearchIntent.QueryChanged("Frieren"))
            vm.onIntent(SearchIntent.SubmitSearch)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.visibleResults.size)
            assertTrue(vm.uiState.value.hasMoreResults)

            vm.onIntent(SearchIntent.LoadNextPage)
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.currentPage)
            assertEquals(2, vm.uiState.value.visibleResults.size)
            assertEquals("Frieren OVA", vm.uiState.value.visibleResults.last().title)
            assertEquals(false, vm.uiState.value.hasMoreResults)
        }

    private class InMemoryUserPreferencesStore(
        initial: UserPreferencesSnapshot = UserPreferencesSnapshot(isLoaded = true),
    ) : UserPreferencesStore {
        private val state = MutableStateFlow(initial)
        override val preferencesFlow: StateFlow<UserPreferencesSnapshot> = state

        override suspend fun awaitInitialized() = Unit

        override suspend fun setSelectedHomeCategory(category: HomeDiscoveryCategory) {
            state.value = state.value.copy(selectedHomeCategory = category)
        }

        override suspend fun setDefaultHomeCategory(category: HomeDiscoveryCategory) {
            state.value = state.value.copy(defaultHomeCategory = category)
        }

        override suspend fun setLibraryLayoutMode(layoutMode: LibraryLayoutMode) {
            state.value = state.value.copy(libraryLayoutMode = layoutMode)
        }

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun updateProfile(
            displayName: String,
            handle: String,
            bio: String,
            avatarUrl: String?,
        ) {
            val normalizedHandle = handle.trim().let { h ->
                when {
                    h.isEmpty() -> "@triack"
                    h.startsWith("@") -> h
                    else -> "@$h"
                }
            }
            state.value = state.value.copy(
                displayName = displayName.trim().ifEmpty { "Reader" },
                handle = normalizedHandle,
                bio = bio.trim(),
                avatarUrl = avatarUrl?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        override suspend fun setFavoriteMediaIds(ids: List<String>) {
            state.value = state.value.copy(favoriteMediaIds = ids.take(4).toImmutableList())
        }

        override suspend fun setYearlyGoalTarget(target: Int) {
            state.value = state.value.copy(yearlyGoalTarget = target)
        }

        override suspend fun setIncludeKeysInCloudSync(enabled: Boolean) {
            state.value = state.value.copy(includeKeysInCloudSync = enabled)
        }

        override suspend fun updateGoogleSyncAccount(
            email: String?,
            displayName: String?,
            photoUrl: String?,
            lastSyncedAtEpochMillis: Long?,
        ) {
            state.value = state.value.copy(
                googleAccountEmail = email,
                googleAccountName = displayName,
                googleAccountPhotoUrl = photoUrl,
                lastSyncedAtEpochMillis = lastSyncedAtEpochMillis,
            )
        }

        override suspend fun setLastSyncedAt(epochMillis: Long) {
            state.value = state.value.copy(lastSyncedAtEpochMillis = epochMillis)
        }
    }

    private class InMemoryTrackingRepository : MediaTrackingRepository {
        var seedRequested = false

        private val media = MediaItem(
            id = "manga_1",
            externalId = "30002",
            source = MediaSource.ANILIST,
            mediaType = MediaType.MANGA,
            title = "Berserk",
            totalUnits = 376,
            totalSeasons = 1,
            unitRuntimeMinutes = 12,
        )

        private val bundleFlow = MutableStateFlow(
            MediaDetailBundle(
                media = media,
                status = TrackingStatus(
                    mediaId = "manga_1",
                    state = TrackingState.IN_PROGRESS,
                    currentUnit = 3,
                    currentSeason = 1,
                ),
            ),
        )

        private val savedExtras = MutableStateFlow<List<MediaDetailBundle>>(emptyList())

        override fun observeTrackedLibrary(): Flow<ImmutableList<MediaDetailBundle>> =
            combine(bundleFlow, savedExtras) { primary, extras ->
                (listOf(primary) + extras).toImmutableList()
            }

        override fun observeMediaDetail(mediaId: String): Flow<MediaDetailBundle?> =
            bundleFlow.map { if (it.media.id == mediaId) it else null }

        override suspend fun saveOrImportMedia(
            media: MediaItem,
            initialState: TrackingState,
            nowEpochMillis: Long,
        ): MediaItem {
            if (media.id != this.media.id && savedExtras.value.none { it.media.id == media.id }) {
                savedExtras.value = savedExtras.value + MediaDetailBundle(
                    media = media,
                    status = TrackingStatus(
                        mediaId = media.id,
                        state = initialState,
                        currentUnit = 0,
                        currentSeason = 1,
                    ),
                )
            }
            return media
        }

        override suspend fun advanceTrackingAtomic(
            mediaId: String,
            targetUnit: Int,
            seasonNumber: Int,
            nowEpochMillis: Long,
        ): TrackingActionSnapshot {
            val prev = bundleFlow.value
            val updated = prev.copy(
                status = prev.status.copy(
                    currentUnit = targetUnit,
                    currentSeason = seasonNumber,
                    state = TrackingState.IN_PROGRESS,
                ),
            )
            bundleFlow.value = updated
            return TrackingActionSnapshot(
                mediaId = mediaId,
                previousStatus = prev.status,
                insertedLogIds = persistentListOf(101L),
                markedUnitsCount = 1,
                newCurrentUnit = targetUnit,
                newState = TrackingState.IN_PROGRESS,
                didComplete = false,
            )
        }

        override suspend fun markRangeAtomic(
            mediaId: String,
            fromUnitInclusive: Int,
            toUnitInclusive: Int,
            seasonNumber: Int,
            nowEpochMillis: Long,
        ): TrackingActionSnapshot {
            val prev = bundleFlow.value
            val high = maxOf(fromUnitInclusive, toUnitInclusive)
            val low = minOf(fromUnitInclusive, toUnitInclusive)
            val updatedLogs = (prev.loggedUnits + (low..high)).distinct().toImmutableList()
            bundleFlow.value = prev.copy(
                status = prev.status.copy(currentUnit = high, state = TrackingState.IN_PROGRESS),
                loggedUnits = updatedLogs,
            )
            return TrackingActionSnapshot(
                mediaId = mediaId,
                previousStatus = prev.status,
                insertedLogIds = (low..high).map { it.toLong() }.toImmutableList(),
                markedUnitsCount = high - low + 1,
                newCurrentUnit = high,
                newState = TrackingState.IN_PROGRESS,
                didComplete = false,
            )
        }

        override suspend fun rollbackTrackingAtomic(snapshot: TrackingActionSnapshot) {
            bundleFlow.value = bundleFlow.value.copy(status = snapshot.previousStatus)
        }

        override suspend fun toggleEpisodeUnitAtomic(
            mediaId: String,
            unitNumber: Int,
            seasonNumber: Int,
            markUpToHere: Boolean,
            nowEpochMillis: Long,
        ): TrackingActionSnapshot =
            markRangeAtomic(
                mediaId = mediaId,
                fromUnitInclusive = if (markUpToHere) 1 else unitNumber,
                toUnitInclusive = unitNumber,
                seasonNumber = seasonNumber,
                nowEpochMillis = nowEpochMillis,
            )

        override suspend fun updateTrackingMetadataAtomic(
            mediaId: String,
            state: TrackingState?,
            userRating: Float?,
            clearUserRating: Boolean,
            isPinned: Boolean?,
            notes: String?,
            nowEpochMillis: Long,
        ) {
            val prev = bundleFlow.value
            if (prev.media.id == mediaId) {
                bundleFlow.value = prev.copy(
                    status = prev.status.copy(
                        state = state ?: prev.status.state,
                        userRating = if (clearUserRating) null else (userRating ?: prev.status.userRating),
                        isPinned = isPinned ?: prev.status.isPinned,
                        notes = notes ?: prev.status.notes,
                    ),
                )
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
        ): MediaItem {
            val prev = bundleFlow.value
            val updatedMedia = prev.media.copy(
                title = title,
                totalUnits = totalUnits,
                totalPages = totalPages,
                totalSeasons = totalSeasons,
                posterUrl = posterUrl,
                creatorOrStudio = creatorOrStudio,
            )
            bundleFlow.value = prev.copy(media = updatedMedia)
            return updatedMedia
        }

        override suspend fun setBookUnitModeAtomic(
            mediaId: String,
            unitMode: BookTrackingUnit,
            nowEpochMillis: Long,
        ) {
            val prev = bundleFlow.value
            if (prev.media.id == mediaId) {
                bundleFlow.value = prev.copy(status = prev.status.copy(bookUnitMode = unitMode))
            }
        }

        override suspend fun updateMovieWatchedAtomic(
            mediaId: String,
            watched: Boolean,
            watchedAtEpochMillis: Long?,
            rewatchCount: Int?,
            nowEpochMillis: Long,
        ) {
            val prev = bundleFlow.value
            if (prev.media.id == mediaId) {
                bundleFlow.value = prev.copy(
                    status = prev.status.copy(
                        state = if (watched) TrackingState.COMPLETED else TrackingState.PLANNING,
                        completedAtEpochMillis = watchedAtEpochMillis,
                        rewatchCount = rewatchCount ?: prev.status.rewatchCount,
                    ),
                )
            }
        }

        override suspend fun startRewatchAtomic(mediaId: String, nowEpochMillis: Long) = Unit

        override suspend fun removeMediaAtomic(mediaId: String): DeletedMediaSnapshot? {
            if (mediaId == bundleFlow.value.media.id) {
                val cur = bundleFlow.value
                return DeletedMediaSnapshot(media = cur.media, status = cur.status)
            }
            val hit = savedExtras.value.firstOrNull { it.media.id == mediaId } ?: return null
            savedExtras.value = savedExtras.value.filterNot { it.media.id == mediaId }
            return DeletedMediaSnapshot(media = hit.media, status = hit.status)
        }

        override suspend fun restoreDeletedMediaAtomic(snapshot: DeletedMediaSnapshot) {
            if (snapshot.media.id != bundleFlow.value.media.id && savedExtras.value.none { it.media.id == snapshot.media.id }) {
                savedExtras.value = savedExtras.value + MediaDetailBundle(
                    media = snapshot.media,
                    status = snapshot.status,
                )
            }
        }

        override suspend fun seedShowcaseLibraryIfEmpty(nowEpochMillis: Long): Boolean {
            seedRequested = true
            return true
        }
    }

    @Test
    fun `LibraryViewModel persists layout mode, filters, sorts, and handles remove + undo`() =
        runTest(dispatcherRule.dispatcher) {
            val repo = InMemoryTrackingRepository()
            repo.saveOrImportMedia(
                MediaItem(
                    id = "book_1",
                    externalId = "OL1",
                    source = MediaSource.OPEN_LIBRARY,
                    mediaType = MediaType.BOOK,
                    title = "Dune",
                    totalUnits = 20,
                    totalPages = 600,
                ),
                initialState = TrackingState.COMPLETED,
            )
            val prefsStore = InMemoryUserPreferencesStore()
            val vm = LibraryViewModel(
                mediaTrackingRepository = repo,
                trackMediaUseCase = TrackMediaUseCase(repo),
                userPreferencesStore = prefsStore,
                defaultDispatcher = dispatcherRule.dispatcher,
            )

            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.filteredItems.size)

            vm.onIntent(LibraryIntent.SetLayoutMode(LibraryLayoutMode.POSTER_GRID))
            advanceUntilIdle()
            assertEquals(LibraryLayoutMode.POSTER_GRID, vm.uiState.value.layoutMode)
            assertEquals(LibraryLayoutMode.POSTER_GRID, prefsStore.preferencesFlow.value.libraryLayoutMode)

            vm.onIntent(LibraryIntent.FilterByStatus(LibraryStatusFilter.COMPLETED))
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.filteredItems.size)
            assertEquals("Dune", vm.uiState.value.filteredItems.first().media.title)

            vm.onIntent(LibraryIntent.FilterByStatus(LibraryStatusFilter.ALL))
            vm.onIntent(LibraryIntent.SelectSort(LibrarySortOption.TITLE_AZ))
            advanceUntilIdle()
            assertEquals("Berserk", vm.uiState.value.filteredItems.first().media.title)

            vm.effects.test {
                vm.onIntent(LibraryIntent.RemoveMediaFromLibrary("book_1"))
                advanceUntilIdle()
                val msg = awaitItem() as LibraryEffect.ShowMessage
                assertTrue(msg.canUndoDelete)
                assertEquals(1, vm.uiState.value.allItems.size)

                vm.onIntent(LibraryIntent.UndoRemoveMedia)
                advanceUntilIdle()
                assertEquals(2, vm.uiState.value.allItems.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private class FakeCloudSyncRepository : CloudSyncRepository {
        private val status = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.LocalOnly)
        override val syncStatusFlow: StateFlow<CloudSyncStatus> = status

        override fun resolveConfiguredGoogleClientId(): String = ""

        override suspend fun launchGoogleSignIn(context: android.content.Context): GoogleAuthLaunchResult =
            GoogleAuthLaunchResult.MissingClientId

        override suspend fun handleGoogleAuthCallbackUri(uri: android.net.Uri): Result<CloudSyncStatus.Synced> =
            Result.success(CloudSyncStatus.Synced(1000L))

        override suspend fun syncNow(): Result<CloudSyncStatus.Synced> =
            Result.success(CloudSyncStatus.Synced(1000L))

        override suspend fun signOutGoogle() {
            status.value = CloudSyncStatus.LocalOnly
        }

        override suspend fun exportBackupJson(includeApiKeys: Boolean): String = "{}"

        override suspend fun importBackupJson(rawJson: String): Result<Int> = Result.success(0)
    }
}
