package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.GenreOrder
import io.github.amad3v.faharis.model.ListStats
import io.github.amad3v.faharis.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListStatsTest {
  private var nextId = 1

  private fun entry(
    score: Int,
    genres: String,
    status: WatchStatus = WatchStatus.Completed,
  ) = LibraryEntry(nextId++, "x", null, null, "tv", null, 12, 7.0, 2020, "fall", status.api, score, 12, false, null, genres = genres)

  @Test
  fun `score counts, mean and the commonest score`() {
    val stats = ListStats.of(listOf(entry(8, ""), entry(8, ""), entry(6, ""), entry(0, ""), entry(9, "", WatchStatus.PlanToWatch)))
    assertEquals(listOf(0, 0, 0, 0, 0, 1, 0, 2, 1, 0), stats.scoreCounts)
    assertEquals(4, stats.scored)
    assertEquals(1, stats.unscored)
    assertEquals(7.75, stats.meanScore!!, 1e-9)
    assertEquals(8, stats.commonestScore)
  }

  @Test
  fun `a tie picks the higher score, and nothing scored has no mean`() {
    assertEquals(9, ListStats.of(listOf(entry(7, ""), entry(9, ""))).commonestScore)
    val none = ListStats.of(listOf(entry(0, "")))
    assertNull(none.meanScore)
    assertNull(none.commonestScore)
  }

  @Test
  fun `genres count watched entries only, most common first`() {
    val stats =
      ListStats.of(
        listOf(
          entry(8, "Action|Drama"),
          entry(6, "Action"),
          entry(0, "Action|Comedy"),
          entry(10, "Drama"),
          entry(9, "Drama|Romance", WatchStatus.PlanToWatch),
        ),
      )
    val top = stats.topGenres(GenreOrder.MostWatched)
    assertEquals(listOf("Action", "Drama", "Comedy"), top.map { it.name })
    assertEquals(3, top[0].count)
    // The unscored entry is left out of the mean.
    assertEquals(7.0, top[0].meanScore!!, 1e-9)
    assertNull(top[2].meanScore)
  }

  @Test
  fun `highest rated needs enough scored entries`() {
    val entries = listOf(entry(10, "Drama")) + List(3) { entry(7, "Action") } + List(3) { entry(9, "Mystery") }
    val top = ListStats.of(entries).topGenres(GenreOrder.HighestRated)
    assertEquals(listOf("Mystery", "Action"), top.map { it.name })
  }
}
