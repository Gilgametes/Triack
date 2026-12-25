package com.triack.app.data.remote.books

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenLibraryApiService {

    @GET("search.json")
    suspend fun searchBooks(
        @Query("q") query: String,
        @Query("limit") limit: Int = 15,
        @Query("page") page: Int = 1,
        @Query("fields") fields: String = DEFAULT_FIELDS,
    ): OpenLibrarySearchResponseDto

    @GET("trending/weekly.json")
    suspend fun getTrendingBooks(
        @Query("limit") limit: Int = 15,
    ): OpenLibraryTrendingResponseDto

    private companion object {
        const val DEFAULT_FIELDS =
            "key,title,author_name,first_publish_year,cover_i,number_of_pages_median,subject,ratings_average,ratings_count"
    }
}

@Serializable
data class OpenLibrarySearchResponseDto(
    @SerialName("numFound") val numFound: Int = 0,
    @SerialName("docs") val docs: List<OpenLibraryBookDocDto> = emptyList(),
)

@Serializable
data class OpenLibraryTrendingResponseDto(
    @SerialName("works") val works: List<OpenLibraryTrendingWorkDto> = emptyList(),
)

@Serializable
data class OpenLibraryBookDocDto(
    @SerialName("key") val key: String,
    @SerialName("title") val title: String = "Untitled",
    @SerialName("author_name") val authorNames: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("cover_i") val coverId: Long? = null,
    @SerialName("number_of_pages_median") val medianPages: Int? = null,
    @SerialName("subject") val subjects: List<String> = emptyList(),
    @SerialName("ratings_average") val ratingsAverage: Double? = null,
    @SerialName("ratings_count") val ratingsCount: Int? = null,
)

@Serializable
data class OpenLibraryTrendingWorkDto(
    @SerialName("key") val key: String,
    @SerialName("title") val title: String = "Untitled",
    @SerialName("author_name") val authorNames: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("cover_i") val coverId: Long? = null,
    @SerialName("subject") val subjects: List<String> = emptyList(),
)
