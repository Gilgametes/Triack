package com.triack.app.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.TrackingState

@Immutable
@Entity(
    tableName = "tracking_status",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["state"]),
        Index(value = ["last_interacted_at_epoch_millis"]),
    ],
)
data class TrackingStatusEntity(
    @PrimaryKey
    @ColumnInfo(name = "media_id")
    val mediaId: String,
    @ColumnInfo(name = "state")
    val state: TrackingState,
    @ColumnInfo(name = "current_unit")
    val currentUnit: Int,
    @ColumnInfo(name = "current_season")
    val currentSeason: Int = 1,
    @ColumnInfo(name = "book_unit_mode")
    val bookUnitMode: BookTrackingUnit = BookTrackingUnit.PAGES,
    @ColumnInfo(name = "rewatch_count")
    val rewatchCount: Int = 0,
    @ColumnInfo(name = "user_rating")
    val userRating: Float? = null,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "started_at_epoch_millis")
    val startedAtEpochMillis: Long? = null,
    @ColumnInfo(name = "completed_at_epoch_millis")
    val completedAtEpochMillis: Long? = null,
    @ColumnInfo(name = "last_interacted_at_epoch_millis")
    val lastInteractedAtEpochMillis: Long,
)
