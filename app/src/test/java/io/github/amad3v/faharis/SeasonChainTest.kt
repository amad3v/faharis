package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.RelatedDto
import io.github.amad3v.faharis.data.remote.SeasonDto
import io.github.amad3v.faharis.model.SeasonChain
import io.github.amad3v.faharis.model.SeasonChain.PREQUEL
import io.github.amad3v.faharis.model.SeasonChain.SEQUEL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeasonChainTest {
  private fun rel(
    id: Int,
    relation: String,
    type: String?,
    year: Int?,
    season: String = "spring",
  ) = RelatedDto(
    node = AnimeDto(id = id, title = "#$id", mediaType = type, startSeason = year?.let { SeasonDto(it, season) }),
    relationType = relation,
  )

  @Test
  fun `follows the TV line over a movie released in between`() {
    val related = listOf(rel(1, SEQUEL, "movie", 2024), rel(2, SEQUEL, "tv", 2025))
    assertEquals(2, SeasonChain.pick(related, SEQUEL, emptySet())?.id)
  }

  @Test
  fun `the closest in time wins among main-line candidates`() {
    val sequels = listOf(rel(1, SEQUEL, "tv", 2026), rel(2, SEQUEL, "ona", 2024, "fall"), rel(3, SEQUEL, "tv", 2024, "winter"))
    assertEquals(3, SeasonChain.pick(sequels, SEQUEL, emptySet())?.id)
    val prequels = listOf(rel(4, PREQUEL, "tv", 2018), rel(5, PREQUEL, "tv", 2021))
    assertEquals(5, SeasonChain.pick(prequels, PREQUEL, emptySet())?.id)
  }

  @Test
  fun `an unknown start date comes last, other relations and visited entries never`() {
    val related =
      listOf(
        rel(1, SEQUEL, "tv", null),
        rel(2, SEQUEL, "tv", 2027, "fall"),
        rel(3, "side_story", "tv", 2025),
        rel(4, PREQUEL, "tv", 2020),
      )
    assertEquals(2, SeasonChain.pick(related, SEQUEL, emptySet())?.id)
    assertEquals(1, SeasonChain.pick(related, SEQUEL, setOf(2))?.id)
    assertNull(SeasonChain.pick(related, SEQUEL, setOf(1, 2)))
    assertNull(SeasonChain.pick(related, PREQUEL, setOf(4)))
  }
}
