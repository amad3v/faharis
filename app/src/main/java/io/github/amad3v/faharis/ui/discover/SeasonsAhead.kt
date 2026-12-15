package io.github.amad3v.faharis.ui.discover

import io.github.amad3v.faharis.model.AnimeSeason
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException

/**
 * How many seasons past the current one Discover looks for: MAL lists a year or so ahead at most.
 */
internal const val MAX_SEASONS_AHEAD = 8

/**
 * What looking ahead found: the newest season MAL has, and whether that is settled (MAL said "not found" past it).
 */
internal data class SeasonsAhead(
  val newest: AnimeSeason,
  val settled: Boolean,
)

/**
 * Walks forward from [from], asking [fetch] for each next season, until MAL answers "not found" (the season after
 * the newest one it lists) or [maxAhead] seasons have loaded. Any other failure (offline, MAL down) stops the walk
 * unsettled, so it can be tried again later from the newest season found so far.
 */
internal suspend fun findNewestSeason(
  from: AnimeSeason,
  maxAhead: Int,
  fetch: suspend (AnimeSeason) -> Unit,
): SeasonsAhead {
  var newest = from
  repeat(maxAhead) {
    val next = newest.next()
    try {
      fetch(next)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      return SeasonsAhead(newest, settled = e.isNotFound())
    }
    newest = next
  }
  return SeasonsAhead(newest, settled = true)
}

/**
 * MAL's answer for a season it has no page for (a 404, as for the season after the newest one it lists).
 */
internal fun Throwable.isNotFound(): Boolean = this is HttpException && code() == 404
