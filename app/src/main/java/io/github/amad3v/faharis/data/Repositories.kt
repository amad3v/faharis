package io.github.amad3v.faharis.data

import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.MalApi
import io.github.amad3v.faharis.data.remote.NodePageDto
import io.github.amad3v.faharis.data.remote.UserDto
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.AnimeSeason
import io.github.amad3v.faharis.model.toCard
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A page of cards and the offset of the next page (null at the end).
 */
data class CardPage(
  val items: List<AnimeCard>,
  val nextOffset: Int?,
)

enum class DiscoverFeed(
  val label: String,
  val needsLogin: Boolean = false,
) {
  /**
   * One season's anime; the season itself is picked in Discover (the current one to start with).
   */
  Seasonal("Season"),
  TopAiring("Top airing"),
  Upcoming("Upcoming"),
  Popular("Most popular"),
  TopRated("Top rated"),
  ForYou("For you", needsLogin = true),
}

@Singleton
class DiscoverRepository
  @Inject
  constructor(
    private val api: MalApi,
  ) {
    /**
     * A page of [feed]; [season] is the one [DiscoverFeed.Seasonal] shows.
     */
    suspend fun feed(
      feed: DiscoverFeed,
      offset: Int,
      season: AnimeSeason = AnimeSeason.current(),
    ): CardPage =
      when (feed) {
        DiscoverFeed.Seasonal -> api.seasonal(season.year, season.season.api, offset)
        DiscoverFeed.TopAiring -> api.ranking("airing", offset)
        DiscoverFeed.Upcoming -> api.ranking("upcoming", offset)
        DiscoverFeed.Popular -> api.ranking("bypopularity", offset)
        DiscoverFeed.TopRated -> api.ranking("all", offset)
        DiscoverFeed.ForYou -> api.suggestions(offset)
      }.toCardPage(offset)

    /**
     * MAL needs at least 3 characters.
     */
    suspend fun search(
      query: String,
      offset: Int,
    ): CardPage = api.search(query, offset).toCardPage(offset)

    suspend fun details(id: Int): AnimeDto = api.details(id)

    // Steps along a series, kept for the session: opening the next season walks most of the same chain again.
    private val seriesCache = ConcurrentHashMap<Int, AnimeDto>()

    /**
     * An entry's prequels and sequels (and other relations), to walk a series one step further.
     */
    suspend fun seriesStep(id: Int): AnimeDto = seriesCache[id] ?: api.details(id, MalApi.SERIES_FIELDS).also { seriesCache[id] = it }

    suspend fun me(): UserDto = api.me()
  }

internal fun NodePageDto.toCardPage(offset: Int) =
  CardPage(
    items = data.map { it.node.toCard(rank = it.ranking?.rank) },
    nextOffset = if (paging?.next != null && data.isNotEmpty()) offset + data.size else null,
  )
