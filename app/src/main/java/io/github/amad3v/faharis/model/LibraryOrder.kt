package io.github.amad3v.faharis.model

import io.github.amad3v.faharis.data.local.LibraryEntry

/**
 * Orders a list for My Anime. Titles compare as shown (English or original, per the setting), ignoring case,
 * accents and punctuation, so "[Oshi no Ko]" files under O. Entries with no value for the chosen key (unscored,
 * unknown season, never updated) go last in either direction, and ties fall back to the title, A to Z.
 */
object LibraryOrder {
  private val seasonIndex = SeasonName.entries.associate { it.api to it.ordinal }

  fun sort(
    entries: List<LibraryEntry>,
    by: LibrarySort,
    ascending: Boolean,
    language: TitleLanguage,
  ): List<LibraryEntry> {
    val titleKey = entries.associate { it.animeId to TitleSearch.normalize(preferredTitle(it.title, it.titleEn, language)) }
    val byTitle = compareBy<LibraryEntry> { titleKey[it.animeId] }

    fun <T : Comparable<T>> valueOrLast(key: (LibraryEntry) -> T?) =
      Comparator<LibraryEntry> { a, b ->
        val ka = key(a)
        val kb = key(b)
        when {
          ka == null && kb == null -> 0
          ka == null -> 1
          kb == null -> -1
          ascending -> ka.compareTo(kb)
          else -> kb.compareTo(ka)
        }
      }

    val primary =
      when (by) {
        LibrarySort.Title -> if (ascending) byTitle else byTitle.reversed()
        LibrarySort.LastUpdated -> valueOrLast { it.updatedAt } // ISO-8601 in one offset: sorts as text
        LibrarySort.YourScore -> valueOrLast { e -> e.score.takeIf { it > 0 } }
        LibrarySort.MalScore -> valueOrLast { it.mean }
        LibrarySort.Season ->
          valueOrLast { e -> e.seasonYear?.let { year -> year * 4 + (seasonIndex[e.season] ?: 0) } }
      }
    return entries.sortedWith(primary.then(byTitle))
  }
}
