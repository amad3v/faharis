package io.github.amad3v.faharis.model

/**
 * Light or dark, or whatever the system says.
 */
enum class ThemeMode(
  val label: String,
) {
  System("System"),
  Light("Light"),
  Dark("Dark"),
}

/**
 * Where the app's colours come from: the wallpaper (Material You), MAL's blue or one of Tailwind CSS's colours.
 */
enum class AppPalette(
  val label: String,
) {
  Wallpaper("Wallpaper"),
  MalBlue("MAL Blue"),
  Red("Red"),
  Orange("Orange"),
  Amber("Amber"),
  Yellow("Yellow"),
  Lime("Lime"),
  Green("Green"),
  Emerald("Emerald"),
  Teal("Teal"),
  Cyan("Cyan"),
  Sky("Sky"),
  Blue("Blue"),
  Indigo("Indigo"),
  Violet("Violet"),
  Purple("Purple"),
  Fuchsia("Fuchsia"),
  Pink("Pink"),
  Rose("Rose"),
  Slate("Slate"),
  Gray("Gray"),
  Zinc("Zinc"),
  Neutral("Neutral"),
  Stone("Stone"),
}

/**
 * How My Anime orders each status's list.
 */
enum class LibrarySort(
  val label: String,
) {
  Title("Title"),
  LastUpdated("Last updated"),
  YourScore("Your score"),
  MalScore("MAL score"),
  Season("Season"),
}

/**
 * A background of the user's own, one for light mode and one for dark, kept whatever the palette: the palette still
 * colours buttons, chips and highlights. One of the Material You options; off to start with, [DEFAULT_LIGHT] and
 * [DEFAULT_DARK] until changed (Faharis's own backgrounds).
 */
data class OwnBackground(
  val enabled: Boolean = false,
  val light: Int = DEFAULT_LIGHT,
  val dark: Int = DEFAULT_DARK,
) {
  fun forMode(dark: Boolean): Int = if (dark) this.dark else light

  companion object {
    /**
     * Tailwind's slate-50.
     */
    const val DEFAULT_LIGHT: Int = 0xFFF8FAFC.toInt()

    /**
     * Faharis's near-black, the icon's background.
     */
    const val DEFAULT_DARK: Int = 0xFF020408.toInt()
  }
}

/**
 * Colours typed as six hex digits (RRGGBB, with or without a leading #), always opaque.
 */
object HexColor {
  /**
   * The opaque colour [text] spells, or null if it isn't six hex digits.
   */
  fun parse(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || !digits.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    return (0xFF000000 or digits.toLong(16)).toInt()
  }

  /**
   * "#F8FAFC": the RGB of [argb], upper case.
   */
  fun format(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)
}
