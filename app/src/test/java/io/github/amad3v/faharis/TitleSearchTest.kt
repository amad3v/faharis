package io.github.amad3v.faharis

import io.github.amad3v.faharis.model.TitleSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleSearchTest {
  private fun matches(
    query: String,
    vararg titles: String?,
  ) = TitleSearch.matches(TitleSearch.key(*titles), TitleSearch.words(query))

  @Test
  fun `case and punctuation are ignored`() {
    assertTrue(matches("oshi no ko", "[Oshi no Ko]"))
    assertTrue(matches("OSHI", "[Oshi no Ko]"))
    assertTrue(matches("jojo s bizarre", "Steel Ball Run: JoJo's Bizarre Adventure"))
    assertTrue(matches("re zero", "Re:Zero kara Hajimeru Isekai Seikatsu"))
  }

  @Test
  fun `accents are ignored on both sides`() {
    assertTrue(matches("pokemon", "Pokémon"))
    assertTrue(matches("pokémon", "Pokemon"))
  }

  @Test
  fun `every word must appear, in any order`() {
    assertTrue(matches("frieren 2", "Sousou no Frieren 2nd Season"))
    assertTrue(matches("season frieren", "Sousou no Frieren 2nd Season"))
    assertFalse(matches("frieren 3", "Sousou no Frieren 2nd Season"))
  }

  @Test
  fun `words match from their start, not from the middle`() {
    assertTrue(matches("fri", "Sousou no Frieren"))
    assertFalse(matches("ieren", "Sousou no Frieren"))
    // "oshi" inside "Itoshiki" must not find Code Geass.
    assertFalse(matches("oshi", "Code Geass: Boukoku no Akito 5 - Itoshiki Mono-tachi e", "Code Geass: Akito the Exiled 5"))
    assertTrue(matches("oshi", "[Oshi no Ko]"))
    assertFalse(matches("ko", "Kusuriya no Hitorigoto", "The Apothecary Diaries"))
    assertTrue(matches("apo dia", "Kusuriya no Hitorigoto", "The Apothecary Diaries"))
  }

  @Test
  fun `either title can match`() {
    assertTrue(matches("apothecary", "Kusuriya no Hitorigoto", "The Apothecary Diaries"))
    assertTrue(matches("kusuriya", "Kusuriya no Hitorigoto", "The Apothecary Diaries"))
    // Words may come from different titles.
    assertTrue(matches("kusuriya diaries", "Kusuriya no Hitorigoto", "The Apothecary Diaries"))
    assertTrue(matches("fool", "Fool Night", null))
  }

  @Test
  fun `a blank query means no filter`() {
    assertEquals(emptyList<String>(), TitleSearch.words("   "))
    assertEquals(emptyList<String>(), TitleSearch.words("!?"))
    assertTrue(matches("", "Anything"))
  }
}
