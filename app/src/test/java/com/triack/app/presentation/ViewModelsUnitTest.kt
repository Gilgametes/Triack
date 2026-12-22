package com.triack.app.presentation

import app.cash.turbine.test
import androidx.lifecycle.SavedStateHandle
import com.apollographql.apollo.ApolloClient
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.domain.model.DashboardSnapshot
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
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.usecase.TrackMediaUseCase
import com.triack.app.presentation.dashboard.DashboardIntent
import com.triack.app.presentation.dashboard.DashboardViewModel
import com.triack.app.presentation.detail.MediaDetailEffect
import com.triack.app.presentation.detail.MediaDetailIntent
import com.triack.app.presentation.detail.MediaDetailViewModel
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
    fun `DashboardViewModel toggles genre selection and invokes showcase seed`() =
        runTest(dispatcherRule.dispatcher) {
            val repo = InMemoryTrackingRepository()
            val analyticsRepo = object : DashboardAnalyticsRepository {
                override fun observeDashboardSnapshot(): Flow<DashboardSnapshot> =
                    flowOf(DashboardSnapshot(currentStreakDays = 4, totalHoursConsumed = 6.5f))
            }
            val vm = DashboardViewModel(
                analyticsRepository = analyticsRepo,
                mediaTrackingRepository = repo,
            )

            advanceUntilIdle()
            assertEquals(4, vm.uiState.value.snapshot.currentStreakDays)

            vm.onIntent(DashboardIntent.SelectGenreSlice(1))
            assertEquals(1, vm.uiState.value.selectedGenreIndex)
            vm.onIntent(DashboardIntent.SelectGenreSlice(1))
            assertEquals(null, vm.uiState.value.selectedGenreIndex)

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
                aniListOAuthManager = AniListOAuthManager(
                    deepLinkBus = AniListDeepLinkBus(),
                    apolloClient = ApolloClient.Builder().serverUrl("https://localhost/").build(),
                    secureKeyStore = fakeKeyStore,
                ),
            )

            vm.onIntent(SearchIntent.QueryChanged("frieren"))
            vm.onIntent(SearchIntent.SubmitSearch)
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.visibleSections.size)

            vm.onIntent(SearchIntent.SelectSourceFilter(MediaSource.TMDB))
            assertEquals(1, vm.uiState.value.visibleSections.size)
            assertEquals(MediaSource.TMDB, vm.uiState.value.visibleSections.first().source)

            vm.onIntent(SearchIntent.ClearQuery)
            assertEquals(0, vm.uiState.value.visibleSections.size)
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

        override fun observeTrackedLibrary(): Flow<ImmutableList<MediaDetailBundle>> =
            bundleFlow.map { persistentListOf(it) }

        override fun observeMediaDetail(mediaId: String): Flow<MediaDetailBundle?> =
            bundleFlow.map { if (it.media.id == mediaId) it else null }

        override suspend fun saveOrImportMedia(
            media: MediaItem,
            initialState: TrackingState,
            nowEpochMillis: Long,
        ): MediaItem = media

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

        override suspend fun updateTrackingMetadataAtomic(
            mediaId: String,
            state: TrackingState?,
            userRating: Float?,
            clearUserRating: Boolean,
            isPinned: Boolean?,
            notes: String?,
            nowEpochMillis: Long,
        ) = Unit

        override suspend fun startRewatchAtomic(mediaId: String, nowEpochMillis: Long) = Unit

        override suspend fun seedShowcaseLibraryIfEmpty(nowEpochMillis: Long): Boolean {
            seedRequested = true
            return true
        }
    }
}
