package io.github.amad3v.faharis.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * MAL's rewatch fields for a completed show, as in the edit sheets: a "Rewatching" switch and the number of times
 * rewatched. The switch row is one toggle target, so the label can be tapped too.
 */
@Composable
fun RewatchSettings(
  rewatching: Boolean,
  onRewatching: (Boolean) -> Unit,
  timesRewatched: Int,
  onTimesRewatched: (Int) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      Modifier.fillMaxWidth().toggleable(value = rewatching, role = Role.Switch, onValueChange = onRewatching),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f)) {
        Text("Rewatching", style = MaterialTheme.typography.labelLarge)
        Text(
          if (rewatching) "Episodes count this time through" else "Start again from episode 0",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = rewatching, onCheckedChange = null)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text("Times rewatched", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
      FilledTonalIconButton(onClick = { onTimesRewatched(timesRewatched - 1) }, enabled = timesRewatched > 0) {
        Icon(Icons.Rounded.Remove, "One fewer rewatch")
      }
      Text(timesRewatched.toString(), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
      FilledTonalIconButton(onClick = { onTimesRewatched(timesRewatched + 1) }) {
        Icon(Icons.Rounded.Add, "One more rewatch")
      }
    }
  }
}
