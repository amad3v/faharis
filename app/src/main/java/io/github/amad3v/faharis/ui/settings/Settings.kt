package io.github.amad3v.faharis.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.model.AppPalette
import io.github.amad3v.faharis.model.HexColor
import io.github.amad3v.faharis.model.OwnBackground
import io.github.amad3v.faharis.model.ThemeMode
import io.github.amad3v.faharis.model.TitleLanguage
import io.github.amad3v.faharis.ui.theme.contrast
import io.github.amad3v.faharis.ui.theme.isDark
import io.github.amad3v.faharis.ui.theme.scheme
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
  @Inject
  constructor(
    private val settings: SettingsRepository,
  ) : ViewModel() {
    val themeMode = settings.themeMode

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    val materialYou = settings.materialYou

    fun setMaterialYou(on: Boolean) = settings.setMaterialYou(on)

    val palette = settings.palette

    fun setPalette(palette: AppPalette) = settings.setPalette(palette)

    val ownBackground = settings.ownBackground

    fun setOwnBackground(value: OwnBackground) = settings.setOwnBackground(value)

    val titleLanguage = settings.titleLanguage

    fun setTitleLanguage(language: TitleLanguage) = settings.setTitleLanguage(language)

    val showRecommendations = settings.showRecommendations

    fun setShowRecommendations(show: Boolean) = settings.setShowRecommendations(show)
  }

/**
 * The Settings tab: every change applies and is saved at once. Material You's options have a page of their own.
 */
@Composable
fun SettingsScreen(
  onOpenMaterialYou: () -> Unit,
  vm: SettingsViewModel = hiltViewModel(),
) {
  val themeMode by vm.themeMode.collectAsStateWithLifecycle()
  val materialYou by vm.materialYou.collectAsStateWithLifecycle()
  val palette by vm.palette.collectAsStateWithLifecycle()
  val ownBackground by vm.ownBackground.collectAsStateWithLifecycle()
  val titleLanguage by vm.titleLanguage.collectAsStateWithLifecycle()
  val showRecommendations by vm.showRecommendations.collectAsStateWithLifecycle()

  Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
    Column(
      Modifier
        .padding(padding)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SettingsCard("Appearance") {
        Setting("Theme")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
          ThemeMode.entries.forEachIndexed { i, mode ->
            SegmentedButton(
              selected = mode == themeMode,
              onClick = { vm.setThemeMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
              label = { Text(mode.label) },
            )
          }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        TwoTargetSwitchSetting(
          "Material You",
          materialYouSummary(materialYou, palette, ownBackground),
          checked = materialYou,
          onChange = vm::setMaterialYou,
          onOpen = onOpenMaterialYou,
        )
      }
      ContentCard(titleLanguage, vm::setTitleLanguage, showRecommendations, vm::setShowRecommendations)
    }
  }
}

/**
 * What Material You does now: off, Faharis's own colours; on, the palette and background in use.
 */
internal fun materialYouSummary(
  on: Boolean,
  palette: AppPalette,
  background: OwnBackground,
): String =
  if (!on) {
    "Off: Faharis's own coral and black. Open for colours from your wallpaper, other palettes and your own background."
  } else {
    val colours = if (palette == AppPalette.Wallpaper) "Colours from your wallpaper" else "${palette.label} colours"
    colours + if (background.enabled) ", on your own background" else ""
  }

/**
 * Material You's page: its main switch, then the options it turns on, the palette and the user's own background.
 * While it is off they stay on screen, dimmed and out of reach, so it's clear what turning it on offers.
 */
