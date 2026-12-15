package io.github.amad3v.faharis.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.amad3v.faharis.model.AppPalette
import io.github.amad3v.faharis.model.LibrarySort
import io.github.amad3v.faharis.model.OwnBackground
import io.github.amad3v.faharis.model.ThemeMode
import io.github.amad3v.faharis.model.TitleLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * User preferences, kept on this device. Each one is a StateFlow the UI collects and a setter that saves it.
 */
@Singleton
class SettingsRepository
  @Inject
  constructor(
    @ApplicationContext context: Context,
  ) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val title = EnumSetting(prefs, "title_language", TitleLanguage.Original)
    val titleLanguage: StateFlow<TitleLanguage> = title.flow

    fun setTitleLanguage(language: TitleLanguage) = title.set(language)

    private val recommendations = BooleanSetting(prefs, "show_recommendations", true)

    /**
     * Whether an anime's page ends with MAL's "If you liked this" recommendations.
     */
    val showRecommendations: StateFlow<Boolean> = recommendations.flow

    fun setShowRecommendations(show: Boolean) = recommendations.set(show)

    private val theme = EnumSetting(prefs, "theme_mode", ThemeMode.System)
    val themeMode: StateFlow<ThemeMode> = theme.flow

    fun setThemeMode(mode: ThemeMode) = theme.set(mode)

    private val materialYouSetting = BooleanSetting(prefs, "material_you", false)

    /**
     * Whether the app takes its colours from Material You: the wallpaper or a chosen palette, with the user's own
     * background if set. Off (the default), it uses Faharis's own coral scheme.
     */
    val materialYou: StateFlow<Boolean> = materialYouSetting.flow

    fun setMaterialYou(on: Boolean) = materialYouSetting.set(on)

    private val paletteSetting = EnumSetting(prefs, "palette", AppPalette.Wallpaper)
    val palette: StateFlow<AppPalette> = paletteSetting.flow

    fun setPalette(palette: AppPalette) = paletteSetting.set(palette)

    private val ownBackgroundOn = BooleanSetting(prefs, "own_background", false)
    private val backgroundLight = IntSetting(prefs, "background_light", OwnBackground.DEFAULT_LIGHT)
    private val backgroundDark = IntSetting(prefs, "background_dark", OwnBackground.DEFAULT_DARK)

    private val ownBackgroundState =
      MutableStateFlow(OwnBackground(ownBackgroundOn.flow.value, backgroundLight.flow.value, backgroundDark.flow.value))

    /**
     * The user's own background for light and dark mode, in place of the palette's.
     */
    val ownBackground: StateFlow<OwnBackground> = ownBackgroundState.asStateFlow()

    fun setOwnBackground(value: OwnBackground) {
      ownBackgroundOn.set(value.enabled)
      backgroundLight.set(value.light)
      backgroundDark.set(value.dark)
      ownBackgroundState.value = value
    }

    private val sort = EnumSetting(prefs, "library_sort", LibrarySort.Title)
    val librarySort: StateFlow<LibrarySort> = sort.flow

    fun setLibrarySort(order: LibrarySort) = sort.set(order)

    private val hideListed = BooleanSetting(prefs, "discover_hide_listed", false)

    /**
     * Whether Discover leaves out anime already on the user's list.
     */
    val discoverHidesListed: StateFlow<Boolean> = hideListed.flow

    fun setDiscoverHidesListed(value: Boolean) = hideListed.set(value)

    private val ascending = BooleanSetting(prefs, "library_sort_ascending", true)
    val librarySortAscending: StateFlow<Boolean> = ascending.flow

    fun setLibrarySortAscending(value: Boolean) = ascending.set(value)
  }

/**
 * An enum saved by name; an unknown saved name (a removed option) falls back to [default].
 */
private class EnumSetting<E : Enum<E>>(
  private val prefs: SharedPreferences,
  private val key: String,
  default: E,
) {
  private val state =
    MutableStateFlow(
      prefs.getString(key, null)?.let { saved -> default.declaringJavaClass.enumConstants?.firstOrNull { it.name == saved } }
        ?: default,
    )
  val flow: StateFlow<E> = state.asStateFlow()

  fun set(value: E) {
    prefs.edit { putString(key, value.name) }
    state.value = value
  }
}

private class IntSetting(
  private val prefs: SharedPreferences,
  private val key: String,
  default: Int,
) {
  private val state = MutableStateFlow(prefs.getInt(key, default))
  val flow: StateFlow<Int> = state.asStateFlow()

  fun set(value: Int) {
    prefs.edit { putInt(key, value) }
    state.value = value
  }
}

private class BooleanSetting(
  private val prefs: SharedPreferences,
  private val key: String,
  default: Boolean,
) {
  private val state = MutableStateFlow(prefs.getBoolean(key, default))
  val flow: StateFlow<Boolean> = state.asStateFlow()

  fun set(value: Boolean) {
    prefs.edit { putBoolean(key, value) }
    state.value = value
  }
}
