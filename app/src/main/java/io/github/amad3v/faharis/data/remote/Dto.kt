package io.github.amad3v.faharis.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * MAL omits fields it has no value for (an unscored show has no `mean`), so everything optional has a default.
 */
val MalJson =
  Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
  }

@Serializable data class PictureDto(
  val medium: String? = null,
  val large: String? = null,
)

@Serializable data class SeasonDto(
  val year: Int,
  val season: String,
)

@Serializable data class NamedDto(
  val id: Int,
  val name: String,
)

@Serializable
data class AltTitlesDto(
  val synonyms: List<String> = emptyList(),
  val en: String? = null,
  val ja: String? = null,
)

@Serializable
data class BroadcastDto(
  @SerialName("day_of_the_week") val dayOfWeek: String? = null,
  @SerialName("start_time") val startTime: String? = null,
)

@Serializable
data class ListStatusDto(
  val status: String? = null,
  val score: Int = 0,
  @SerialName("num_episodes_watched") val episodesWatched: Int = 0,
  @SerialName("is_rewatching") val isRewatching: Boolean = false,
  /**
   * Only sent when asked for by name (`list_status{num_times_rewatched}`); null when it wasn't.
   */
  @SerialName("num_times_rewatched") val timesRewatched: Int? = null,
  @SerialName("updated_at") val updatedAt: String? = null,
  /**
   * yyyy-MM-dd; absent until set.
   */
  @SerialName("start_date") val startDate: String? = null,
  @SerialName("finish_date") val finishDate: String? = null,
)

@Serializable
data class AnimeDto(
  val id: Int,
  val title: String,
  @SerialName("main_picture") val mainPicture: PictureDto? = null,
  @SerialName("alternative_titles") val alternativeTitles: AltTitlesDto? = null,
  @SerialName("start_date") val startDate: String? = null,
  @SerialName("end_date") val endDate: String? = null,
  val synopsis: String? = null,
  val background: String? = null,
  val mean: Double? = null,
  val rank: Int? = null,
  val popularity: Int? = null,
  @SerialName("num_list_users") val numListUsers: Int? = null,
  @SerialName("num_scoring_users") val numScoringUsers: Int? = null,
  @SerialName("media_type") val mediaType: String? = null,
  val status: String? = null,
  val genres: List<NamedDto> = emptyList(),
  val studios: List<NamedDto> = emptyList(),
  /**
   * 0 means MAL doesn't know yet (ongoing shows).
   */
  @SerialName("num_episodes") val numEpisodes: Int = 0,
  @SerialName("start_season") val startSeason: SeasonDto? = null,
  val broadcast: BroadcastDto? = null,
  val source: String? = null,
  @SerialName("average_episode_duration") val averageEpisodeDuration: Int? = null,
  val rating: String? = null,
  @SerialName("my_list_status") val myListStatus: ListStatusDto? = null,
  val pictures: List<PictureDto> = emptyList(),
  @SerialName("related_anime") val relatedAnime: List<RelatedDto> = emptyList(),
  val recommendations: List<RecommendationDto> = emptyList(),
)

@Serializable
data class RelatedDto(
  val node: AnimeDto,
  @SerialName("relation_type") val relationType: String? = null,
  @SerialName("relation_type_formatted") val relationTypeFormatted: String? = null,
)

@Serializable
data class RecommendationDto(
  val node: AnimeDto,
  @SerialName("num_recommendations") val count: Int = 0,
)

@Serializable data class RankingDto(
  val rank: Int,
)

@Serializable
data class NodeEntryDto(
  val node: AnimeDto,
  @SerialName("list_status") val listStatus: ListStatusDto? = null,
  val ranking: RankingDto? = null,
)

@Serializable data class PagingDto(
  val next: String? = null,
  val previous: String? = null,
)

@Serializable
data class NodePageDto(
  val data: List<NodeEntryDto> = emptyList(),
  val paging: PagingDto? = null,
)

@Serializable
data class UserDto(
  val id: Long,
  val name: String,
  val picture: String? = null,
  @SerialName("joined_at") val joinedAt: String? = null,
  @SerialName("anime_statistics") val stats: AnimeStatsDto? = null,
)

@Serializable
data class AnimeStatsDto(
  @SerialName("num_items_watching") val watching: Int = 0,
  @SerialName("num_items_completed") val completed: Int = 0,
  @SerialName("num_items_on_hold") val onHold: Int = 0,
  @SerialName("num_items_dropped") val dropped: Int = 0,
  @SerialName("num_items_plan_to_watch") val planToWatch: Int = 0,
  @SerialName("num_items") val total: Int = 0,
  @SerialName("num_days") val days: Double = 0.0,
  @SerialName("num_episodes") val episodes: Int = 0,
  @SerialName("num_times_rewatched") val rewatched: Int = 0,
  @SerialName("mean_score") val meanScore: Double = 0.0,
)

@Serializable
data class TokenResponseDto(
  @SerialName("token_type") val tokenType: String,
  @SerialName("expires_in") val expiresIn: Long,
  @SerialName("access_token") val accessToken: String,
  @SerialName("refresh_token") val refreshToken: String,
)
