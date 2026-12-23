package com.triack.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class UnifiedSearchResult(
    val id: String,
    val externalId: String,
    val source: MediaSource,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String? = null,
    val synopsis: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: Int? = null,
    val totalUnits: Int? = null,
    val totalPages: Int? = null,
    val totalSeasons: Int? = null,
    val unitRuntimeMinutes: Int = 24,
    val genres: ImmutableList<String> = persistentListOf(),
    val averageRating: Double? = null,
    val creatorOrStudio: String? = null,
    val popularityScore: Double? = null,
    val fromCache: Boolean = false,
) {
    fun toMediaItem(nowEpochMillis: Long = System.currentTimeMillis()): MediaItem =
        MediaItem(
            id = id,
            externalId = externalId,
            source = source,
            mediaType = mediaType,
            title = title,
            originalTitle = originalTitle,
            synopsis = synopsis,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            releaseYear = releaseYear,
            totalUnits = totalUnits ?: totalPages,
            totalPages = totalPages,
            totalSeasons = totalSeasons,
            unitRuntimeMinutes = unitRuntimeMinutes,
            genres = genres,
            averageRating = averageRating,
            creatorOrStudio = MediaNormalizer.sanitizeCreator(creatorOrStudio),
            createdAtEpochMillis = nowEpochMillis,
        )
}

@Immutable
enum class SourceStatusState {
    READY,
    FROM_CACHE,
    MISSING_CREDENTIALS,
    ERROR,
}

@Immutable
data class SourceSearchSection(
    val source: MediaSource,
    val title: String,
    val results: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val status: SourceStatusState = SourceStatusState.READY,
    val message: String? = null,
)

@Immutable
data class UnifiedSearchBundle(
    val query: String,
    val sections: ImmutableList<SourceSearchSection> = persistentListOf(),
    val unifiedResults: ImmutableList<UnifiedSearchResult> = persistentListOf(),
)

@Immutable
data class AniListViewerProfile(
    val id: Int,
    val username: String,
    val avatarUrl: String? = null,
)

@Immutable
sealed interface AniListAuthState {
    data object Disconnected : AniListAuthState
    data object Validating : AniListAuthState
    data class Connected(val viewer: AniListViewerProfile?) : AniListAuthState
    data class Error(val message: String) : AniListAuthState
}
