package io.github.amad3v.faharis.model

import io.github.amad3v.faharis.data.local.LibraryEntry

/**
 * A genre in the user's list: how many entries have it, and the user's mean score for those they scored.
 */
data class GenreStat(
  val name: String,
  val count: Int,
  val meanScore: Double?,
  val scored: Int,
)

/**
 * How the top genres are picked.
 */
enum class GenreOrder(
  val label: String,
) {
  MostWatched("Most watched"),
  HighestRated("Highest rated"),
}

/**
 * The figures behind Profile's charts, from the local copy of the list.
 */
data class ListStats(
  /**
   * How many entries got each score: index 0 is a 1, index 9 a 10.
   */
  val scoreCounts: List<Int>,
  val unscored: Int,
  val meanScore: Double?,
  /**
   * Every genre of the watched entries, most common first.
   */
  val genres: List<GenreStat>,
) {
  val scored: Int get() = scoreCounts.sum()

  /**
   * The score given most often (the higher one on a tie); null with nothing scored.
   */
  val commonestScore: Int? get() =
    scoreCounts.indices
      .filter { scoreCounts[it] > 0 }
      .maxByOrNull { scoreCounts[it] * 100 + it }
      ?.plus(1)

  /**
   * The top [limit] genres by [order]. Highest rated only ranks genres with at least [minScored] scored entries, so
   * one 10 doesn't put a genre first; ties fall back to the larger count.
   */
  fun topGenres(
    order: GenreOrder,
    limit: Int = 10,
    minScored: Int = 3,
  ): List<GenreStat> =
    when (order) {
      GenreOrder.MostWatched -> genres
      GenreOrder.HighestRated ->
        genres
          .filter { it.meanScore != null && it.scored >= minScored }
          .sortedWith(compareByDescending<GenreStat> { it.meanScore }.thenByDescending { it.count })
    }.take(limit)

  companion object {
    /**
     * Scores count every entry the user scored; genres count what they have watched at least some of (every
     * status but Plan to watch), with the mean of their own scores per genre.
     */
    fun of(entries: List<LibraryEntry>): ListStats {
      val scores = entries.map { it.score }.filter { it in 1..10 }
      val counts = (1..10).map { s -> scores.count { it == s } }
      val watched = entries.filter { it.status != WatchStatus.PlanToWatch.api }
      val byGenre = HashMap<String, MutableList<LibraryEntry>>()
      watched.forEach { e -> e.genreList.forEach { byGenre.getOrPut(it) { mutableListOf() } += e } }
      val genres =
        byGenre
          .map { (name, list) ->
            val given = list.map { it.score }.filter { it in 1..10 }
            GenreStat(name, list.size, given.takeIf { it.isNotEmpty() }?.average(), given.size)
          }.sortedWith(compareByDescending<GenreStat> { it.count }.thenBy { it.name })
      return ListStats(
        scoreCounts = counts,
        unscored = entries.count { it.score !in 1..10 && it.status != WatchStatus.PlanToWatch.api },
        meanScore = scores.takeIf { it.isNotEmpty() }?.average(),
        genres = genres,
      )
    }
  }
}
