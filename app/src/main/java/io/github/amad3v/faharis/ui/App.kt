package io.github.amad3v.faharis.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.ui.adaptive.detailPaneMetadata
import io.github.amad3v.faharis.ui.adaptive.isShownBesideList
import io.github.amad3v.faharis.ui.adaptive.listPaneMetadata
import io.github.amad3v.faharis.ui.adaptive.rememberAnimeListDetailStrategy
import io.github.amad3v.faharis.ui.details.DetailsScreen
import io.github.amad3v.faharis.ui.discover.DiscoverScreen
import io.github.amad3v.faharis.ui.library.LibraryScreen
import io.github.amad3v.faharis.ui.profile.ProfileScreen
import io.github.amad3v.faharis.ui.settings.MaterialYouScreen
import io.github.amad3v.faharis.ui.settings.SettingsScreen
import io.github.amad3v.faharis.ui.signin.SigningInDialog
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object LibraryRoute : NavKey

@Serializable data object DiscoverRoute : NavKey

@Serializable data object ProfileRoute : NavKey

@Serializable data class DetailsRoute(
  val animeId: Int,
) : NavKey

@Serializable data object SettingsRoute : NavKey

/**
 * Settings → Material You's options, on the Settings tab's stack.
 */
@Serializable data object MaterialYouRoute : NavKey

private enum class TopLevel(
  val route: NavKey,
  val label: String,
  val icon: ImageVector,
  val selectedIcon: ImageVector,
) {
  Library(LibraryRoute, "My Anime", Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
  Discover(DiscoverRoute, "Discover", Icons.Outlined.Explore, Icons.Rounded.Explore),
  Profile(ProfileRoute, "Profile", Icons.Outlined.AccountCircle, Icons.Rounded.AccountCircle),
  Settings(SettingsRoute, "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings),
}

@Composable
fun FaharisRoot(
  messages: AppMessages,
  settings: SettingsRepository,
  auth: AuthRepository,
) {
  val titleLanguage by settings.titleLanguage.collectAsStateWithLifecycle()
  val signingIn by auth.signingIn.collectAsStateWithLifecycle()
  CompositionLocalProvider(LocalTitleLanguage provides titleLanguage) { AppShell(messages) }
  if (signingIn) SigningInDialog()
}

@Composable
private fun AppShell(messages: AppMessages) {
  // One back stack per tab, so leaving a tab and coming back finds it as it was (an anime page included), as in
  // most Android apps. Each is saved across process death; the tab shown is too.
  val stacks = TopLevel.entries.associateWith { rememberNavBackStack(it.route) }
  var current by rememberSaveable { mutableStateOf(TopLevel.Library) }
  val backStack = stacks.getValue(current)
  val snackbar = remember { SnackbarHostState() }
  LaunchedEffect(messages) {
    messages.messages.collect { message ->
      // The newest message replaces the one showing (SnackbarHostState would otherwise queue it).
      snackbar.currentSnackbarData?.dismiss()
      launch {
        val result = snackbar.showSnackbar(message.text, actionLabel = message.actionLabel, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) message.onAction?.invoke()
      }
    }
  }

  val listDetail = rememberAnimeListDetailStrategy()
  // Each tab's entries, decorated on their own (saved state and view models per stack), and kept composed-in
  // bookkeeping even while another tab shows, so a tab's pages keep their state until popped off its own stack.
  val entriesByTab =
    TopLevel.entries.associateWith { tab ->
      val stack = stacks.getValue(tab)
      rememberDecoratedNavEntries(
        stack,
        listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        tabEntryProvider(tab, stack),
      )
    }

  // Back at a tab's first screen goes to My Anime (the start tab) rather than out of the app; from My Anime it
  // leaves as usual. Within a tab, NavDisplay pops its own stack.
  BackHandler(enabled = current != TopLevel.Library && backStack.size == 1) { current = TopLevel.Library }

  NavigationSuiteScaffold(
    navigationSuiteItems = {
      TopLevel.entries.forEach { tab ->
        val selected = current == tab
        item(
          selected = selected,
          onClick = {
            if (selected) {
              // Re-selecting a tab pops back to its root.
              while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            } else {
              current = tab
            }
          },
          icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
          label = { Text(tab.label) },
        )
      }
    },
  ) {
    Box(Modifier.fillMaxSize()) {
      NavDisplay(
        entries = entriesByTab.getValue(current),
        onBack = { backStack.removeLastOrNull() },
        // Wide windows: My Anime / Discover with their details side by side (see ui/adaptive). Elsewhere it
        // yields no scene and NavDisplay falls back to one entry at a time.
        sceneStrategies = listOf(listDetail),
      )
      SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
  }
}

/**
 * The screens of one tab's back stack. Content keys carry the tab, so the same anime open under two tabs gets two
 * independent pages (state, view model), each popped with its own stack.
 */
@Composable
private fun tabEntryProvider(
  tab: TopLevel,
  backStack: NavBackStack<NavKey>,
): (NavKey) -> NavEntry<NavKey> {
  // From a list. On a wide window the list stays on screen beside the details, so picking another anime replaces
  // the details shown (back then returns to the list) instead of stacking every pick. On a phone the list is only
  // visible with nothing on top of it, so this is a plain push.
  val openFromList: (Int) -> Unit = { id ->
    val route = DetailsRoute(id)
    if (backStack.lastOrNull() != route) {
      while (backStack.lastOrNull() is DetailsRoute) backStack.removeAt(backStack.lastIndex)
      backStack.add(route)
    }
  }
  // From details (Seasons, carousels): pushed on any width, so back returns to the details it was opened from.
  val openFromDetails: (Int) -> Unit = { backStack.add(DetailsRoute(it)) }
  val goBack: () -> Unit = { backStack.removeLastOrNull() }
  val provider =
    entryProvider<NavKey> {
      entry<LibraryRoute>(metadata = listPaneMetadata(LibraryRoute)) { LibraryScreen(onOpenAnime = openFromList) }
      entry<DiscoverRoute>(metadata = listPaneMetadata(DiscoverRoute)) { DiscoverScreen(onOpenAnime = openFromList) }
      entry<ProfileRoute> { ProfileScreen() }
      entry<SettingsRoute> { SettingsScreen(onOpenMaterialYou = { backStack.add(MaterialYouRoute) }) }
      entry<MaterialYouRoute> { MaterialYouScreen(onBack = goBack) }
      // Details join the scene of the tab they were opened from. Under a tab without a list (none of these
      // opens details) they stay full-window.
      entry<DetailsRoute>(
        metadata =
          when (tab.route) {
            LibraryRoute, DiscoverRoute -> detailPaneMetadata(tab.route)
            else -> emptyMap()
          },
      ) { key ->
        DetailsScreen(
          animeId = key.animeId,
          // Beside the list the arrow would only pop to the previous details or the placeholder, which
          // system back does too; it reads as "leave", so it's hidden.
          onBack = if (isShownBesideList()) null else goBack,
          onOpenAnime = openFromDetails,
        )
      }
    }
  return { key ->
    val base = provider(key)
    NavEntry(key, contentKey = "${tab.name}/${base.contentKey}", metadata = base.metadata) { base.Content() }
  }
}
