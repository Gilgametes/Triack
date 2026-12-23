package com.triack.app.data.local

import androidx.room.TypeConverter
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState

class TriackTypeConverters {

    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(raw: String?): MediaType = MediaType.fromNameOrDefault(raw)

    @TypeConverter
    fun fromBookTrackingUnit(value: BookTrackingUnit): String = value.name

    @TypeConverter
    fun toBookTrackingUnit(raw: String?): BookTrackingUnit = BookTrackingUnit.fromNameOrDefault(raw)

    @TypeConverter
    fun fromMediaSource(value: MediaSource): String = value.name

    @TypeConverter
    fun toMediaSource(raw: String?): MediaSource = MediaSource.fromNameOrDefault(raw)

    @TypeConverter
    fun fromTrackingState(value: TrackingState): String = value.name

    @TypeConverter
    fun toTrackingState(raw: String?): TrackingState = TrackingState.fromNameOrDefault(raw)

    @TypeConverter
    fun fromStringList(items: List<String>?): String {
        if (items.isNullOrEmpty()) return ""
        return items
            .map { it.replace(DELIMITER, "/").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(separator = DELIMITER)
    }

    @TypeConverter
    fun toStringList(serialized: String?): List<String> {
        if (serialized.isNullOrBlank()) return emptyList()
        return serialized
            .split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private companion object {
        const val DELIMITER = "|"
    }
}
