package io.github.amad3v.faharis.model

import java.text.Normalizer
import java.util.Locale

/**
 * Filtering by title as the user types. Case, accents and punctuation are ignored, and every word of the query
 * must start a word of one of the titles, in any order: "oshi ko" finds "[Oshi no Ko]", "pokemon" finds "Pokémon",
 * "frieren 2" finds "Sousou no Frieren 2nd Season". Matching only at word starts keeps "oshi" from finding
 * "Itoshiki".
 */
object TitleSearch {
  private val marks = Regex("\\p{Mn}+")
  private val separators = Regex("[^\\p{L}\\p{N}]+")

  /**
   * Lower case, accents removed, every run of non-letters/digits turned into one space.
   */
  fun normalize(text: String): String =
    Normalizer
      .normalize(text, Normalizer.Form.NFD)
      .replace(marks, "")
      .lowercase(Locale.ROOT)
      .replace(separators, " ")
      .trim()

  /**
   * What a query is matched against: all of an entry's titles, normalized once, each word preceded by a space.
   */
  fun key(vararg titles: String?): String = titles.filterNotNull().joinToString("") { " " + normalize(it) }

  /**
   * The query's words; empty means "no filter".
   */
  fun words(query: String): List<String> = normalize(query).split(' ').filter { it.isNotEmpty() }

  fun matches(
    key: String,
    words: List<String>,
  ): Boolean = words.all { key.contains(" $it") }
}
