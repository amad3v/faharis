package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.PictureDto
import io.github.amad3v.faharis.model.AnimeSeason
import io.github.amad3v.faharis.model.SeasonName
import io.github.amad3v.faharis.ui.details.pictureUrls
import io.github.amad3v.faharis.ui.discover.SeasonIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeSeasonTest {
  @Test
  fun `seasons step across years both ways`() {
    val fall = AnimeSeason(2026, SeasonName.Fall)
    assertEquals(AnimeSeason(2027, SeasonName.Winter), fall.next())
    assertEquals(AnimeSeason(2026, SeasonName.Summer), fall.previous())
    assertEquals(AnimeSeason(2026, SeasonName.Fall), AnimeSeason(2027, SeasonName.Winter).previous())
    assertEquals(fall, fall.next().previous())
  }

  @Test
  fun `seasons order by time and round-trip through their index`() {
    val winter = AnimeSeason(2027, SeasonName.Winter)
    val fall = AnimeSeason(2026, SeasonName.Fall)
    assertTrue(fall < winter)
    assertEquals(1, winter.index - fall.index)
    assertEquals(winter, maxOf(fall, winter))
    assertEquals(fall, AnimeSeason.at(fall.index))
    assertEquals(AnimeSeason(1917, SeasonName.Winter), SeasonIndex.at(0))
    assertEquals(0, SeasonIndex.of(AnimeSeason(1916, SeasonName.Fall)))
    assertEquals(winter, SeasonIndex.at(SeasonIndex.of(winter)))
  }

  @Test
  fun `the viewer shows the cover first, large sizes, without repeats`() {
    val cover = PictureDto("c.jpg", "cl.jpg")
    val anime =
      AnimeDto(
        id = 1,
        title = "x",
        mainPicture = cover,
        pictures = listOf(PictureDto("a.jpg", null), cover, PictureDto("b.jpg", "bl.jpg")),
      )
    assertEquals(listOf("cl.jpg", "a.jpg", "bl.jpg"), anime.pictureUrls())
    assertEquals(emptyList<String>(), AnimeDto(id = 1, title = "x").pictureUrls())
  }
}
