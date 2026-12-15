package io.github.amad3v.faharis.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.TitleLanguage
import io.github.amad3v.faharis.model.otherTitle
import io.github.amad3v.faharis.model.preferredTitle

/**
 * The title-language setting, provided once at the root so any composable can show the chosen title.
 */
val LocalTitleLanguage = staticCompositionLocalOf { TitleLanguage.Original }

val AnimeCard.shownTitle: String
  @Composable @ReadOnlyComposable
  get() = preferredTitle(title, titleEn, LocalTitleLanguage.current)

val LibraryEntry.shownTitle: String
  @Composable @ReadOnlyComposable
  get() = preferredTitle(title, titleEn, LocalTitleLanguage.current)

val AnimeDto.shownTitle: String
  @Composable @ReadOnlyComposable
  get() = preferredTitle(title, alternativeTitles?.en, LocalTitleLanguage.current)

/**
 * Shown under the main title on the details page.
 */
val AnimeDto.secondaryTitle: String?
  @Composable @ReadOnlyComposable
  get() = otherTitle(title, alternativeTitles?.en, LocalTitleLanguage.current)
