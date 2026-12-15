package io.github.amad3v.faharis.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import io.github.amad3v.faharis.model.AppPalette
import io.github.amad3v.faharis.model.OwnBackground
import io.github.amad3v.faharis.model.ThemeMode

@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean =
  when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
  }

/**
 * The palette's fixed schemes; null for Wallpaper, whose colours come from the system (Material You).
 */
fun AppPalette.fixed(): FixedPalette? =
  when (this) {
    AppPalette.Wallpaper -> null
    AppPalette.MalBlue -> FixedPalettes.MalBlue
    AppPalette.Red -> FixedPalettes.Red
    AppPalette.Orange -> FixedPalettes.Orange
    AppPalette.Amber -> FixedPalettes.Amber
    AppPalette.Yellow -> FixedPalettes.Yellow
    AppPalette.Lime -> FixedPalettes.Lime
    AppPalette.Green -> FixedPalettes.Green
    AppPalette.Emerald -> FixedPalettes.Emerald
    AppPalette.Teal -> FixedPalettes.Teal
    AppPalette.Cyan -> FixedPalettes.Cyan
    AppPalette.Sky -> FixedPalettes.Sky
    AppPalette.Blue -> FixedPalettes.Blue
    AppPalette.Indigo -> FixedPalettes.Indigo
    AppPalette.Violet -> FixedPalettes.Violet
    AppPalette.Purple -> FixedPalettes.Purple
    AppPalette.Fuchsia -> FixedPalettes.Fuchsia
    AppPalette.Pink -> FixedPalettes.Pink
    AppPalette.Rose -> FixedPalettes.Rose
    AppPalette.Slate -> FixedPalettes.Slate
    AppPalette.Gray -> FixedPalettes.Gray
    AppPalette.Zinc -> FixedPalettes.Zinc
    AppPalette.Neutral -> FixedPalettes.Neutral
    AppPalette.Stone -> FixedPalettes.Stone
  }

@Composable
@ReadOnlyComposable
fun AppPalette.scheme(dark: Boolean): ColorScheme {
  val fixed = fixed()
  return when {
    fixed != null -> if (dark) fixed.dark else fixed.light
    // Wallpaper colours exist on every supported version (minSdk 31), AOSP-based systems included.
    dark -> dynamicDarkColorScheme(LocalContext.current)
    else -> dynamicLightColorScheme(LocalContext.current)
  }
}

/**
 * Whether the theme in effect is dark, read from its colours (so it holds whatever the theme setting is).
 */
val ColorScheme.isDark: Boolean
  get() = surface.luminance() < 0.5f

/**
 * The scheme with [color] as its background: the screens and bars (background, surface) and the lowest container
 * level, which sits at the surface's level or below it. Cards, sheets and the navigation bar keep the palette's
 * tinted containers, so they still stand out from the background.
 */
fun ColorScheme.withBackground(color: Color): ColorScheme = copy(background = color, surface = color, surfaceContainerLowest = color)

/**
 * How far apart two colours are for reading, from 1 (the same) to 21 (black on white): WCAG's contrast ratio.
 */
fun contrast(
  a: Color,
  b: Color,
): Float {
  val (light, dark) = if (a.luminance() >= b.luminance()) a to b else b to a
  return (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)
}

/**
 * Faharis's own colours, coral on near-black (slate in light mode): the app's look while Material You is off.
 */
fun faharisScheme(dark: Boolean): ColorScheme = if (dark) FixedPalettes.Faharis.dark else FixedPalettes.Faharis.light

/**
 * The app's colours: Faharis's own, or with [materialYou] on, the [palette] (the wallpaper's or a fixed one) on the
 * user's own [background] when they set one.
 */
@Composable
fun FaharisTheme(
  mode: ThemeMode = ThemeMode.System,
  materialYou: Boolean = false,
  palette: AppPalette = AppPalette.Wallpaper,
  background: OwnBackground = OwnBackground(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(colorScheme = appScheme(mode.isDark(), materialYou, palette, background), content = content)
}

@Composable
@ReadOnlyComposable
fun appScheme(
  dark: Boolean,
  materialYou: Boolean,
  palette: AppPalette,
  background: OwnBackground,
): ColorScheme =
  when {
    !materialYou -> faharisScheme(dark)
    background.enabled -> palette.scheme(dark).withBackground(Color(background.forMode(dark)))
    else -> palette.scheme(dark)
  }