@Composable
fun MaterialYouScreen(
  onBack: () -> Unit,
  vm: SettingsViewModel = hiltViewModel(),
) {
  val materialYou by vm.materialYou.collectAsStateWithLifecycle()
  val palette by vm.palette.collectAsStateWithLifecycle()
  val ownBackground by vm.ownBackground.collectAsStateWithLifecycle()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Material You") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
      )
    },
  ) { padding ->
    Column(
      Modifier
        .padding(padding)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      MainSwitch("Use Material You", checked = materialYou, onChange = vm::setMaterialYou)
      Text(
        "Off, Faharis uses its own colours: coral on black in dark mode, on slate white in light mode. On, it " +
          "takes them from your wallpaper or one of the palettes below.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      val dim = Modifier.alpha(if (materialYou) 1f else DISABLED_ALPHA)
      SettingsCard("Colours", dim) {
        Setting(palette.label + if (palette == AppPalette.Wallpaper) " — taken from your wallpaper" else "")
        PaletteSwatches(palette, vm::setPalette, enabled = materialYou)
      }
      SettingsCard("Background", dim) {
        OwnBackgroundSettings(palette, ownBackground, vm::setOwnBackground, enabled = materialYou)
      }
    }
  }
}

/**
 * Material's alpha for disabled content.
 */
private const val DISABLED_ALPHA = 0.38f

@Composable
private fun OwnBackgroundSettings(
  palette: AppPalette,
  ownBackground: OwnBackground,
  onOwnBackground: (OwnBackground) -> Unit,
  enabled: Boolean,
) {
  SwitchSetting(
    "Own background",
    "Keep the palette's colours for buttons and highlights, on a background of your own for light and dark mode.",
    checked = ownBackground.enabled,
    onChange = { onOwnBackground(ownBackground.copy(enabled = it)) },
    enabled = enabled,
  )
  if (ownBackground.enabled) {
    BackgroundField("Light mode", ownBackground.light, palette.scheme(dark = false).onSurface, enabled) {
      onOwnBackground(ownBackground.copy(light = it))
    }
    BackgroundField("Dark mode", ownBackground.dark, palette.scheme(dark = true).onSurface, enabled) {
      onOwnBackground(ownBackground.copy(dark = it))
    }
    val defaults = OwnBackground(enabled = true)
    if (ownBackground != defaults) {
      TextButton(onClick = { onOwnBackground(defaults) }, enabled = enabled) {
        Text("Reset to ${HexColor.format(defaults.light)} and ${HexColor.format(defaults.dark)}")
      }
    }
  }
}

/**
 * A setting with two targets, as in Android's own Settings: the text opens its page of options, the switch beside
 * it (past a divider) turns it on and off without leaving.
 */
@Composable
private fun TwoTargetSwitchSetting(
  name: String,
  description: String,
  checked: Boolean,
  onChange: (Boolean) -> Unit,
  onOpen: () -> Unit,
) {
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
    Box(
      Modifier
        .weight(1f)
        .clip(MaterialTheme.shapes.small)
        .clickable(onClickLabel = "Open $name options", role = Role.Button, onClick = onOpen)
        .padding(vertical = 8.dp),
    ) {
      Setting(name, description)
    }
    VerticalDivider(Modifier.padding(horizontal = 16.dp).height(40.dp))
    Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = name })
  }
}

/**
 * The main switch at the top of a setting's page, as in Android's Settings: a filled bar, tinted while on.
 */
@Composable
private fun MainSwitch(
  name: String,
  checked: Boolean,
  onChange: (Boolean) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(28.dp),
    color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
  ) {
    Row(
      Modifier
        .fillMaxWidth()
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
        .padding(horizontal = 24.dp, vertical = 20.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
      Switch(checked = checked, onCheckedChange = null)
    }
  }
}

/**
 * One mode's background: a swatch beside its hex code, saved as soon as the code is complete. Warns when the
 * palette's text for that mode would be hard to read on it (below WCAG's 4.5:1).
 */
