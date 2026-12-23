package com.triack.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity
import com.triack.app.data.repository.RoomMediaTrackingRepository
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.usecase.TrackMediaUseCase
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackingDaoAndRepositoryTest {

    private lateinit var database: TriackDatabase
    private lateinit var dao: TrackingDao
    private lateinit var repository: RoomMediaTrackingRepository
    private lateinit var useCase: TrackMediaUseCase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TriackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.trackingDao()
        repository = RoomMediaTrackingRepository(
            database = database,
            trackingDao = dao,
            ioDispatcher = Dispatchers.Unconfined,
            defaultDispatcher = Dispatchers.Unconfined,
        )
        useCase = TrackMediaUseCase(repository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `empty database returns zero streak, zero hours, 90 heatmap days, and empty genres`() = runTest {
        assertEquals(0, dao.observeCurrentStreakDays().first())
        val summary = dao.observeTotalConsumptionSummary().first()
        assertEquals(0L, summary.totalMinutes)
        assertEquals(0L, summary.totalUnitsLogged)
        assertEquals(0, summary.completedTitles)
        assertEquals(90, dao.observeActivityHeatmap(89).first().size)
        assertTrue(dao.observeGenreDistribution().first().isEmpty())
    }

    @Test
    fun `Gaps and Islands streak SQL counts active consecutive days and ignores stale breaks`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = TimeUnit.DAYS.toMillis(1)

        dao.upsertMedia(sampleMedia(id = "show_1", totalUnits = 12, runtime = 30, genres = listOf("Sci-Fi", "Drama")))
        dao.upsertTrackingStatus(
            TrackingStatusEntity(
                mediaId = "show_1",
                state = TrackingState.IN_PROGRESS,
                currentUnit = 3,
                lastInteractedAtEpochMillis = now,
            ),
        )

        // Two logs yesterday + 1 two days ago + gap (day -4, -5) -> active streak must equal 2
        dao.insertLogs(
            listOf(
                TrackingLogEntity(mediaId = "show_1", unitNumber = 3, unitsDelta = 1, runtimeMinutesSnapshot = 30, loggedAtEpochMillis = now - 1 * dayMs),
                TrackingLogEntity(mediaId = "show_1", unitNumber = 2, unitsDelta = 1, runtimeMinutesSnapshot = 30, loggedAtEpochMillis = now - 1 * dayMs - 3_600_000L),
                TrackingLogEntity(mediaId = "show_1", unitNumber = 1, unitsDelta = 1, runtimeMinutesSnapshot = 30, loggedAtEpochMillis = now - 2 * dayMs),
                TrackingLogEntity(mediaId = "show_1", unitNumber = 0, unitsDelta = 1, runtimeMinutesSnapshot = 30, loggedAtEpochMillis = now - 5 * dayMs),
            ),
        )

        assertEquals(2, dao.observeCurrentStreakDays().first())
        assertEquals(120L, dao.observeTotalConsumptionSummary().first().totalMinutes)

        val heatmap = dao.observeActivityHeatmap(89).first()
        assertEquals(90, heatmap.size)
        assertEquals(4, heatmap.sumOf { it.totalUnits })

        val genres = dao.observeGenreDistribution().first()
        assertEquals(2, genres.size)
        assertTrue(genres.any { it.genre == "Sci-Fi" && it.totalMinutes == 120 })
        assertTrue(genres.any { it.genre == "Drama" && it.totalMinutes == 120 })
    }

    @Test
    fun `atomic track progress advances to completed and undo rolls back cleanly`() = runTest {
        val now = System.currentTimeMillis()
        dao.upsertMedia(sampleMedia(id = "anime_2", totalUnits = 3, runtime = 24, genres = listOf("Action")))
        dao.upsertTrackingStatus(
            TrackingStatusEntity(
                mediaId = "anime_2",
                state = TrackingState.IN_PROGRESS,
                currentUnit = 2,
                lastInteractedAtEpochMillis = now,
            ),
        )

        val before = repository.observeMediaDetail("anime_2").first()!!
        val snapshot = useCase.markNextUnit(before)

        assertEquals(3, snapshot.newCurrentUnit)
        assertEquals(TrackingState.COMPLETED, snapshot.newState)
        assertTrue(snapshot.didComplete)

        val afterAdvance = repository.observeMediaDetail("anime_2").first()!!
        assertEquals(TrackingState.COMPLETED, afterAdvance.status.state)
        assertEquals(1, afterAdvance.recentLogs.size)

        useCase.undo(snapshot)

        val afterUndo = repository.observeMediaDetail("anime_2").first()!!
        assertEquals(2, afterUndo.status.currentUnit)
        assertEquals(TrackingState.IN_PROGRESS, afterUndo.status.state)
        assertTrue(afterUndo.recentLogs.isEmpty())
    }

    @Test
    fun `markRange logs multiple units atomically and showcase seeds once`() = runTest {
        val seededFirst = repository.seedShowcaseLibraryIfEmpty()
        assertTrue(seededFirst)
        assertFalse(repository.seedShowcaseLibraryIfEmpty())

        val detail = repository.observeMediaDetail("anilist_manga_30002").first()!!
        val rangeSnap = useCase.markRange(
            mediaId = detail.media.id,
            fromUnitInclusive = 95,
            toUnitInclusive = 98,
            seasonNumber = 1,
        )
        assertEquals(4, rangeSnap.markedUnitsCount)
        assertEquals(98, rangeSnap.newCurrentUnit)

        val updated = repository.observeMediaDetail("anilist_manga_30002").first()!!
        assertEquals(98, updated.status.currentUnit)
        assertTrue((95..98).all { it in updated.loggedUnits })
    }

    @Test
    fun `Phase 3 toggleEpisode, editDetails, movieWatched, and remove + restore work atomically`() = runTest {
        val now = 1_750_000_000_000L
        dao.upsertMedia(sampleMedia(id = "tv_1", totalUnits = 10, runtime = 45, genres = listOf("Sci-Fi")))
        dao.upsertTrackingStatus(
            TrackingStatusEntity(
                mediaId = "tv_1",
                state = TrackingState.IN_PROGRESS,
                currentUnit = 0,
                currentSeason = 1,
                lastInteractedAtEpochMillis = now,
            ),
        )

        // Mark all up to episode 4
        val upToSnap = useCase.toggleEpisodeUnit("tv_1", unitNumber = 4, seasonNumber = 1, markUpToHere = true)
        assertEquals(4, upToSnap.newCurrentUnit)
        assertTrue((1..4).all { it in repository.observeMediaDetail("tv_1").first()!!.loggedUnits })

        // Toggle episode 4 off
        val uncheckedSnap = useCase.toggleEpisodeUnit("tv_1", unitNumber = 4, seasonNumber = 1, markUpToHere = false)
        assertEquals(3, uncheckedSnap.newCurrentUnit)

        // Edit details (rename + totalUnits + cover URL)
        val edited = useCase.updateMediaDetails(
            mediaId = "tv_1",
            title = "Andor",
            totalUnits = 12,
            totalPages = null,
            totalSeasons = 2,
            posterUrl = "https://img.example/andor.jpg",
            creatorOrStudio = "Tony Gilroy",
        )
        assertEquals("Andor", edited.title)
        assertEquals(12, edited.totalUnits)
        assertEquals("https://img.example/andor.jpg", edited.posterUrl)

        // Remove and undo restore cleanly restores media, status, and logs
        val deleted = repository.removeMediaAtomic("tv_1")!!
        assertEquals("Andor", deleted.media.title)
        assertEquals(null, repository.observeMediaDetail("tv_1").first())

        repository.restoreDeletedMediaAtomic(deleted)
        val restored = repository.observeMediaDetail("tv_1").first()!!
        assertEquals("Andor", restored.media.title)
        assertEquals(3, restored.status.currentUnit)
        assertEquals(3, restored.loggedUnits.size)
    }

    private fun sampleMedia(
        id: String,
        totalUnits: Int,
        runtime: Int,
        genres: List<String>,
    ): MediaEntity =
        MediaEntity(
            id = id,
            externalId = id,
            source = MediaSource.LOCAL,
            mediaType = MediaType.ANIME,
            title = "Sample $id",
            totalUnits = totalUnits,
            totalSeasons = 1,
            unitRuntimeMinutes = runtime,
            genres = genres,
            createdAtEpochMillis = 1_700_000_000_000L,
        )
}
