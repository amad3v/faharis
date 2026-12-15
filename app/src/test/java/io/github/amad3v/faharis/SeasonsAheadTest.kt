package io.github.amad3v.faharis

import io.github.amad3v.faharis.model.AnimeSeason
import io.github.amad3v.faharis.model.SeasonName
import io.github.amad3v.faharis.ui.discover.SeasonsAhead
import io.github.amad3v.faharis.ui.discover.findNewestSeason
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class SeasonsAheadTest {
  private val fall2026 = AnimeSeason(2026, SeasonName.Fall)
  private val spring2027 = AnimeSeason(2027, SeasonName.Spring)

  /**
   * A fake MAL with pages up to Spring 2027 and "not found" after it.
   */
  private fun mal(
    asked: MutableList<AnimeSeason>,
    offlineFrom: AnimeSeason? = null,
  ): suspend (AnimeSeason) -> Unit =
    { season ->
      asked += season
      if (offlineFrom != null && season >= offlineFrom) throw IOException("offline")
      if (season > spring2027) throw HttpException(Response.error<Unit>(404, "{}".toResponseBody()))
    }

  @Test
  fun `stops at the season before MAL's not found`() =
    runTest {
      val asked = mutableListOf<AnimeSeason>()
      assertEquals(SeasonsAhead(spring2027, settled = true), findNewestSeason(fall2026, 8, mal(asked)))
      // Winter, Spring, then Summer's "not found": nothing asked past it.
      assertEquals(listOf(fall2026.next(), spring2027, spring2027.next()), asked)
    }

  @Test
  fun `offline leaves it unsettled, to try again from where it got to`() =
    runTest {
      val asked = mutableListOf<AnimeSeason>()
      val found = findNewestSeason(fall2026, 8, mal(asked, offlineFrom = spring2027))
      assertEquals(SeasonsAhead(fall2026.next(), settled = false), found)
      assertEquals(SeasonsAhead(spring2027, settled = true), findNewestSeason(found.newest, 8, mal(mutableListOf())))
    }

  @Test
  fun `gives up looking after the most seasons it asks for`() =
    runTest {
      val found = findNewestSeason(AnimeSeason(2020, SeasonName.Winter), 2) {}
      assertEquals(SeasonsAhead(AnimeSeason(2020, SeasonName.Summer), settled = true), found)
    }
}
