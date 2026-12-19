package io.github.amad3v.faharis.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.episodesLabel
import io.github.amad3v.faharis.ui.components.RewatchSettings
import io.github.amad3v.faharis.ui.components.ScorePicker
import io.github.amad3v.faharis.ui.components.StatusChips
import io.github.amad3v.faharis.ui.shownTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Asks to file a show as completed once its last episode is watched: a score to give it on the way, "Mark completed"
 * or "Not now" (which leaves it where it is, episodes as they are). For a rewatch, "Finish rewatch" counts it.
 */
@Composable
internal fun FinishSheet(
  entry: LibraryEntry,
  onConfirm: (score: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var score by rememberSaveable(entry.animeId) { mutableIntStateOf(LibraryActions.initialScore(entry)) }
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  val rewatch = entry.isRewatching

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    SheetColumn {
      Column {
        Text(
          if (rewatch) "Finished rewatching ${entry.shownTitle}!" else "Finished ${entry.shownTitle}!",
          style = MaterialTheme.typography.titleLarge,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          if (rewatch) {
            "All ${entry.numEpisodes} episodes watched again. Count this rewatch?"
          } else {
            "All ${entry.numEpisodes} episodes watched. Move it to Completed?"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      ScorePicker(score) { score = it }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
        TextButton(onClick = { sheet.hideThen(scope, onDismiss) }) { Text("Not now") }
        Button(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            sheet.hideThen(scope) { onConfirm(score) }
          },
        ) {
          Text(if (rewatch) "Finish rewatch" else "Mark completed")
        }
      }
    }
  }
}

/**
 * Everything a long press on a row offers without leaving the list: move it to another status, score it, set its
 * progress, rewatch it (completed shows), or open its page. Nothing is sent until "Save", and an unchanged sheet
 * sends nothing.
 */
@Composable
internal fun QuickActionsSheet(
  entry: LibraryEntry,
  onApply: (ListEdit) -> Unit,
  onOpenDetails: () -> Unit,
  onDismiss: () -> Unit,
) {
  val initial = LibraryActions.initialEdit(entry)
  var sheetEdit by rememberSheetEdit(entry.animeId, initial)
  val edit = sheetEdit.edit
  val total = entry.numEpisodes
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    SheetColumn {
      Text(
        entry.shownTitle,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Labelled("Status · now ${if (initial.rewatching) "rewatching" else initial.status.label}") {
        StatusChips(edit.status) { sheetEdit = SheetEdit(LibraryActions.withStatus(edit, it, total)) }
      }

      ScorePicker(edit.score) { sheetEdit = sheetEdit.copy(edit = edit.copy(score = it)) }

      Labelled("Episodes watched") {
        Row(verticalAlignment = Alignment.CenterVertically) {
          FilledTonalIconButton(
            onClick = { sheetEdit = LibraryActions.withEpisodes(sheetEdit, edit.episodesWatched - 1, total) },
            enabled = edit.episodesWatched > 0,
          ) {
            Icon(Icons.Rounded.Remove, "One fewer")
          }
          Text(
            "${edit.episodesWatched} / ${episodesLabel(total)}",
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleLarge,
          )
          FilledTonalIconButton(
            onClick = { sheetEdit = LibraryActions.withEpisodes(sheetEdit, edit.episodesWatched + 1, total) },
            enabled = total == 0 || edit.episodesWatched < total,
          ) {
            Icon(Icons.Rounded.Add, "One more")
          }
        }
      }

      if (edit.status == WatchStatus.Completed) {
        RewatchSettings(
          rewatching = edit.rewatching,
          onRewatching = { sheetEdit = SheetEdit(LibraryActions.withRewatching(edit, it, total)) },
          timesRewatched = edit.timesRewatched,
          onTimesRewatched = { sheetEdit = SheetEdit(edit.copy(timesRewatched = it.coerceAtLeast(0))) },
        )
      }

      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { sheet.hideThen(scope, onOpenDetails) }) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text("Open details")
        }
        Spacer(Modifier.weight(1f))
        Button(
          onClick = { sheet.hideThen(scope) { onApply(edit) } },
          enabled = LibraryActions.changes(entry, edit),
        ) {
          Text("Save")
        }
      }
    }
  }
}

/**
 * An edit sheet's values for [key], starting from [initial], kept across rotation and process death.
 */
@Composable
internal fun rememberSheetEdit(
  key: Any?,
  initial: ListEdit,
): MutableState<SheetEdit> = rememberSaveable(key, stateSaver = SheetEditSaver) { mutableStateOf(SheetEdit(initial)) }

private fun ListEdit.toInts() = listOf(status.ordinal, score, episodesWatched, if (rewatching) 1 else 0, timesRewatched)

private fun List<Int>.toListEdit() = ListEdit(WatchStatus.entries[this[0]], this[1], this[2], this[3] == 1, this[4])

private val SheetEditSaver =
  listSaver<SheetEdit, Int>(
    save = { it.edit.toInts() + (it.before?.toInts() ?: emptyList()) },
    restore = { SheetEdit(it.take(5).toListEdit(), it.drop(5).takeIf { rest -> rest.size == 5 }?.toListEdit()) },
  )

@Composable
private fun Labelled(
  label: String,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    content()
  }
}

@Composable
private fun SheetColumn(content: @Composable () -> Unit) {
  Column(
    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    content()
  }
}

/**
 * Slides the sheet away first, then acts, so the change doesn't land under a sheet still on screen.
 */
private fun SheetState.hideThen(
  scope: CoroutineScope,
  action: () -> Unit,
) {
  scope.launch { hide() }.invokeOnCompletion { action() }
}
