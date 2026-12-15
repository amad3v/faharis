package io.github.amad3v.faharis.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.formatMediaType
import io.github.amad3v.faharis.model.formatScore
import io.github.amad3v.faharis.ui.shownTitle

/**
 * Opens [uri] in a Custom Tab, or in whatever browser there is (Custom Tabs need a browser that supports them; any
 * other opens the page normally). With no browser at all, says so instead of crashing.
 */
fun Context.openCustomTab(uri: Uri) {
  try {
    CustomTabsIntent
      .Builder()
      .setShowTitle(true)
      .build()
      .launchUrl(this, uri)
  } catch (_: ActivityNotFoundException) {
    Toast.makeText(this, "No web browser installed to open this", Toast.LENGTH_LONG).show()
  }
}

/**
 * A cover at MAL's 225:318 poster ratio. While it loads a soft sheen moves across the space it will fill; without a
 * picture, or if it fails, the space stays a plain tone.
 */
@Composable
fun Cover(
  url: String?,
  modifier: Modifier = Modifier,
  corner: Int = 12,
) {
  var loading by remember(url) { mutableStateOf(url != null) }
  AsyncImage(
    model = url,
    contentDescription = null,
    contentScale = ContentScale.Crop,
    onSuccess = { loading = false },
    onError = { loading = false },
    modifier =
      modifier
        .aspectRatio(225f / 318f)
        .clip(RoundedCornerShape(corner.dp))
        .then(if (loading) Modifier.shimmer() else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)),
  )
}

/**
 * A loading placeholder: the container tone with a lighter band sweeping across it. Only the drawing is redone each
 * frame, not the composition. [dark] is for black backgrounds (the picture viewer), whatever the theme.
 */
fun Modifier.shimmer(dark: Boolean = false): Modifier =
  composed {
    val base = if (dark) Color(0xFF262626) else MaterialTheme.colorScheme.surfaceContainerHighest
    val highlight = if (dark) Color(0xFF3A3A3A) else lerp(base, MaterialTheme.colorScheme.surface, 0.7f)
    val progress =
      rememberInfiniteTransition(label = "shimmer")
        .animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
          label = "shimmer",
        )
    drawBehind {
      val band = maxOf(size.width, size.height) * 0.6f
      val x = -band + (size.width + 2 * band) * progress.value
      drawRect(
        Brush.linearGradient(
          listOf(base, highlight, base),
          start = Offset(x - band, 0f),
          end = Offset(x + band, size.height),
        ),
      )
    }
  }

@Composable
fun ScoreBadge(
  score: Double?,
  modifier: Modifier = Modifier,
) {
  val text = formatScore(score) ?: return
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
  ) {
    Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Rounded.Star, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
      Spacer(Modifier.size(2.dp))
      Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
  }
}

/**
 * Poster card for grids and carousels: cover, score, list or rank badge, two-line title. [onLongClick], when given,
 * runs on a long press (with a haptic tick) and is announced to accessibility services as [onLongClickLabel].
 */
@Composable
fun AnimeCardItem(
  card: AnimeCard,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
  onLongClickLabel: String? = null,
) {
  val haptic = LocalHapticFeedback.current
  Column(
    modifier
      .clip(RoundedCornerShape(12.dp))
      .combinedClickable(
        onLongClickLabel = onLongClickLabel,
        onLongClick =
          onLongClick?.let { action ->
            {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              action()
            }
          },
        // Performed above instead, so it only happens when a long press does something.
        hapticFeedbackEnabled = false,
        onClick = onClick,
      ).padding(4.dp),
  ) {
    Box {
      Cover(card.pictureUrl, Modifier.fillMaxWidth())
      ScoreBadge(card.mean, Modifier.align(Alignment.TopEnd).padding(6.dp))
      // The list status wins over the rank: whether it is already on the list is what decides a tap, and the
      // rank shows in the order of the feed anyway. Carousels have no ranks, so they are unaffected.
      val tag = card.myStatus?.label ?: card.rank?.let { "#$it" }
      if (tag != null) {
        Surface(
          modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
          shape = RoundedCornerShape(8.dp),
          color =
            if (card.myStatus != null) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.tertiaryContainer
            },
        ) {
          Text(
            tag,
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color =
              if (card.myStatus != null) {
                MaterialTheme.colorScheme.onPrimary
              } else {
                MaterialTheme.colorScheme.onTertiaryContainer
              },
          )
        }
      }
    }
    Text(
      card.shownTitle,
      Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
      style = MaterialTheme.typography.titleSmall,
      maxLines = 2,
      minLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    val meta = listOfNotNull(formatMediaType(card.mediaType), card.numEpisodes.takeIf { it > 0 }?.let { "$it eps" })
    Text(
      meta.joinToString(" · "),
      Modifier.padding(horizontal = 2.dp),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

/**
 * Centered icon + title + text + optional action, for empty, signed-out and error states.
 */
@Composable
fun EmptyState(
  icon: ImageVector,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  action: String? = null,
  onAction: () -> Unit = {},
) {
  Column(
    modifier.fillMaxSize().padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(
      body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (action != null) {
      Spacer(Modifier.height(24.dp))
      Button(onClick = onAction) { Text(action) }
    }
  }
}
