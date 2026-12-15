package io.github.amad3v.faharis

import io.github.amad3v.faharis.model.TitleLanguage.English
import io.github.amad3v.faharis.model.TitleLanguage.Original
import io.github.amad3v.faharis.model.otherTitle
import io.github.amad3v.faharis.model.preferredTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleTest {
  private val romaji = "Kusuriya no Hitorigoto 3rd Season"
  private val english = "The Apothecary Diaries Season 3"

  @Test
  fun `the chosen language comes first`() {
    assertEquals(romaji, preferredTitle(romaji, english, Original))
    assertEquals(english, preferredTitle(romaji, english, English))
  }

  @Test
  fun `English falls back to the original when MAL has none`() {
    assertEquals("Shiguang Dailiren III", preferredTitle("Shiguang Dailiren III", null, English))
    // MAL sends "" rather than omitting the field for some shows.
    assertEquals("Shiguang Dailiren III", preferredTitle("Shiguang Dailiren III", "", English))
    assertEquals("Shiguang Dailiren III", preferredTitle("Shiguang Dailiren III", "  ", English))
  }

  @Test
  fun `the other title is the one not shown, and only if it differs`() {
    assertEquals(english, otherTitle(romaji, english, Original))
    assertEquals(romaji, otherTitle(romaji, english, English))
    assertNull(otherTitle("One Piece", "One Piece", English))
    // Same words, different casing: not worth a second line.
    assertNull(otherTitle("[Oshi no Ko]", "[Oshi No Ko]", Original))
    assertNull(otherTitle("Shiguang Dailiren III", null, English))
    assertNull(otherTitle("Shiguang Dailiren III", "", Original))
  }
}
