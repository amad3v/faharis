package io.github.amad3v.faharis.ui.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.LocalListDetailSceneScope
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.SceneStrategy
import io.github.amad3v.faharis.ui.components.EmptyState

// List-detail layout for wide windows, built on Material 3 adaptive's Navigation 3 scene strategy. A tab root
// (My Anime, Discover) is the list pane and the details entries stacked on it share its scene, so on an expanded
// window (two or more horizontal partitions) they are drawn as one ListDetailPaneScaffold: list on the left, the
// newest details on the right. On compact and medium widths the scaffold would only show one pane, so the strategy
// returns no scene and NavDisplay falls back to its single-pane scene: the phone layout.

/**
 * The scene strategy for the app's NavDisplay.
 *
 * Back pops one entry at a time ([BackNavigationBehavior.PopLatest]), like on a phone: from details opened via
 * Seasons back returns to the previous details, from the first details to the list with the placeholder. The
 * library default (PopUntilScaffoldValueChange) skips entries that don't change which panes are visible, and with
 * the placeholder filling the detail pane no pop in this app does, so it would let the system close the app instead.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun rememberAnimeListDetailStrategy(): SceneStrategy<NavKey> =
  rememberListDetailSceneStrategy(backNavigationBehavior = BackNavigationBehavior.PopLatest)

/**
 * Entry metadata for a tab root shown as the list pane.
 *
 * [tab] is the scene key: each tab gets its own scene, so switching between My Anime and Discover is a scene change
 * that NavDisplay cross-fades, instead of swapping the list inside one scaffold.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun listPaneMetadata(tab: NavKey): Map<String, Any> =
  ListDetailSceneStrategy.listPane(sceneKey = tab, detailPlaceholder = { DetailPlaceholder() })

/**
 * Entry metadata for details shown in the detail pane beside the list of [tab] (the back stack's root).
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun detailPaneMetadata(tab: NavKey): Map<String, Any> = ListDetailSceneStrategy.detailPane(sceneKey = tab)

/**
 * Whether the calling entry is drawn as a pane beside the list, rather than filling the window.
 *
 * The scene provides [LocalListDetailSceneScope] to its panes only; the single-pane fallback doesn't. This follows
 * the window live: rotating a tablet to portrait drops the scene and the details fill the window again.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun isShownBesideList(): Boolean = LocalListDetailSceneScope.current != null

/**
 * Fills the detail pane until an anime is picked from the list beside it.
 */
@Composable
private fun DetailPlaceholder() {
  EmptyState(Icons.Outlined.Movie, "No anime selected", "Select an anime to see its details")
}
