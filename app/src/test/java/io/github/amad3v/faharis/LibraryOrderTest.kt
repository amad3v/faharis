package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.LibraryOrder
import io.github.amad3v.faharis.model.LibrarySort
import io.github.amad3v.faharis.model.TitleLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryOrderTest {
  private fun entry(
    id: Int,
    title: String,
    en: String? = null,
    score: Int = 0,
    mean: Double? = null,
    updated: String? = null,
    year: Int? = null,
    season: String? = null,
  ) = LibraryEntry(id, title, en, null, "tv", null, 12, mean, year, season, "watching", score, 0, false, updated)

  private fun ids(
    by: LibrarySort,
    ascending: Boolean,
    vararg entries: LibraryEntry,
    language: TitleLanguage = TitleLanguage.Original,
  ) = LibraryOrder.sort(entries.toList(), by, ascending, language).map { it.animeId }

  @Test
  fun `titles sort as shown, ignoring case and leading punctuation`() {
    val oshi = entry(1, "[Oshi no Ko]")
    val frieren = entry(2, "Sousou no Frieren", "Frieren: Beyond Journey's End")
    val apothecary = entry(3, "kusuriya no Hitorigoto", "The Apothecary Diaries")
    assertEquals(listOf(3, 1, 2), ids(LibrarySort.Title, true, oshi, frieren, apothecary))
    assertEquals(listOf(2, 1, 3), ids(LibrarySort.Title, false, oshi, frieren, apothecary))
    // In English: Frieren, Oshi no Ko (no English title), The Apothecary Diaries.
    assertEquals(listOf(2, 1, 3), ids(LibrarySort.Title, true, oshi, frieren, apothecary, language = TitleLanguage.English))
  }

  @Test
  fun `missing values go last either way, ties fall back to the title`() {
    val unscored = entry(1, "A")
    val eight = entry(2, "B", score = 8)
    val tenZ = entry(3, "Z", score = 10)
    val tenC = entry(4, "C", score = 10)
    assertEquals(listOf(4, 3, 2, 1), ids(LibrarySort.YourScore, false, unscored, eight, tenZ, tenC))
    assertEquals(listOf(2, 4, 3, 1), ids(LibrarySort.YourScore, true, unscored, eight, tenZ, tenC))

    val noMean = entry(5, "A")
    val mean = entry(6, "B", mean = 7.1)
    assertEquals(listOf(6, 5), ids(LibrarySort.MalScore, true, noMean, mean))
    assertEquals(listOf(6, 5), ids(LibrarySort.MalScore, false, noMean, mean))
  }

  @Test
  fun `seasons and update times sort chronologically`() {
    val fall23 = entry(1, "A", year = 2023, season = "fall")
    val winter24 = entry(2, "B", year = 2024, season = "winter")
    val spring23 = entry(3, "C", year = 2023, season = "spring")
    val unknown = entry(4, "D")
    assertEquals(listOf(3, 1, 2, 4), ids(LibrarySort.Season, true, fall23, winter24, spring23, unknown))
    assertEquals(listOf(2, 1, 3, 4), ids(LibrarySort.Season, false, fall23, winter24, spring23, unknown))

    val old = entry(5, "A", updated = "2024-01-02T10:00:00+00:00")
    val recent = entry(6, "B", updated = "2026-12-14T03:00:00+00:00")
    assertEquals(listOf(6, 5), ids(LibrarySort.LastUpdated, false, old, recent))
  }
}
