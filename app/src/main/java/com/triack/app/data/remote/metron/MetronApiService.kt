package com.triack.app.data.remote.metron

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface MetronApiService {

    @GET("api/series/")
    suspend fun searchSeries(
        @Query("name") name: String,
        @Query("page") page: Int = 1,
    ): MetronSeriesPageDto

    @GET("api/series/")
    suspend fun listPopularSeries(
        @Query("page") page: Int = 1,
    ): MetronSeriesPageDto
}

@Serializable
data class MetronSeriesPageDto(
    @SerialName("count") val count: Int = 0,
    @SerialName("next") val next: String? = null,
    @SerialName("results") val results: List<MetronSeriesSummaryDto> = emptyList(),
)

@Serializable
data class MetronSeriesSummaryDto(
    @SerialName("id") val id: Long,
    @SerialName("series") val seriesName: String,
    @SerialName("volume") val volume: Int? = null,
    @SerialName("year_began") val yearBegan: Int? = null,
    @SerialName("issue_count") val issueCount: Int? = null,
    @SerialName("publisher") val publisher: MetronPublisherDto? = null,
    @SerialName("image") val imageUrl: String? = null,
)

@Serializable
data class MetronPublisherDto(
    @SerialName("name") val name: String? = null,
)
