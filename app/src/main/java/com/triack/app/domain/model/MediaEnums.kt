package com.triack.app.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class MediaType(
    val displayName: String,
    val unitSingular: String,
    val unitPlural: String,
    val isChapterBased: Boolean,
    val isEpisodicScreen: Boolean,
) {
    MOVIE(
        displayName = "Movie",
        unitSingular = "Film",
        unitPlural = "Films",
        isChapterBased = false,
        isEpisodicScreen = true,
    ),
    TV(
        displayName = "TV Series",
        unitSingular = "Episode",
        unitPlural = "Episodes",
        isChapterBased = false,
        isEpisodicScreen = true,
    ),
    ANIME(
        displayName = "Anime",
        unitSingular = "Episode",
        unitPlural = "Episodes",
        isChapterBased = false,
        isEpisodicScreen = true,
    ),
    DONGHUA(
        displayName = "Donghua",
        unitSingular = "Episode",
        unitPlural = "Episodes",
        isChapterBased = false,
        isEpisodicScreen = true,
    ),
    BOOK(
        displayName = "Book",
        unitSingular = "Page",
        unitPlural = "Pages",
        isChapterBased = true,
        isEpisodicScreen = false,
    ),
    MANGA(
        displayName = "Manga",
        unitSingular = "Chapter",
        unitPlural = "Chapters",
        isChapterBased = true,
        isEpisodicScreen = false,
    ),
    MANHWA(
        displayName = "Manhwa",
        unitSingular = "Chapter",
        unitPlural = "Chapters",
        isChapterBased = true,
        isEpisodicScreen = false,
    ),
    COMIC(
        displayName = "Comic",
        unitSingular = "Issue",
        unitPlural = "Issues",
        isChapterBased = true,
        isEpisodicScreen = false,
    ),
    OTHER(
        displayName = "Other",
        unitSingular = "Part",
        unitPlural = "Parts",
        isChapterBased = false,
        isEpisodicScreen = true,
    );

    companion object {
        fun fromNameOrDefault(name: String?): MediaType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OTHER
    }
}

@Immutable
enum class BookTrackingUnit(
    val singular: String,
    val plural: String,
) {
    PAGES("Page", "Pages"),
    CHAPTERS("Chapter", "Chapters"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): BookTrackingUnit =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PAGES
    }
}

@Immutable
enum class MediaSource(val displayName: String) {
    TMDB("TMDB"),
    ANILIST("AniList"),
    METRON("Metron"),
    OPEN_LIBRARY("Open Library"),
    GOOGLE_BOOKS("Google Books"),
    LOCAL("Triack"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): MediaSource =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: LOCAL
    }
}

@Immutable
enum class TrackingState(val displayName: String) {
    PLANNING("Plan to Start"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    PAUSED("On Hold"),
    DROPPED("Dropped"),
    REWATCHING("Rewatching"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): TrackingState =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PLANNING
    }
}
