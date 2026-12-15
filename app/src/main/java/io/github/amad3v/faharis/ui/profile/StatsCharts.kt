package io.github.amad3v.faharis.ui.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.amad3v.faharis.model.GenreOrder
import io.github.amad3v.faharis.model.ListStats
import java.util.Locale
import kotlin.math.roundToInt

private fun Double.oneDecimal() = String.format(Locale.ROOT, "%.1f", this)

/**
 * How the user scores: one bar per score from 1 to 10, its height the number of entries given it. Tapping a bar
 * names it above the chart (the commonest score to start with); the bars themselves carry no numbers, so the chart
 * stays quiet. One series, so one colour and no legend; TalkBack reads each bar as "Score 8: 132 anime".
 */
@Composable
fun ScoreChart(
  stats: ListStats,
  modifier: Modifier = Modifier,
) {
  val counts = stats.scoreCounts
  val max = counts.maxOrNull()?.takeIf { it > 0 } ?: return
  var selected by rememberSaveable { mutableIntStateOf(stats.commonestScore ?: 10) }
  val scored = stats.scored

  Card(modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      ChartTitle(
        "Your scores",
        listOfNotNull(
          stats.meanScore?.let { "Mean ${String.format(Locale.ROOT, "%.2f", it)}" },
          "$scored scored",
          stats.unscored.takeIf { it > 0 }?.let { "$it unscored" },
        ).joinToString(" · "),
      )
      val n = counts[selected - 1]
      val share = (n * 100.0 / scored).roundToInt()
      Text(
        "Score $selected · $n anime ($share%)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        Modifier.fillMaxWidth().height(140.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        counts.forEachIndexed { i, count ->
          val score = i + 1
          val isSelected = score == selected
          val fraction by animateFloatAsState(count.toFloat() / max, label = "bar")
          // The whole column is the touch target, taller and wider than the bar itself.
          Box(
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .selectable(selected = isSelected, role = Role.Tab, onClick = { selected = score })
              .clearAndSetSemantics { contentDescription = "Score $score: $count anime" },
            contentAlignment = Alignment.BottomCenter,
          ) {
            if (count > 0) {
              Box(
                Modifier
                  .fillMaxWidth()
                  .fillMaxHeight(fraction.coerceAtLeast(0.02f))
                  .background(
                    if (isSelected) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    },
                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                  ),
              )
            }
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..10).forEach { score ->
          Text(
            score.toString(),
            Modifier.weight(1f).clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            color =
              if (score == selected) {
                MaterialTheme.colorScheme.onSurface
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            fontWeight = if (score == selected) FontWeight.Bold else null,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

/**
 * The user's top genres. Most watched: labelled horizontal bars, their length the number of watched entries. Highest
 * rated: a dot per genre on a shared score scale, since a bar from 0 would make 7.8 and 8.3 look the same and a bar
 * from anywhere else would misstate the score. Each row reads as one line ("Action, 212 anime, mean score 7.6") for
 * TalkBack.
 */
@Composable
fun GenreChart(
  stats: ListStats,
  modifier: Modifier = Modifier,
) {
  var order by rememberSaveable { mutableStateOf(GenreOrder.MostWatched) }
  val top = stats.topGenres(order)

  Card(modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      // The dot scale: from 5 (or lower, if a genre is) to 10, in whole points.
      val low = minOf(5.0, top.minOfOrNull { it.meanScore ?: 10.0 }?.let { kotlin.math.floor(it) } ?: 5.0)
      ChartTitle(
        "Top genres",
        when (order) {
          GenreOrder.MostWatched -> "Anime you've watched, by genre"
          GenreOrder.HighestRated -> "Your mean score per genre (3+ scored), on a ${low.toInt()}–10 scale"
        },
      )
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        GenreOrder.entries.forEachIndexed { i, option ->
          SegmentedButton(
            selected = option == order,
            onClick = { order = option },
            shape = SegmentedButtonDefaults.itemShape(i, GenreOrder.entries.size),
            label = { Text(option.label) },
          )
        }
      }
      when {
        stats.genres.isEmpty() ->
          Hint("Genres appear after your list syncs again: pull down on My Anime.")
        top.isEmpty() -> Hint("Score at least 3 anime in a genre to rank it here.")
        else -> {
          val maxCount = top.maxOf { it.count }
          top.forEach { g ->
            val described =
              listOfNotNull(g.name, "${g.count} anime", g.meanScore?.let { "mean score ${it.oneDecimal()}" })
                .joinToString(", ")
            val rowModifier = Modifier.clearAndSetSemantics { contentDescription = described }
            when (order) {
              GenreOrder.MostWatched ->
                GenreRow(g.name, g.count.toString(), rowModifier) { Bar(g.count.toFloat() / maxCount) }
              GenreOrder.HighestRated ->
                GenreRow(g.name, g.meanScore!!.oneDecimal(), rowModifier) {
                  Dot(((g.meanScore - low) / (10 - low)).toFloat())
                }
            }
          }
        }
      }
    }
  }
}

/**
 * A genre's row: its name, its mark ([mark] fills the space between), and its value.
 */
@Composable
private fun GenreRow(
  name: String,
  value: String,
  modifier: Modifier,
  mark: @Composable () -> Unit,
) {
  Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(
      name,
      Modifier.width(112.dp),
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Box(Modifier.weight(1f).height(12.dp), contentAlignment = Alignment.CenterStart) { mark() }
    Spacer(Modifier.width(8.dp))
    Text(value, Modifier.width(36.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
  }
}

/**
 * A bar from the left edge, [fraction] of the way across, its data end rounded.
 */
@Composable
private fun Bar(fraction: Float) {
  val animated by animateFloatAsState(fraction, label = "genre")
  Box(
    Modifier
      .fillMaxWidth(animated.coerceIn(0.02f, 1f))
      .fillMaxHeight()
      .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
  )
}

/**
 * A dot [fraction] of the way along a faint track that spans the scale.
 */
@Composable
private fun Dot(fraction: Float) {
  val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "dot")
  BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
    val dot = 12.dp
    Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant))
    Box(
      Modifier
        .offset { IntOffset(((maxWidth - dot) * animated).roundToPx(), 0) }
        .size(dot)
        .background(MaterialTheme.colorScheme.primary, CircleShape),
    )
  }
}

@Composable
private fun ChartTitle(
  title: String,
  subtitle: String,
) {
  Column {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun Hint(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
