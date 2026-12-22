package com.triack.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Relation
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingStatusEntity

@Immutable
data class MediaWithTracking(
    @Embedded val media: MediaEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "media_id",
    )
    val tracking: TrackingStatusEntity?,
)

@Immutable
data class DailyActivityRow(
    val dateString: String,
    val totalUnits: Int,
    val logCount: Int,
    val totalMinutes: Int,
)

@Immutable
data class HoursSummaryRow(
    val totalMinutes: Long,
    val totalUnitsLogged: Long,
    val completedTitles: Int,
)

@Immutable
data class GenreStatRow(
    val genre: String,
    val mediaCount: Int,
    val loggedUnits: Int,
    val totalMinutes: Int,
)
