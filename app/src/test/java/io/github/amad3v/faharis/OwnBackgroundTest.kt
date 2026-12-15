package io.github.amad3v.faharis

import androidx.compose.ui.graphics.Color
import io.github.amad3v.faharis.model.AppPalette
import io.github.amad3v.faharis.model.HexColor
import io.github.amad3v.faharis.model.OwnBackground
import io.github.amad3v.faharis.ui.settings.materialYouSummary
import io.github.amad3v.faharis.ui.theme.contrast
import io.github.amad3v.faharis.ui.theme.faharisScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnBackgroundTest {
  @Test
  fun `hex codes parse with or without a hash, in either case, always opaque`() {
    assertEquals(0xFFF8FAFC.toInt(), HexColor.parse("#f8fafc"))
    assertEquals(0xFF0A0000.toInt(), HexColor.parse("0A0000"))
    assertEquals(0xFF000000.toInt(), HexColor.parse(" 000000 "))
  }

  @Test
  fun `anything but six hex digits is refused`() {
    listOf("", "#", "F8FAF", "F8FAFC0", "G8FAFC", "#FFF", "80F8FAFC").forEach { assertNull(it, HexColor.parse(it)) }
  }

  @Test
  fun `codes format back the way they were typed`() {
    assertEquals("#F8FAFC", HexColor.format(OwnBackground.DEFAULT_LIGHT))
    assertEquals("#020408", HexColor.format(OwnBackground.DEFAULT_DARK))
    assertEquals(OwnBackground.DEFAULT_DARK, HexColor.parse(HexColor.format(OwnBackground.DEFAULT_DARK)))
  }

  @Test
  fun `each mode takes its own colour`() {
    val own = OwnBackground(enabled = true, light = 1, dark = 2)
    assertEquals(1, own.forMode(dark = false))
    assertEquals(2, own.forMode(dark = true))
  }

  @Test
  fun `contrast runs from 1 for the same colour to 21 for black on white`() {
    assertEquals(1f, contrast(Color.Gray, Color.Gray), 0.01f)
    assertEquals(21f, contrast(Color.Black, Color.White), 0.01f)
    assertEquals(contrast(Color.White, Color.Red), contrast(Color.Red, Color.White))
    // Light text on the default dark background reads easily.
    assertTrue(contrast(Color(OwnBackground.DEFAULT_DARK), Color(0xFFE6E1E5)) > 12f)
  }

  @Test
  fun `Faharis's own scheme pins the brand colours`() {
    val dark = faharisScheme(dark = true)
    assertEquals(Color(0xFF020408), dark.background)
    assertEquals(Color(0xFF020408), dark.surface)
    assertEquals(Color(0xFFEC7F5F), dark.primary)
    val light = faharisScheme(dark = false)
    assertEquals(Color(0xFFF8FAFC), light.background)
    assertEquals(Color(0xFFF8FAFC), light.surface)
    assertEquals(Color(0xFFEC7F5F), light.primaryContainer)
  }

  @Test
  fun `Faharis's coral and its text stay readable in both modes`() {
    for (scheme in listOf(faharisScheme(dark = true), faharisScheme(dark = false))) {
      // Coral text and icons on the background, text on coral buttons, body text: all at least WCAG's 4.5:1.
      assertTrue(contrast(scheme.primary, scheme.background) >= 4.5f)
      assertTrue(contrast(scheme.onPrimary, scheme.primary) >= 4.5f)
      assertTrue(contrast(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f)
      assertTrue(contrast(scheme.onSurface, scheme.surface) >= 4.5f)
      assertTrue(contrast(scheme.onSurfaceVariant, scheme.surfaceContainer) >= 4.5f)
    }
  }

  @Test
  fun `Faharis's accents are warm, never the navy's blue`() {
    for (dark in listOf(true, false)) {
      val s = faharisScheme(dark)
      // The navigation bar's indicator, selected segmented buttons and chips, and the rank tags.
      for (accent in listOf(s.secondary, s.secondaryContainer, s.onSecondaryContainer, s.tertiary, s.tertiaryContainer)) {
        val hue = hue(accent)
        assertTrue("dark=$dark: $accent has hue $hue", hue <= 60f || hue >= 330f)
      }
      assertTrue(contrast(s.onSecondaryContainer, s.secondaryContainer) >= 4.5f)
      assertTrue(contrast(s.onTertiaryContainer, s.tertiaryContainer) >= 4.5f)
    }
  }

  /**
   * The HSV hue, 0 to 360.
   */
  private fun hue(c: Color): Float {
    val max = maxOf(c.red, c.green, c.blue)
    val d = max - minOf(c.red, c.green, c.blue)
    if (d == 0f) return 0f
    val h =
      when (max) {
        c.red -> ((c.green - c.blue) / d).mod(6f)
        c.green -> (c.blue - c.red) / d + 2
        else -> (c.red - c.green) / d + 4
      }
    return h * 60
  }

  @Test
  fun `the Material You summary says what is in use`() {
    assertTrue(
      materialYouSummary(false, AppPalette.Rose, OwnBackground(enabled = true)).startsWith("Off: Faharis's own coral and black"),
    )
    assertEquals("Colours from your wallpaper", materialYouSummary(true, AppPalette.Wallpaper, OwnBackground()))
    assertEquals("Rose colours, on your own background", materialYouSummary(true, AppPalette.Rose, OwnBackground(enabled = true)))
  }
}
