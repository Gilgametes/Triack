package com.triack.app.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType

@Immutable
@Entity(
    tableName = "media",
    indices = [
        Index(value = ["external_id", "source"], unique = true),
        Index(value = ["media_type"]),
    ],
)
data class MediaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "external_id")
    val externalId: String,
    @ColumnInfo(name = "source")
    val source: MediaSource,
    @ColumnInfo(name = "media_type")
    val mediaType: MediaType,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "original_title")
    val originalTitle: String? = null,
    @ColumnInfo(name = "synopsis")
    val synopsis: String = "",
    @ColumnInfo(name = "poster_url")
    val posterUrl: String? = null,
    @ColumnInfo(name = "backdrop_url")
    val backdropUrl: String? = null,
    @ColumnInfo(name = "release_year")
    val releaseYear: Int? = null,
    @ColumnInfo(name = "total_units")
    val totalUnits: Int? = null,
    @ColumnInfo(name = "total_pages")
    val totalPages: Int? = null,
    @ColumnInfo(name = "total_seasons")
    val totalSeasons: Int? = null,
    @ColumnInfo(name = "unit_runtime_minutes")
    val unitRuntimeMinutes: Int = 24,
    @ColumnInfo(name = "genres")
    val genres: List<String> = emptyList(),
    @ColumnInfo(name = "average_rating")
    val averageRating: Double? = null,
    @ColumnInfo(name = "creator_or_studio")
    val creatorOrStudio: String? = null,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
)
