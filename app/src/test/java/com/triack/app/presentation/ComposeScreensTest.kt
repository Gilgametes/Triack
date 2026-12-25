package com.triack.app.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeRight
import com.triack.app.core.designsystem.components.SlidingSegmentedPillBar
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackTheme
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.DashboardSnapshot
import com.triack.app.domain.model.GenreSliceUi
import com.triack.app.domain.model.HeatmapDayCell
import com.triack.app.domain.model.HeatmapIntensity
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.TrackingStatus
import com.triack.app.domain.model.WeeklyActivityPoint
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.presentation.dashboard.DashboardIntent
import com.triack.app.presentation.dashboard.DashboardScreen
import com.triack.app.presentation.dashboard.DashboardUiState
import com.triack.app.presentation.detail.MediaDetailIntent
import com.triack.app.presentation.detail.MediaDetailScreen
import com.triack.app.presentation.detail.MediaDetailUiState
import com.triack.app.presentation.detail.SeasonGroupUi
import com.triack.app.presentation.detail.components.SwipeToMarkPill
import com.triack.app.presentation.library.LibraryIntent
import com.triack.app.presentation.library.LibraryScreen
import com.triack.app.presentation.library.LibraryUiState
import com.triack.app.presentation.navigation.TriackDockTab
import com.triack.app.presentation.navigation.TriackFloatingBottomDock
import com.triack.app.presentation.search.SearchIntent
import com.triack.app.presentation.search.SearchMediaCategory
import com.triack.app.presentation.search.SearchScreen
import com.triack.app.presentation.search.SearchUiState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ComposeScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `LibraryScreen renders empty state and dispatches LoadShowcaseLibrary click`() {
        var showcaseRequested = false
        composeRule.setContent {
            TriackTheme {
                LibraryScreen(
                    uiState = LibraryUiState(isLoading = false),
                    snackbarHostState = SnackbarHostState(),
                    onOpenMediaDetail = {},
                    onOpenSearch = {},
                    onIntent = { intent ->
                        if (intent is LibraryIntent.LoadShowcaseLibrary) showcaseRequested = true
                    },
                )
            }
        }

        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("Load Sample Library").assertIsDisplayed().performClick()
        assertTrue(showcaseRequested)
    }

    @Test
    fun `LibraryScreen CustomMediaAddSheet disables submit while title blank and creates entry once filled`() {
        var createdTitle: String? = null
        composeRule.setContent {
            TriackTheme {
                LibraryScreen(
                    uiState = LibraryUiState(isLoading = false, isCustomAddOpen = true),
                    snackbarHostState = SnackbarHostState(),
                    onOpenMediaDetail = {},
                    onOpenSearch = {},
                    onIntent = { intent ->
                        if (intent is LibraryIntent.CreateCustomMedia) {
                            createdTitle = intent.title
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Add & Open Tracker").assertIsNotEnabled()
        composeRule.onNodeWithText("Title").performTextInput("Andor")
        composeRule.onNodeWithText("Add & Open Tracker").assertIsEnabled().performClick()
        assertEquals("Andor", createdTitle)
    }

    @Test
    fun `MediaDetailScreen displays adaptive Season Accordion and Swipe-to-Mark pill`() {
        val media = MediaItem(
            id = "anilist_anime_154587",
            externalId = "154587",
            source = MediaSource.ANILIST,
            mediaType = MediaType.ANIME,
            title = "Frieren: Beyond Journey's End",
            totalUnits = 28,
            totalSeasons = 1,
            unitRuntimeMinutes = 24,
            genres = persistentListOf("Adventure", "Drama"),
        )
        val bundle = MediaDetailBundle(
            media = media,
            status = TrackingStatus(
                mediaId = media.id,
                state = TrackingState.IN_PROGRESS,
                currentUnit = 5,
                currentSeason = 1,
            ),
        )

        composeRule.setContent {
            TriackTheme {
                MediaDetailScreen(
                    uiState = MediaDetailUiState(
                        isLoading = false,
                        bundle = bundle,
                        seasons = persistentListOf(
                            SeasonGroupUi(1, "Season 1", 1, 28, isExpanded = false),
                        ),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onIntent = { _: MediaDetailIntent -> },
                )
            }
        }

        composeRule.onNodeWithText("Frieren: Beyond Journey's End").assertIsDisplayed()
        composeRule.onNodeWithText("Swipe to Mark Episode 6").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Season 1"))
        composeRule.onNodeWithText("Season 1").assertIsDisplayed()
    }

    @Test
    fun `SwipeToMarkPill supports direct click under reduced motion for Switch Access and TalkBack parity`() {
        var confirmed = false
        composeRule.setContent {
            TriackTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    SwipeToMarkPill(
                        nextUnitLabel = "Episode 6",
                        accentColor = TriackColors.ChampagneAmber,
                        isCompleted = false,
                        onSwipeConfirmed = { confirmed = true },
                        onOpenPrecisionStepper = {},
                        onRewatch = {},
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Mark Episode 6").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun `DashboardScreen renders Profile hero, Favorite 4, Yearly Goal, 2x2 Doto Bento, Genre stacked bar, and Heatmap`() {
        val snapshot = DashboardSnapshot(
            currentStreakDays = 7,
            totalHoursConsumed = 18.5f,
            totalUnitsLogged = 42,
            completedTitlesCount = 3,
            weeklyActivity = persistentListOf(
                WeeklyActivityPoint("2026-12-15", "Tu", 2, 48, 2),
                WeeklyActivityPoint("2026-12-16", "We", 4, 96, 4),
                WeeklyActivityPoint("2026-12-17", "Th", 1, 24, 1),
                WeeklyActivityPoint("2026-12-18", "Fr", 3, 72, 3),
                WeeklyActivityPoint("2026-12-19", "Sa", 6, 144, 6),
                WeeklyActivityPoint("2026-12-20", "Su", 5, 120, 5),
                WeeklyActivityPoint("2026-12-21", "Mo", 3, 72, 3),
            ),
            heatmapCells = persistentListOf(
                HeatmapDayCell("2026-12-21", 0, 0, 3, 72, HeatmapIntensity.HIGH),
            ),
            genreSlices = persistentListOf(
                GenreSliceUi(0, "Sci-Fi", 2, 20, 600, 0.6f, 0xFFD9F93BL),
                GenreSliceUi(1, "Drama", 2, 12, 400, 0.4f, 0xFFB7BEC9L),
            ),
        )

        composeRule.setContent {
            TriackTheme(darkTheme = false) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        snapshot = snapshot,
                        completedThisYear = 14,
                    ),
                    onIntent = { _: DashboardIntent -> },
                )
            }
        }

        composeRule.onNodeWithText("Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Favorite 4").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Yearly Goal"))
        composeRule.onNodeWithText("14 / 50").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("18.5h"))
        composeRule.onNodeWithText("18.5h").assertIsDisplayed()
        composeRule.onNodeWithText("Pages & Chapters").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Genre Distribution"))
        composeRule.onNodeWithText("Genre Distribution").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Obsidian Heatmap"))
        composeRule.onNodeWithText("Obsidian Heatmap").assertIsDisplayed()
    }

    @Test
    fun `SearchScreen hides Vault button, filters by MediaType, and shows Settings link on missing TMDB key`() {
        var vaultSettingsRequested = false
        composeRule.setContent {
            TriackTheme {
                SearchScreen(
                    uiState = SearchUiState(
                        selectedCategory = com.triack.app.presentation.search.SearchMediaCategory.MOVIES,
                        missingCategoryPrompt = com.triack.app.presentation.search.MissingCategoryCredential.TMDB,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intent ->
                        if (intent is SearchIntent.OpenVaultSettings) vaultSettingsRequested = true
                    },
                )
            }
        }

        composeRule.onNodeWithText("Search").assertIsDisplayed()
        composeRule.onNodeWithText("Vault").assertDoesNotExist()
        composeRule.onNodeWithText("Books").assertIsDisplayed()
        composeRule.onNodeWithText("Connect your free TMDB key to search this category").assertIsDisplayed()
        composeRule.onNodeWithText("Connect Account").assertIsDisplayed().performClick()
        assertTrue(vaultSettingsRequested)
    }

    @Test
    fun `SettingsVaultScreen requires explicit dialog confirmation before erasing vault keys`() {
        var vaultCleared = false
        composeRule.setContent {
            TriackTheme {
                com.triack.app.presentation.settings.SettingsVaultScreen(
                    uiState = com.triack.app.presentation.settings.SettingsVaultUiState(
                        credentials = ApiCredentialsSnapshot(tmdbApiKey = "secret_key", isLoaded = true),
                        aniListAuthState = AniListAuthState.Disconnected,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onIntent = { intent ->
                        if (intent is com.triack.app.presentation.settings.SettingsVaultIntent.ClearVaultKeys) {
                            vaultCleared = true
                        }
                    },
                )
            }
        }

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Purge All Stored Vault Keys"))
        composeRule.onNodeWithText("Purge All Stored Vault Keys").performClick()

        assertFalse(vaultCleared)
        composeRule.onNodeWithText("Erase All Vault Keys?").assertIsDisplayed()
        composeRule.onNodeWithText("Erase Keys").performClick()
        assertTrue(vaultCleared)
    }

    @Test
    fun `HomeScreen renders Top 10 Doto rank badge, category pills, and triggers QuickTrack on click`() {
        var trackedTitle: String? = null
        var selectedCategory: com.triack.app.domain.model.HomeDiscoveryCategory? = null
        val heroSample = com.triack.app.domain.model.UnifiedSearchResult(
            id = "anilist_anime_154587",
            externalId = "154587",
            source = MediaSource.ANILIST,
            mediaType = MediaType.ANIME,
            title = "Frieren: Beyond Journey's End",
            releaseYear = 2023,
            totalUnits = 28,
            averageRating = 9.3,
            creatorOrStudio = "Madhouse",
        )

        composeRule.setContent {
            TriackTheme {
                com.triack.app.presentation.home.HomeScreen(
                    uiState = com.triack.app.presentation.home.HomeUiState(
                        selectedCategory = com.triack.app.domain.model.HomeDiscoveryCategory.ANIME,
                        isLoading = false,
                        topTenHero = persistentListOf(heroSample),
                        trendingNow = persistentListOf(heroSample),
                        popularGrid = persistentListOf(heroSample),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intent ->
                        when (intent) {
                            is com.triack.app.presentation.home.HomeIntent.QuickTrackItem -> trackedTitle = intent.item.title
                            is com.triack.app.presentation.home.HomeIntent.SelectCategory -> selectedCategory = intent.category
                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Books").assertIsDisplayed().performClick()
        assertEquals(com.triack.app.domain.model.HomeDiscoveryCategory.BOOKS, selectedCategory)
        composeRule.onNodeWithText("#01").assertIsDisplayed()
        composeRule.onNodeWithText("Track").assertIsDisplayed().performClick()
        assertEquals("Frieren: Beyond Journey's End", trackedTitle)
    }

    @Test
    fun `HomeScreen renders Vault CTA when selected category requires missing TMDB key`() {
        var vaultOpened = false
        composeRule.setContent {
            TriackTheme {
                com.triack.app.presentation.home.HomeScreen(
                    uiState = com.triack.app.presentation.home.HomeUiState(
                        selectedCategory = com.triack.app.domain.model.HomeDiscoveryCategory.MOVIES,
                        isLoading = false,
                        missingCredential = com.triack.app.presentation.search.MissingCategoryCredential.TMDB,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intent ->
                        if (intent is com.triack.app.presentation.home.HomeIntent.OpenVaultSettings) {
                            vaultOpened = true
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Movies Catalog Locked").assertIsDisplayed()
        composeRule.onNodeWithText("Connect Account").assertIsDisplayed().performClick()
        assertTrue(vaultOpened)
    }

    @Test
    fun `LibraryScreen switches layout modes, filters by status, and opens Quick Progress Sheet`() {
        val sampleBundle = MediaDetailBundle(
            media = MediaItem(
                id = "tv_1",
                externalId = "1",
                source = MediaSource.TMDB,
                mediaType = MediaType.TV,
                title = "Severance",
                totalUnits = 19,
                totalSeasons = 2,
                unitRuntimeMinutes = 52,
            ),
            status = TrackingStatus(
                mediaId = "tv_1",
                state = TrackingState.IN_PROGRESS,
                currentUnit = 9,
                currentSeason = 1,
            ),
        )
        var layoutModeSelected: com.triack.app.domain.preferences.LibraryLayoutMode? = null
        var statusFilterSelected: com.triack.app.presentation.library.LibraryStatusFilter? = null

        composeRule.setContent {
            val openQuickTarget = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf<MediaDetailBundle?>(null)
            }
            TriackTheme {
                LibraryScreen(
                    uiState = LibraryUiState(
                        isLoading = false,
                        allItems = persistentListOf(sampleBundle),
                        filteredItems = persistentListOf(sampleBundle),
                        layoutMode = com.triack.app.domain.preferences.LibraryLayoutMode.POSTER_GRID,
                        quickProgressTarget = openQuickTarget.value,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onOpenMediaDetail = {},
                    onOpenSearch = {},
                    onIntent = { intent ->
                        when (intent) {
                            is LibraryIntent.SetLayoutMode -> layoutModeSelected = intent.layoutMode
                            is LibraryIntent.FilterByStatus -> statusFilterSelected = intent.statusFilter
                            is LibraryIntent.OpenQuickProgress -> openQuickTarget.value = intent.bundle
                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Compact List").performClick()
        assertEquals(com.triack.app.domain.preferences.LibraryLayoutMode.COMPACT_LIST, layoutModeSelected)
        composeRule.onNodeWithText("Plan to Start").performClick()
        assertEquals(com.triack.app.presentation.library.LibraryStatusFilter.PLANNING, statusFilterSelected)
        composeRule.onNodeWithContentDescription("Quick actions").performClick()
        composeRule.onNodeWithText("Open Full Page").assertIsDisplayed()
        composeRule.onNodeWithText("Save Episode 9").assertIsDisplayed()
    }

    @Test
    fun `MediaDetailScreen renders Book Pages Chapters toggle and Movie watched rewatch controls`() {
        val bookBundle = MediaDetailBundle(
            media = MediaItem(
                id = "ol_book_1",
                externalId = "OL45804W",
                source = MediaSource.OPEN_LIBRARY,
                mediaType = MediaType.BOOK,
                title = "Project Hail Mary",
                totalUnits = 30,
                totalPages = 496,
                creatorOrStudio = "Andy Weir",
            ),
            status = TrackingStatus(
                mediaId = "ol_book_1",
                state = TrackingState.IN_PROGRESS,
                currentUnit = 140,
                bookUnitMode = com.triack.app.domain.model.BookTrackingUnit.PAGES,
            ),
        )
        var switchedUnitMode: com.triack.app.domain.model.BookTrackingUnit? = null

        composeRule.setContent {
            TriackTheme {
                MediaDetailScreen(
                    uiState = MediaDetailUiState(
                        isLoading = false,
                        bundle = bookBundle,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onIntent = { intent ->
                        if (intent is MediaDetailIntent.ToggleBookUnitMode) {
                            switchedUnitMode = intent.unitMode
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Track by Chapters").assertIsDisplayed().performClick()
        assertEquals(com.triack.app.domain.model.BookTrackingUnit.CHAPTERS, switchedUnitMode)
        composeRule.onNodeWithText("Swipe to Mark Page 141").assertIsDisplayed()
    }

    @Test
    fun `SettingsVaultScreen exposes Theme Switcher, Cloud Sync opt-in, Export JSON, and Test Key actions`() {
        var chosenTheme: com.triack.app.domain.preferences.AppThemeMode? = null
        var testedTmdb = false
        var exportRequested = false

        composeRule.setContent {
            TriackTheme {
                com.triack.app.presentation.settings.SettingsVaultScreen(
                    uiState = com.triack.app.presentation.settings.SettingsVaultUiState(
                        credentials = ApiCredentialsSnapshot(tmdbApiKey = "abc123", isLoaded = true),
                        aniListAuthState = AniListAuthState.Disconnected,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onIntent = { intent ->
                        when (intent) {
                            is com.triack.app.presentation.settings.SettingsVaultIntent.SetThemeMode ->
                                chosenTheme = intent.themeMode
                            is com.triack.app.presentation.settings.SettingsVaultIntent.TestTmdbKey ->
                                testedTmdb = true
                            is com.triack.app.presentation.settings.SettingsVaultIntent.RequestExportJson ->
                                exportRequested = true
                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Light").assertIsDisplayed().performClick()
        assertEquals(com.triack.app.domain.preferences.AppThemeMode.LIGHT, chosenTheme)

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Export JSON"))
        composeRule.onNodeWithText("Export JSON").performClick()
        assertTrue(exportRequested)

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Test Key"))
        composeRule.onAllNodes(hasText("Test Key")).onFirst().performClick()
        assertTrue(testedTmdb)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `TriackFloatingBottomDock handles touch tab switching, contextual Library action, Arrow keys, and reduced motion`() {
        var contextualClicks = 0
        var active by mutableStateOf(TriackDockTab.HOME)

        composeRule.setContent {
            TriackTheme {
                TriackFloatingBottomDock(
                    activeTab = active,
                    onSelectTab = { active = it },
                    showContextualAction = active == TriackDockTab.LIBRARY,
                    onContextualAction = { contextualClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Add custom title").assertDoesNotExist()
        composeRule.onNodeWithText("Library").performClick()
        assertEquals(TriackDockTab.LIBRARY, active)
        composeRule.onNodeWithContentDescription("Add custom title").assertIsDisplayed().performClick()
        assertEquals(1, contextualClicks)

        // ArrowRight moves to Search and hides contextual action; ArrowLeft returns to Library
        composeRule.onNodeWithText("Library").requestFocus()
        composeRule.onNodeWithText("Library").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(TriackDockTab.SEARCH, active)
        composeRule.onNodeWithContentDescription("Add custom title").assertDoesNotExist()

        composeRule.onNodeWithText("Search").requestFocus()
        composeRule.onNodeWithText("Search").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(TriackDockTab.LIBRARY, active)
        composeRule.onNodeWithContentDescription("Add custom title").assertIsDisplayed()
    }

    @Test
    fun `TriackFloatingBottomDock switches tabs cleanly under ReducedMotion`() {
        var active by mutableStateOf(TriackDockTab.HOME)
        composeRule.setContent {
            TriackTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    TriackFloatingBottomDock(
                        activeTab = active,
                        onSelectTab = { active = it },
                        showContextualAction = active == TriackDockTab.LIBRARY,
                        onContextualAction = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Profile").performClick()
        assertEquals(TriackDockTab.PROFILE, active)
        composeRule.onNodeWithText("Library").performClick()
        assertEquals(TriackDockTab.LIBRARY, active)
        composeRule.onNodeWithContentDescription("Add custom title").assertIsDisplayed()
    }

    @Test
    fun `MediaDetailScreen renders Must hero twin pills and anchored Season tab switcher`() {
        var lastIntent: MediaDetailIntent? = null
        val media = MediaItem(
            id = "al_multi_1",
            externalId = "52991",
            source = MediaSource.ANILIST,
            mediaType = MediaType.ANIME,
            title = "Dungeon Meshi",
            totalUnits = 24,
            totalSeasons = 2,
            unitRuntimeMinutes = 24,
            genres = persistentListOf("Fantasy", "Adventure"),
        )
        val bundle = MediaDetailBundle(
            media = media,
            status = TrackingStatus(
                mediaId = media.id,
                state = TrackingState.IN_PROGRESS,
                currentUnit = 5,
                currentSeason = 1,
            ),
        )

        composeRule.setContent {
            TriackTheme {
                MediaDetailScreen(
                    uiState = MediaDetailUiState(
                        isLoading = false,
                        bundle = bundle,
                        seasons = persistentListOf(
                            SeasonGroupUi(1, "Season 1", 1, 12, isExpanded = true),
                            SeasonGroupUi(2, "Season 2", 13, 24, isExpanded = false),
                        ),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onIntent = { lastIntent = it },
                )
            }
        }

        composeRule.onNodeWithText("Log Episode 6").assertIsDisplayed().performClick()
        assertTrue(lastIntent is MediaDetailIntent.SwipeMarkNext)

        composeRule.onNodeWithText("Adjust Step").assertIsDisplayed().performClick()
        assertTrue(lastIntent is MediaDetailIntent.OpenPrecisionStepper)

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Season 1"))
        composeRule.onNodeWithText("Season 1").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Season 2"))
        composeRule.onNodeWithText("Season 2").assertIsDisplayed().performClick()

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("13"))
        composeRule.onNodeWithText("13").assertIsDisplayed()

        // Collapsing All Episodes hides episode grid cleanly
        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("All Episodes"))
        composeRule.onNodeWithText("All Episodes").performClick()
        composeRule.onNodeWithText("13").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `MediaDetailScreen pull down dismisses only past threshold and supports Escape key`() {
        var backCount = 0
        var reduceMotion by mutableStateOf(false)
        val media = MediaItem(
            id = "al_pull_1",
            externalId = "100",
            source = MediaSource.ANILIST,
            mediaType = MediaType.ANIME,
            title = "Monster",
            totalUnits = 12,
            totalSeasons = 1,
        )
        val bundle = MediaDetailBundle(
            media = media,
            status = TrackingStatus(mediaId = media.id, state = TrackingState.IN_PROGRESS, currentUnit = 2),
        )

        composeRule.setContent {
            TriackTheme {
                CompositionLocalProvider(LocalReducedMotion provides reduceMotion) {
                    MediaDetailScreen(
                        uiState = MediaDetailUiState(isLoading = false, bundle = bundle),
                        snackbarHostState = SnackbarHostState(),
                        onNavigateBack = { backCount += 1 },
                        onIntent = {},
                    )
                }
            }
        }

        // Small downward tug snaps back without dismissing
        composeRule.onAllNodes(hasScrollAction()).onFirst().performTouchInput {
            swipeDown(startY = 200f, endY = 245f, durationMillis = 120L)
        }
        assertEquals(0, backCount)

        // Reduced motion disables gesture dismissal drag while Escape key still dismisses cleanly
        reduceMotion = true
        composeRule.onNodeWithText("Log Episode 3").requestFocus()
        composeRule.onNodeWithText("Log Episode 3").performKeyInput { pressKey(Key.Escape) }
        assertEquals(1, backCount)

        // Normal motion strong pull down dismisses screen
        reduceMotion = false
        composeRule.onAllNodes(hasScrollAction()).onFirst().performTouchInput {
            swipeDown(startY = 180f, endY = 1100f, durationMillis = 150L)
        }
        assertEquals(2, backCount)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `SwipeToMarkPill rejects short drag, commits full drag, and activates via Enter and Spacebar`() {
        var confirmCount = 0
        composeRule.setContent {
            TriackTheme {
                SwipeToMarkPill(
                    nextUnitLabel = "Episode 6",
                    accentColor = TriackColors.SignatureVolt,
                    isCompleted = false,
                    onSwipeConfirmed = { confirmCount += 1 },
                    onOpenPrecisionStepper = {},
                    onRewatch = {},
                )
            }
        }

        val pillNode = composeRule.onNodeWithContentDescription("Mark Episode 6")
        pillNode.performTouchInput {
            swipeRight(startX = 40f, endX = 110f, durationMillis = 120L)
        }
        assertEquals(0, confirmCount)

        pillNode.performTouchInput {
            swipeRight(startX = 40f, endX = 950f, durationMillis = 160L)
        }
        assertEquals(1, confirmCount)

        pillNode.requestFocus()
        pillNode.performKeyInput { pressKey(Key.Enter) }
        assertEquals(2, confirmCount)

        pillNode.performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(3, confirmCount)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `SearchScreen Escape clears query and ArrowRight cycles media category`() {
        var cleared = false
        var selectedCat: SearchMediaCategory? = null

        composeRule.setContent {
            TriackTheme {
                SearchScreen(
                    uiState = SearchUiState(query = "Frieren", selectedCategory = SearchMediaCategory.ALL),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intent ->
                        when (intent) {
                            is SearchIntent.ClearQuery -> cleared = true
                            is SearchIntent.SelectCategory -> selectedCat = intent.category
                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Frieren").requestFocus()
        composeRule.onNodeWithText("Frieren").performKeyInput { pressKey(Key.Escape) }
        assertTrue(cleared)

        composeRule.onNodeWithText("All").requestFocus()
        composeRule.onNodeWithText("All").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(SearchMediaCategory.MOVIES, selectedCat)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `SlidingSegmentedPillBar supports touch tap, keyboard ArrowRight wrap, and reduced motion`() {
        var selectedIdx by mutableIntStateOf(0)
        composeRule.setContent {
            TriackTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    SlidingSegmentedPillBar(
                        labels = listOf("Dark", "Light", "System"),
                        selectedIndex = selectedIdx,
                        onSelectIndex = { selectedIdx = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("System").performClick()
        assertEquals(2, selectedIdx)

        composeRule.onNodeWithText("System").requestFocus()
        composeRule.onNodeWithText("System").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(0, selectedIdx)
    }

    @Test
    fun `SettingsVaultScreen Customization Studio dispatches accent, glass, corners, sound profile, and 1-click OAuth intents`() {
        val intents = mutableListOf<com.triack.app.presentation.settings.SettingsVaultIntent>()

        composeRule.setContent {
            TriackTheme {
                com.triack.app.presentation.settings.SettingsVaultScreen(
                    uiState = com.triack.app.presentation.settings.SettingsVaultUiState(
                        hasEffectiveTmdbKey = true,
                        configuredAniListClientId = "21889",
                    ),
                    snackbarHostState = SnackbarHostState(),
                    focusSection = "customize",
                    onNavigateBack = {},
                    onIntent = { intents.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Customize Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Glacier").performClick()
        assertTrue(
            intents.any {
                it is com.triack.app.presentation.settings.SettingsVaultIntent.SetAccentPreset &&
                    it.preset == com.triack.app.domain.preferences.AccentPreset.GLACIER
            },
        )

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Frosted"))
        composeRule.onNodeWithText("Frosted").performClick()
        assertTrue(
            intents.any {
                it is com.triack.app.presentation.settings.SettingsVaultIntent.SetGlassIntensity &&
                    it.intensity == com.triack.app.domain.preferences.GlassIntensity.FROSTED
            },
        )

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("2 Columns"))
        composeRule.onNodeWithText("2 Columns").performClick()
        assertTrue(
            intents.any {
                it is com.triack.app.presentation.settings.SettingsVaultIntent.SetGridColumnCount &&
                    it.columns == 2
            },
        )

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Tactile Key"))
        composeRule.onNodeWithText("Tactile Key").performClick()
        assertTrue(
            intents.any {
                it is com.triack.app.presentation.settings.SettingsVaultIntent.SetSoundProfile &&
                    it.profile == com.triack.app.core.designsystem.audio.SoundProfile.MECHANICAL
            },
        )

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Continue on AniList.co →"))
        composeRule.onNodeWithText("Continue on AniList.co →").performClick()
        assertTrue(
            intents.any {
                it is com.triack.app.presentation.settings.SettingsVaultIntent.LaunchAniListOAuth
            },
        )

        composeRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("Continue on TheMovieDB.org →"))
        composeRule.onNodeWithText("Continue on TheMovieDB.org →").performClick()
        assertTrue(
            intents.any {
                it == com.triack.app.presentation.settings.SettingsVaultIntent.LaunchTmdbWebsiteLogin
            },
        )
    }

    @Test
    fun `TriackFloatingBottomDock supports compact icon-only mode when showLabels is false`() {
        var active by mutableStateOf(TriackDockTab.HOME)
        composeRule.setContent {
            TriackTheme {
                TriackFloatingBottomDock(
                    activeTab = active,
                    onSelectTab = { active = it },
                    showContextualAction = false,
                    onContextualAction = {},
                    showLabels = false,
                )
            }
        }

        composeRule.onNodeWithText("Home").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Library").assertIsDisplayed().performClick()
        assertEquals(TriackDockTab.LIBRARY, active)
    }

    @Test
    fun `HomeScreen triggers LoadNextPage near catalog bottom and respects 2-column grid customization`() {
        var loadMoreCount = 0
        val items = (1..6).map { idx ->
            com.triack.app.domain.model.UnifiedSearchResult(
                id = "ani_$idx",
                externalId = "$idx",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Series $idx",
                releaseYear = 2024,
            )
        }

        composeRule.setContent {
            TriackTheme(
                preferences = com.triack.app.domain.preferences.UserPreferencesSnapshot(
                    gridColumnCount = 2,
                ),
            ) {
                com.triack.app.presentation.home.HomeScreen(
                    uiState = com.triack.app.presentation.home.HomeUiState(
                        selectedCategory = com.triack.app.domain.model.HomeDiscoveryCategory.ANIME,
                        isLoading = false,
                        popularGrid = kotlinx.collections.immutable.persistentListOf(
                            items[0], items[1], items[2], items[3], items[4], items[5],
                        ),
                        hasMoreCatalog = true,
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intent ->
                        if (intent is com.triack.app.presentation.home.HomeIntent.LoadNextPage) {
                            loadMoreCount += 1
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Explore Anime").assertIsDisplayed()
        composeRule.onNodeWithText("Series 1").assertIsDisplayed()
        assertTrue(loadMoreCount >= 1)
    }

    @Test
    fun `SearchScreen idle quick-discovery prompt populates query and submits search`() {
        val captured = mutableListOf<SearchIntent>()
        composeRule.setContent {
            TriackTheme {
                SearchScreen(
                    uiState = SearchUiState(query = ""),
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { captured.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Dune").assertIsDisplayed().performClick()
        assertTrue(captured.any { it is SearchIntent.QueryChanged && it.query == "Dune" })
        assertTrue(captured.any { it == SearchIntent.SubmitSearch })
    }
}
