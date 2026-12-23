package com.triack.app.domain.sync

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.MediaItem
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingLogItem
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.TrackingStatus
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
sealed interface CloudSyncStatus {
    data object LocalOnly : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val lastSyncedAtEpochMillis: Long) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

@Immutable
sealed interface GoogleAuthLaunchResult {
    data object Launched : GoogleAuthLaunchResult
    data object MissingClientId : GoogleAuthLaunchResult
    data class Failed(val message: String) : GoogleAuthLaunchResult
}

@Serializable
data class TriackBackupPayload(
    @SerialName("schema_version") val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    @SerialName("exported_at_epoch_millis") val exportedAtEpochMillis: Long = 0L,
    @SerialName("profile") val profile: SyncProfilePayload = SyncProfilePayload(),
    @SerialName("library") val library: List<SyncMediaBundlePayload> = emptyList(),
    @SerialName("api_keys") val apiKeys: SyncApiKeysPayload? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class SyncProfilePayload(
    @SerialName("updated_at_epoch_millis") val updatedAtEpochMillis: Long = 0L,
    @SerialName("display_name") val displayName: String = "Reader",
    @SerialName("handle") val handle: String = "@triack",
    @SerialName("bio") val bio: String = "Tracking cinema, anime, books, and comics.",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("favorite_media_ids") val favoriteMediaIds: List<String> = emptyList(),
    @SerialName("yearly_goal_target") val yearlyGoalTarget: Int = 50,
    @SerialName("selected_home_category") val selectedHomeCategory: String = "ANIME",
    @SerialName("default_home_category") val defaultHomeCategory: String = "ANIME",
    @SerialName("library_layout_mode") val libraryLayoutMode: String = "DETAILED_LIST",
    @SerialName("theme_mode") val themeMode: String = "DARK",
)

@Serializable
data class SyncMediaBundlePayload(
    @SerialName("media") val media: SyncMediaPayload,
    @SerialName("status") val status: SyncStatusPayload,
    @SerialName("logs") val logs: List<SyncLogPayload> = emptyList(),
)

@Serializable
data class SyncMediaPayload(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String,
    @SerialName("source") val source: String,
    @SerialName("media_type") val mediaType: String,
    @SerialName("title") val title: String,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("synopsis") val synopsis: String = "",
    @SerialName("poster_url") val posterUrl: String? = null,
    @SerialName("backdrop_url") val backdropUrl: String? = null,
    @SerialName("release_year") val releaseYear: Int? = null,
    @SerialName("total_units") val totalUnits: Int? = null,
    @SerialName("total_pages") val totalPages: Int? = null,
    @SerialName("total_seasons") val totalSeasons: Int? = null,
    @SerialName("unit_runtime_minutes") val unitRuntimeMinutes: Int = 24,
    @SerialName("genres") val genres: List<String> = emptyList(),
    @SerialName("average_rating") val averageRating: Double? = null,
    @SerialName("creator_or_studio") val creatorOrStudio: String? = null,
    @SerialName("created_at_epoch_millis") val createdAtEpochMillis: Long = 0L,
) {
    fun toDomain(): MediaItem =
        MediaItem(
            id = id,
            externalId = externalId,
            source = MediaSource.fromNameOrDefault(source),
            mediaType = MediaType.fromNameOrDefault(mediaType),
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
            creatorOrStudio = creatorOrStudio,
            createdAtEpochMillis = createdAtEpochMillis,
        )

    companion object {
        fun fromDomain(item: MediaItem): SyncMediaPayload =
            SyncMediaPayload(
                id = item.id,
                externalId = item.externalId,
                source = item.source.name,
                mediaType = item.mediaType.name,
                title = item.title,
                originalTitle = item.originalTitle,
                synopsis = item.synopsis,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                releaseYear = item.releaseYear,
                totalUnits = item.totalUnits,
                totalPages = item.totalPages,
                totalSeasons = item.totalSeasons,
                unitRuntimeMinutes = item.unitRuntimeMinutes,
                genres = item.genres,
                averageRating = item.averageRating,
                creatorOrStudio = item.creatorOrStudio,
                createdAtEpochMillis = item.createdAtEpochMillis,
            )
    }
}

@Serializable
data class SyncStatusPayload(
    @SerialName("media_id") val mediaId: String,
    @SerialName("state") val state: String = TrackingState.PLANNING.name,
    @SerialName("current_unit") val currentUnit: Int = 0,
    @SerialName("current_season") val currentSeason: Int = 1,
    @SerialName("book_unit_mode") val bookUnitMode: String = BookTrackingUnit.PAGES.name,
    @SerialName("rewatch_count") val rewatchCount: Int = 0,
    @SerialName("user_rating") val userRating: Float? = null,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("notes") val notes: String = "",
    @SerialName("started_at_epoch_millis") val startedAtEpochMillis: Long? = null,
    @SerialName("completed_at_epoch_millis") val completedAtEpochMillis: Long? = null,
    @SerialName("last_interacted_at_epoch_millis") val lastInteractedAtEpochMillis: Long = 0L,
) {
    fun toDomain(): TrackingStatus =
        TrackingStatus(
            mediaId = mediaId,
            state = TrackingState.fromNameOrDefault(state),
            currentUnit = currentUnit,
            currentSeason = currentSeason,
            bookUnitMode = BookTrackingUnit.fromNameOrDefault(bookUnitMode),
            rewatchCount = rewatchCount,
            userRating = userRating,
            isPinned = isPinned,
            notes = notes,
            startedAtEpochMillis = startedAtEpochMillis,
            completedAtEpochMillis = completedAtEpochMillis,
            lastInteractedAtEpochMillis = lastInteractedAtEpochMillis,
        )

    companion object {
        fun fromDomain(status: TrackingStatus): SyncStatusPayload =
            SyncStatusPayload(
                mediaId = status.mediaId,
                state = status.state.name,
                currentUnit = status.currentUnit,
                currentSeason = status.currentSeason,
                bookUnitMode = status.bookUnitMode.name,
                rewatchCount = status.rewatchCount,
                userRating = status.userRating,
                isPinned = status.isPinned,
                notes = status.notes,
                startedAtEpochMillis = status.startedAtEpochMillis,
                completedAtEpochMillis = status.completedAtEpochMillis,
                lastInteractedAtEpochMillis = status.lastInteractedAtEpochMillis,
            )
    }
}

@Serializable
data class SyncLogPayload(
    @SerialName("media_id") val mediaId: String,
    @SerialName("unit_number") val unitNumber: Int,
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("units_delta") val unitsDelta: Int = 1,
    @SerialName("runtime_minutes_snapshot") val runtimeMinutesSnapshot: Int = 24,
    @SerialName("logged_at_epoch_millis") val loggedAtEpochMillis: Long,
) {
    companion object {
        fun fromDomain(log: TrackingLogItem): SyncLogPayload =
            SyncLogPayload(
                mediaId = log.mediaId,
                unitNumber = log.unitNumber,
                seasonNumber = log.seasonNumber,
                unitsDelta = log.unitsDelta,
                runtimeMinutesSnapshot = log.runtimeMinutesSnapshot,
                loggedAtEpochMillis = log.loggedAtEpochMillis,
            )
    }
}

@Serializable
data class SyncApiKeysPayload(
    @SerialName("tmdb_api_key") val tmdbApiKey: String? = null,
    @SerialName("anilist_access_token") val aniListAccessToken: String? = null,
    @SerialName("anilist_client_id") val aniListClientId: String? = null,
    @SerialName("metron_username") val metronUsername: String? = null,
    @SerialName("metron_password") val metronPassword: String? = null,
    @SerialName("google_books_api_key") val googleBooksApiKey: String? = null,
)
