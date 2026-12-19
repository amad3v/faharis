package io.github.amad3v.faharis.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.scoreName

/**
 * Every status side by side in one row that scrolls sideways, like Discover's feeds: one tap to pick, where a
 * dropdown takes two. The row runs out to the sheet's edges ([edge] being the sheet's side padding) so chips slide
 * off the edge rather than stopping short of it, which shows there is more to scroll to.
 */
@Composable
fun StatusChips(
  selected: WatchStatus,
  edge: Dp = 24.dp,
  onPick: (WatchStatus) -> Unit,
) {
  val statuses = WatchStatus.entries
  // Starts with the chosen chip in view (one chip before it showing), wherever it is in the row.
  val state = rememberLazyListState(initialFirstVisibleItemIndex = (statuses.indexOf(selected) - 1).coerceAtLeast(0))
  LazyRow(
    state = state,
    modifier = Modifier.bleed(edge),
    contentPadding = PaddingValues(horizontal = edge),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(statuses) { status -> SelectChip(status.label, selected = status == selected) { onPick(status) } }
  }
}

/**
 * The score as ten stars in two rows of five, 1 to 5 above 6 to 10: picking one fills it and every star before
 * it. Each star keeps its size and place, so a pick moves nothing. The line above names the score as MAL does
 * ("8 Very good"); tapping the score's own star again, or "Clear", leaves the show unscored.
 */
@Composable
fun ScorePicker(
  score: Int,
  onPick: (Int) -> Unit,
) {
  Column {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(
        "Your score · " + (scoreName(score)?.let { "$score $it" } ?: "No score"),
        Modifier.weight(1f),
        style = MaterialTheme.typography.labelLarge,
      )
      TextButton(onClick = { onPick(0) }, enabled = score > 0) { Text("Clear") }
    }
    Column(Modifier.selectableGroup()) {
      for (first in listOf(1, 6)) {
        Row(Modifier.fillMaxWidth()) {
          for (value in first until first + 5) {
            ScoreStar(value, score, Modifier.weight(1f)) { onPick(if (value == score) 0 else value) }
          }
        }
      }
    }
  }
}

@Composable
private fun ScoreStar(
  value: Int,
  score: Int,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  // Every star wears the accent; filled or outlined is what tells the score.
  val filled = value <= score
  Column(
    modifier
      .clip(MaterialTheme.shapes.medium)
      .selectable(selected = value == score, role = Role.RadioButton, onClick = onClick)
      .semantics { contentDescription = "$value, ${scoreName(value)}" }
      .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
      null,
      Modifier.size(32.dp),
      tint = MaterialTheme.colorScheme.primary,
    )
    Text(
      value.toString(),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * A filter chip with a tick when chosen, so the choice doesn't rest on colour alone.
 */
@Composable
fun SelectChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    leadingIcon =
      if (selected) {
        { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
      } else {
        null
      },
  )
}

/**
 * Widens the element by [horizontal] on both sides, over its parent's padding, while taking up the same room.
 */
private fun Modifier.bleed(horizontal: Dp): Modifier =
  layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) return@layout measurable.measure(constraints).let { layout(it.width, it.height) { it.place(0, 0) } }
    val extra = horizontal.roundToPx()
    val placeable =
      measurable.measure(
        constraints.copy(
          minWidth = constraints.maxWidth + 2 * extra,
          maxWidth =
            constraints.maxWidth + 2 * extra,
        ),
      )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
  }
