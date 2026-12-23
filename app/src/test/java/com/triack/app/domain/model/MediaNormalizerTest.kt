package com.triack.app.domain.model

import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaNormalizerTest {

    @Test
    fun `sanitizeCreator removes raw provider names while preserving real studios and authors`() {
        assertNull(MediaNormalizer.sanitizeCreator("TMDB"))
        assertNull(MediaNormalizer.sanitizeCreator("anilist"))
        assertNull(MediaNormalizer.sanitizeCreator("Metron"))
        assertNull(MediaNormalizer.sanitizeCreator("OpenLibrary"))
        assertNull(MediaNormalizer.sanitizeCreator("Google Books"))
        assertNull(MediaNormalizer.sanitizeCreator("   "))

        assertEquals("Madhouse", MediaNormalizer.sanitizeCreator("Madhouse"))
        assertEquals("Andy Weir", MediaNormalizer.sanitizeCreator("Andy Weir"))
    }

    @Test
    fun `formatSearchSubtitle pluralizes cleanly and never prints Watches or 1 Chapters`() {
        val mangaSingle = UnifiedSearchResult(
            id = "m1",
            externalId = "1",
            source = MediaSource.ANILIST,
            mediaType = MediaType.MANGA,
            title = "Supernatural Sumio",
            totalUnits = 1,
        )
        assertEquals("Manga · 1 Chapter", MediaNormalizer.formatSearchSubtitle(mangaSingle))

        val animePlural = UnifiedSearchResult(
            id = "a1",
            externalId = "2",
            source = MediaSource.ANILIST,
            mediaType = MediaType.ANIME,
            title = "Supernatural: The Anime Series",
            releaseYear = 2011,
            totalUnits = 22,
            creatorOrStudio = "Madhouse",
        )
        assertEquals("Anime · 2011 · 22 Episodes", MediaNormalizer.formatSearchSubtitle(animePlural))

        val movieNoRuntime = UnifiedSearchResult(
            id = "mv1",
            externalId = "3",
            source = MediaSource.TMDB,
            mediaType = MediaType.MOVIE,
            title = "Supernatural",
            releaseYear = 2025,
            totalUnits = 1,
            unitRuntimeMinutes = 0,
            creatorOrStudio = "TMDB",
        )
        assertEquals("Movie · 2025", MediaNormalizer.formatSearchSubtitle(movieNoRuntime))

        val movieWithRuntime = movieNoRuntime.copy(unitRuntimeMinutes = 114)
        assertEquals("Movie · 2025 · 1h 54m", MediaNormalizer.formatSearchSubtitle(movieWithRuntime))

        val book = UnifiedSearchResult(
            id = "b1",
            externalId = "4",
            source = MediaSource.OPEN_LIBRARY,
            mediaType = MediaType.BOOK,
            title = "Project Hail Mary",
            releaseYear = 2021,
            totalUnits = 496,
            totalPages = 496,
            creatorOrStudio = "Andy Weir",
        )
        assertEquals("Book · 2021 · 496 Pages", MediaNormalizer.formatSearchSubtitle(book))
    }

    @Test
    fun `deduplicateAndRank merges cross-provider duplicates and ranks exact title matches highest`() {
        val candidates = listOf(
            UnifiedSearchResult(
                id = "tmdb_tv_sup_anime",
                externalId = "999",
                source = MediaSource.TMDB,
                mediaType = MediaType.TV,
                title = "Supernatural: The Anime Series",
                releaseYear = 2011,
                creatorOrStudio = "TMDB",
                popularityScore = 25.0,
            ),
            UnifiedSearchResult(
                id = "anilist_anime_sup_anime",
                externalId = "8986",
                source = MediaSource.ANILIST,
                mediaType = MediaType.ANIME,
                title = "Supernatural: The Anime Series",
                releaseYear = 2011,
                totalUnits = 22,
                averageRating = 7.2,
                creatorOrStudio = "Madhouse",
                popularityScore = 210.0,
            ),
            UnifiedSearchResult(
                id = "tmdb_tv_supernatural",
                externalId = "1622",
                source = MediaSource.TMDB,
                mediaType = MediaType.TV,
                title = "Supernatural",
                releaseYear = 2005,
                averageRating = 8.3,
                posterUrl = "https://img.example/sup.jpg",
                popularityScore = 450.0,
            ),
            UnifiedSearchResult(
                id = "openlib_book_supernatural",
                externalId = "OL123W",
                source = MediaSource.OPEN_LIBRARY,
                mediaType = MediaType.BOOK,
                title = "Supernatural",
                releaseYear = 2005,
                totalUnits = 310,
                totalPages = 310,
                creatorOrStudio = "Graham Hancock",
                genres = persistentListOf("History"),
            ),
        )

        val ranked = MediaNormalizer.deduplicateAndRank("supernatural", candidates)
        assertEquals(3, ranked.size)
        assertEquals("Supernatural", ranked.first().title)

        val animeMerged = ranked.single { it.title == "Supernatural: The Anime Series" }
        assertEquals(MediaType.ANIME, animeMerged.mediaType)
        assertEquals(22, animeMerged.totalUnits)
        assertEquals("Madhouse", animeMerged.creatorOrStudio)
    }
}
