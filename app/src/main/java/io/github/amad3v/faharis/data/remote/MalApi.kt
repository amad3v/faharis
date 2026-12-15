package io.github.amad3v.faharis.data.remote

import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * MAL API v2. Public calls carry the client ID, user calls the bearer token ([MalAuthInterceptor]).
 */
interface MalApi {
  @GET("anime")
  suspend fun search(
    @Query("q") query: String,
    @Query("offset") offset: Int,
    @Query("limit") limit: Int = PAGE_SIZE,
    @Query("fields") fields: String = CARD_FIELDS,
    @Query("nsfw") nsfw: Boolean = true,
  ): NodePageDto

  /**
   * [type]: all, airing, upcoming, tv, ova, movie, special, bypopularity, favorite.
   */
  @GET("anime/ranking")
  suspend fun ranking(
    @Query("ranking_type") type: String,
    @Query("offset") offset: Int,
    @Query("limit") limit: Int = PAGE_SIZE,
    @Query("fields") fields: String = CARD_FIELDS,
    @Query("nsfw") nsfw: Boolean = true,
  ): NodePageDto

  @GET("anime/season/{year}/{season}")
  suspend fun seasonal(
    @Path("year") year: Int,
    @Path("season") season: String,
    @Query("offset") offset: Int,
    @Query("sort") sort: String = "anime_num_list_users",
    @Query("limit") limit: Int = PAGE_SIZE,
    @Query("fields") fields: String = CARD_FIELDS,
    @Query("nsfw") nsfw: Boolean = true,
  ): NodePageDto

  /**
   * Needs a user token.
   */
  @GET("anime/suggestions")
  suspend fun suggestions(
    @Query("offset") offset: Int,
    @Query("limit") limit: Int = PAGE_SIZE,
    @Query("fields") fields: String = CARD_FIELDS,
    @Query("nsfw") nsfw: Boolean = true,
  ): NodePageDto

  @GET("anime/{id}")
  suspend fun details(
    @Path("id") id: Int,
    @Query("fields") fields: String = DETAIL_FIELDS,
  ): AnimeDto

  @GET("users/@me/animelist")
  suspend fun myList(
    @Query("offset") offset: Int,
    @Query("limit") limit: Int = 1000,
    @Query("fields") fields: String = LIST_FIELDS,
    @Query("sort") sort: String = "list_updated_at",
    @Query("nsfw") nsfw: Boolean = true,
  ): NodePageDto

  @GET("users/@me")
  suspend fun me(
    @Query("fields") fields: String = "anime_statistics",
  ): UserDto

  /**
   * Keys: status, score, num_watched_episodes, is_rewatching, num_times_rewatched, start_date, finish_date. Only
   * the keys sent change.
   */
  @FormUrlEncoded
  @PATCH("anime/{id}/my_list_status")
  suspend fun updateListStatus(
    @Path("id") id: Int,
    @FieldMap fields: Map<String, String>,
  ): ListStatusDto

  @DELETE("anime/{id}/my_list_status")
  suspend fun deleteListStatus(
    @Path("id") id: Int,
  ): Response<Unit>

  companion object {
    const val BASE_URL = "https://api.myanimelist.net/v2/"
    const val PAGE_SIZE = 30
    const val CARD_FIELDS = "alternative_titles,mean,media_type,num_episodes,status,start_season,my_list_status,num_list_users"
    const val LIST_FIELDS =
      "list_status{num_times_rewatched},alternative_titles,mean,media_type,num_episodes,status,start_season,genres"
    private const val RELATED_FIELDS =
      "related_anime{alternative_titles,media_type,start_season,num_episodes,my_list_status,mean}"

    /**
     * One step along a series: just enough to show the entry's neighbours and pick the next one.
     */
    const val SERIES_FIELDS = RELATED_FIELDS

    const val DETAIL_FIELDS =
      "alternative_titles,start_date,end_date,synopsis,background,mean,rank,popularity,num_list_users," +
        "num_scoring_users,media_type,status,genres,studios,num_episodes,start_season,broadcast,source," +
        "average_episode_duration,rating,my_list_status{num_times_rewatched},pictures," +
        RELATED_FIELDS + "," +
        "recommendations{alternative_titles}"
  }
}