@Composable
private fun BackgroundField(
  label: String,
  color: Int,
  text: Color,
  enabled: Boolean,
  onChange: (Int) -> Unit,
) {
  // What is typed, which may be half a code; it starts again from the saved colour whenever that changes (reset).
  var typed by remember(color) { mutableStateOf(HexColor.format(color).removePrefix("#")) }
  val parsed = HexColor.parse(typed)
  val shown = Color(parsed ?: color)
  val readable = contrast(shown, text) >= 4.5f
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Box(
      Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(shown)
        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      // A sample of the text on it.
      Text("Aa", color = text, style = MaterialTheme.typography.titleMedium)
    }
    OutlinedTextField(
      value = typed,
      onValueChange = { value ->
        typed =
          value
            .removePrefix("#")
            .filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
            .take(6)
            .uppercase()
        HexColor.parse(typed)?.let(onChange)
      },
      modifier = Modifier.weight(1f),
      enabled = enabled,
      label = { Text(label) },
      prefix = { Text("#") },
      singleLine = true,
      isError = parsed == null,
      supportingText = {
        when {
          parsed == null -> Text("Six hex digits, like F8FAFC")
          !readable -> Text("Text may be hard to read on this colour")
        }
      },
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
    )
  }
}

/**
 * One circle per palette, wrapping onto as many rows as needed, in that palette's own colours for the current
 * light/dark mode; the chosen one ticked.
 */
@Composable
private fun PaletteSwatches(
  selected: AppPalette,
  onPick: (AppPalette) -> Unit,
  enabled: Boolean,
) {
  val dark = MaterialTheme.colorScheme.isDark
  FlowRow(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    AppPalette.entries.forEach { palette ->
      val scheme = palette.scheme(dark)
      val isSelected = palette == selected
      Box(
        Modifier
          .size(48.dp)
          .clip(CircleShape)
          .border(
            width = if (isSelected) 3.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
            shape = CircleShape,
          ).selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = { onPick(palette) })
          .semantics { contentDescription = palette.label },
      ) {
        // Primary on top, secondary and tertiary below: the palette at a glance.
        Column(Modifier.fillMaxSize()) {
          Box(Modifier.fillMaxWidth().weight(1f).background(scheme.primary))
          Row(Modifier.fillMaxWidth().weight(1f)) {
            Box(Modifier.fillMaxSize().weight(1f).background(scheme.secondaryContainer))
            Box(Modifier.fillMaxSize().weight(1f).background(scheme.tertiaryContainer))
          }
        }
        when {
          isSelected ->
            Icon(Icons.Rounded.Check, null, Modifier.align(Alignment.Center).size(20.dp), tint = scheme.onPrimary)
          palette == AppPalette.Wallpaper ->
            Icon(Icons.Rounded.Wallpaper, null, Modifier.align(Alignment.Center).size(18.dp), tint = scheme.onPrimary)
        }
      }
    }
  }
}

@Composable
private fun ContentCard(
  titleLanguage: TitleLanguage,
  onTitleLanguage: (TitleLanguage) -> Unit,
  showRecommendations: Boolean,
  onShowRecommendations: (Boolean) -> Unit,
) {
  SettingsCard("Content") {
    Setting("Main title", "Which title to show first. Shows with no English title on MAL keep their original one.")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
      TitleLanguage.entries.forEachIndexed { i, language ->
        SegmentedButton(
          selected = language == titleLanguage,
          onClick = { onTitleLanguage(language) },
          shape = SegmentedButtonDefaults.itemShape(i, TitleLanguage.entries.size),
          label = { Text(language.label) },
        )
      }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    SwitchSetting(
      "“If you liked this”",
      "Show MyAnimeList's recommendations at the end of an anime's page.",
      checked = showRecommendations,
      onChange = onShowRecommendations,
    )
  }
}

/**
 * A setting turned on and off by tapping anywhere on its row; the switch only shows the state.
 */
@Composable
private fun SwitchSetting(
  name: String,
  description: String,
  checked: Boolean,
  onChange: (Boolean) -> Unit,
  enabled: Boolean = true,
) {
  Row(
    Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.weight(1f)) { Setting(name, description) }
    Spacer(Modifier.width(16.dp))
    Switch(checked = checked, onCheckedChange = null, enabled = enabled)
  }
}

@Composable
private fun SettingsCard(
  title: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      content()
    }
  }
}

@Composable
private fun Setting(
  name: String,
  description: String? = null,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(name, style = MaterialTheme.typography.bodyLarge)
    if (description != null) {
      Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
