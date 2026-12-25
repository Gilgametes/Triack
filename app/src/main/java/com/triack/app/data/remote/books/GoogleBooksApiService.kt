package com.triack.app.data.remote.books

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleBooksApiService {

    @GET("books/v1/volumes")
    suspend fun searchVolumes(
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 12,
        @Query("startIndex") startIndex: Int = 0,
        @Query("printType") printType: String = "books",
        @Query("orderBy") orderBy: String = "relevance",
    ): GoogleBooksSearchResponseDto
}

@Serializable
data class GoogleBooksSearchResponseDto(
    @SerialName("totalItems") val totalItems: Int = 0,
    @SerialName("items") val items: List<GoogleBookVolumeDto> = emptyList(),
)

@Serializable
data class GoogleBookVolumeDto(
    @SerialName("id") val id: String,
    @SerialName("volumeInfo") val volumeInfo: GoogleBookVolumeInfoDto? = null,
)

@Serializable
data class GoogleBookVolumeInfoDto(
    @SerialName("title") val title: String = "Untitled",
    @SerialName("authors") val authors: List<String> = emptyList(),
    @SerialName("publishedDate") val publishedDate: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("pageCount") val pageCount: Int? = null,
    @SerialName("categories") val categories: List<String> = emptyList(),
    @SerialName("averageRating") val averageRating: Double? = null,
    @SerialName("ratingsCount") val ratingsCount: Int? = null,
    @SerialName("imageLinks") val imageLinks: GoogleBookImageLinksDto? = null,
)

@Serializable
data class GoogleBookImageLinksDto(
    @SerialName("smallThumbnail") val smallThumbnail: String? = null,
    @SerialName("thumbnail") val thumbnail: String? = null,
)
