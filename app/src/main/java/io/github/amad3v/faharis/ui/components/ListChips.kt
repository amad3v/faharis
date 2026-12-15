package io.github.amad3v.faharis.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.amad3v.faharis.model.WatchStatus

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
 * "No score", then 1 to 10, all on screen at once: one tap to score, unlike a dropdown's two.
 */
@Composable
fun ScoreChips(
  score: Int,
  onPick: (Int) -> Unit,
) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    SelectChip("No score", selected = score == 0) { onPick(0) }
    (1..10).forEach { value -> SelectChip(value.toString(), selected = score == value) { onPick(value) } }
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
