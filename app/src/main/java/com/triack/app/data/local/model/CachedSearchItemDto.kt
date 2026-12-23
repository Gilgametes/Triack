package com.triack.app.data.local.model

import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import kotlinx.serialization.Serializable

@Serializable
data class CachedSearchItemDto(
    val id: String,
    val externalId: String,
    val sourceName: String,
    val mediaTypeName: String,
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
    val genres: List<String> = emptyList(),
    val averageRating: Double? = null,
    val creatorOrStudio: String? = null,
    val popularityScore: Double? = null,
) {
    fun resolveSource(): MediaSource = MediaSource.fromNameOrDefault(sourceName)
    fun resolveMediaType(): MediaType = MediaType.fromNameOrDefault(mediaTypeName)
}
