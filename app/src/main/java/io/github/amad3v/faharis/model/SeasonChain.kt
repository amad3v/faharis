package io.github.amad3v.faharis.model

import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.RelatedDto

/**
 * Walking a series one prequel or sequel at a time. When an entry has several (a TV sequel and a movie, say), the
 * chain follows the main line: TV and ONA before anything else, then the one closest in time (the latest prequel,
 * the earliest sequel). The ones not followed stay in "Related".
 */
object SeasonChain {
  const val PREQUEL = "prequel"
  const val SEQUEL = "sequel"

  /**
   * Safety stop for very long franchises and for MAL data that loops.
   */
  const val MAX_STEPS = 30

  private val mainLine = setOf("tv", "ona")
  private val seasonIndex = SeasonName.entries.associate { it.api to it.ordinal }

  fun pick(
    related: List<RelatedDto>,
    relation: String,
    visited: Set<Int>,
  ): AnimeDto? {
    val order =
      Comparator<AnimeDto> { a, b ->
        val line = (a.mediaType !in mainLine).compareTo(b.mediaType !in mainLine)
        if (line != 0) return@Comparator line
        val qa = quarter(a)
        val qb = quarter(b)
        when {
          qa == qb -> 0
          qa == null -> 1 // unknown start: last resort
          qb == null -> -1
          relation == PREQUEL -> qb.compareTo(qa) // latest prequel is the closest
          else -> qa.compareTo(qb) // earliest sequel is the closest
        }
      }
    return related
      .filter { it.relationType == relation && it.node.id !in visited }
      .map { it.node }
      .minWithOrNull(order)
  }

  /**
   * Year and season as one sortable number; null when MAL doesn't know when it starts.
   */
  private fun quarter(anime: AnimeDto): Int? = anime.startSeason?.let { s -> seasonIndex[s.season]?.let { s.year * 4 + it } }
}
