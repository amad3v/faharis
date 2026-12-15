package io.github.amad3v.faharis.ui.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.formatMediaType
import io.github.amad3v.faharis.ui.components.Cover
import io.github.amad3v.faharis.ui.shownTitle
import kotlinx.coroutines.launch

/**
 * Statuses offered for an anime not on the list yet: planning to watch it is by far the common case, so it leads.
 */
internal val ADD_ORDER: List<WatchStatus> =
  listOf(WatchStatus.PlanToWatch) + (WatchStatus.entries - WatchStatus.PlanToWatch)

/**
 * The local list as id -> status; rows with a status this app doesn't know are left out rather than guessed.
 */
internal fun statusesById(entries: List<LibraryEntry>): Map<Int, WatchStatus> =
  entries.mapNotNull { e -> WatchStatus.fromApi(e.status)?.let { e.animeId to it } }.toMap()

/**
 * The cards with their list badge taken from the local list, which changes the moment the user adds or moves
 * something; MAL's `my_list_status` is only what was true when the page loaded. Cards not on the local list keep
 * MAL's status (the local copy may not be synced yet). Unchanged cards are returned as they are, so the grid can
 * skip them.
 */
internal fun List<AnimeCard>.withListStatuses(local: Map<Int, WatchStatus>): List<AnimeCard> =
  if (local.isEmpty()) {
    this
  } else {
    map { card ->
      val status = local[card.id]
      if (status == null || status == card.myStatus) card else card.copy(myStatus = status)
    }
  }

/**
 * Cards as Discover shows them: badges from the local list, and without listed anime when [hideListed].
 */
internal fun present(
  cards: List<AnimeCard>,
  local: Map<Int, WatchStatus>,
  hideListed: Boolean,
): List<AnimeCard> {
  val shown = cards.withListStatuses(local)
  return if (hideListed) shown.filter { it.myStatus == null } else shown
}

/**
 * The snackbar after a quick add: "Added to Plan to watch", or "Moved to Watching" for an anime already listed.
 */
internal fun quickAddMessage(
  wasOnList: Boolean,
  status: WatchStatus,
): String = if (wasOnList) "Moved to ${status.label}" else "Added to ${status.label}"

private val WatchStatus.icon: ImageVector
  get() =
    when (this) {
      WatchStatus.Watching -> Icons.Rounded.PlayArrow
      WatchStatus.Completed -> Icons.Rounded.CheckCircle
      WatchStatus.OnHold -> Icons.Rounded.Pause
      WatchStatus.Dropped -> Icons.Rounded.Close
      WatchStatus.PlanToWatch -> Icons.Rounded.BookmarkAdd
    }

/**
 * Long-press sheet on a Discover card: puts the anime on the list, or moves it to another status, without opening
 * its page. [card] carries the live status (see [withListStatuses]); [onPick] is not called for the current one.
 */
@Composable
internal fun QuickAddSheet(
  card: AnimeCard,
  onDismiss: () -> Unit,
  onPick: (WatchStatus) -> Unit,
  onOpenDetails: () -> Unit,
) {
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val current = card.myStatus

  // Slides the sheet away instead of letting it vanish, as EditSheet's Cancel does.
  fun close(then: () -> Unit = {}) {
    scope.launch { sheet.hide() }.invokeOnCompletion {
      onDismiss()
      then()
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    Column(Modifier.padding(bottom = 16.dp)) {
      Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Cover(card.pictureUrl, Modifier.width(64.dp), corner = 8)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            card.shownTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
          val episodes = card.numEpisodes.takeIf { it > 0 }?.let { "$it eps" }
          val meta = listOfNotNull(formatMediaType(card.mediaType), episodes)
          if (meta.isNotEmpty()) {
            Text(
              meta.joinToString(" · "),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (current != null) {
            Text(
              "On your list: ${current.label}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
      Spacer(Modifier.height(16.dp))
      Text(
        if (current == null) "Add to your list" else "Move to",
        Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      // Moves follow the app's status order (My Anime's tabs); adds lead with Plan to watch.
      val options = if (current == null) ADD_ORDER else WatchStatus.entries
      options.forEach { status ->
        val isCurrent = status == current
        ListItem(
          headlineContent = { Text(status.label) },
          leadingContent = { Icon(status.icon, null) },
          trailingContent = if (isCurrent) ({ Icon(Icons.Rounded.Check, "Current status") }) else null,
          colors =
            ListItemDefaults.colors(
              containerColor = Color.Transparent,
              headlineColor = with(MaterialTheme.colorScheme) { if (isCurrent) primary else onSurface },
            ),
          // The change starts at once (the badge moves while the sheet slides away).
          modifier =
            Modifier
              .clickable(enabled = !isCurrent) {
                onPick(status)
                close()
              }.padding(horizontal = 8.dp),
        )
      }
      if (current != null) {
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        ListItem(
          headlineContent = { Text("Open details") },
          leadingContent = { Icon(Icons.Rounded.Info, null) },
          colors = ListItemDefaults.colors(containerColor = Color.Transparent),
          modifier = Modifier.clickable { close(then = onOpenDetails) }.padding(horizontal = 8.dp),
        )
      }
    }
  }
}
