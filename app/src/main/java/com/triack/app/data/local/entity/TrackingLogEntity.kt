package com.triack.app.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "tracking_logs",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["logged_at_epoch_millis"]),
        Index(value = ["media_id"]),
    ],
)
data class TrackingLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "media_id")
    val mediaId: String,
    @ColumnInfo(name = "unit_number")
    val unitNumber: Int,
    @ColumnInfo(name = "season_number")
    val seasonNumber: Int = 1,
    @ColumnInfo(name = "units_delta")
    val unitsDelta: Int = 1,
    @ColumnInfo(name = "runtime_minutes_snapshot")
    val runtimeMinutesSnapshot: Int,
    @ColumnInfo(name = "logged_at_epoch_millis")
    val loggedAtEpochMillis: Long,
)
