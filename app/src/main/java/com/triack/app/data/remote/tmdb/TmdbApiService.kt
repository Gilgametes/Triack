package com.triack.app.data.remote.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface TmdbApiService {

    @GET("3/search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TmdbMultiSearchResponseDto

    @GET("3/trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TmdbMultiSearchResponseDto

    @GET("3/movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TmdbMultiSearchResponseDto

    @GET("3/trending/tv/week")
    suspend fun getTrendingTv(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TmdbMultiSearchResponseDto

    @GET("3/tv/popular")
    suspend fun getPopularTv(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TmdbMultiSearchResponseDto

    @GET("3/authentication/token/new")
    suspend fun createRequestToken(): TmdbRequestTokenResponseDto

    @POST("3/authentication/session/new")
    suspend fun createSession(
        @Body body: TmdbCreateSessionRequestDto,
    ): TmdbSessionResponseDto

    @GET("3/account")
    suspend fun getAccountDetails(
        @Query("session_id") sessionId: String,
    ): TmdbAccountDetailsDto
}

@Serializable
data class TmdbRequestTokenResponseDto(
    @SerialName("success") val success: Boolean = false,
    @SerialName("request_token") val requestToken: String? = null,
)

@Serializable
data class TmdbCreateSessionRequestDto(
    @SerialName("request_token") val requestToken: String,
)

@Serializable
data class TmdbSessionResponseDto(
    @SerialName("success") val success: Boolean = false,
    @SerialName("session_id") val sessionId: String? = null,
)

@Serializable
data class TmdbAccountDetailsDto(
    @SerialName("id") val id: Long = 0L,
    @SerialName("username") val username: String? = null,
    @SerialName("name") val name: String? = null,
)

@Serializable
data class TmdbMultiSearchResponseDto(
    @SerialName("page") val page: Int = 1,
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("results") val results: List<TmdbSearchResultDto> = emptyList(),
)

@Serializable
data class TmdbSearchResultDto(
    @SerialName("id") val id: Long,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("overview") val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("popularity") val popularity: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
)
