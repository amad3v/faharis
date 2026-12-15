package io.github.amad3v.faharis.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.ui.components.shimmer

/**
 * The cover, then MAL's other pictures of the show, largest size available, without repeats.
 */
fun AnimeDto.pictureUrls(): List<String> = (listOfNotNull(mainPicture) + pictures).mapNotNull { it.large ?: it.medium }.distinct()

/**
 * The show's pictures full screen on black: swipe between them, pinch or double-tap to zoom, drag to look around
 * a zoomed one. Back or the close button leaves.
 */
@Composable
fun PictureViewer(
  urls: List<String>,
  start: Int,
  title: String,
  onDismiss: () -> Unit,
) {
  if (urls.isEmpty()) return
  val pager = rememberPagerState(initialPage = start.coerceIn(0, urls.lastIndex)) { urls.size }
  // Whether the picture on screen is zoomed in: then a drag moves the picture instead of turning the page.
  var zoomed by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
      HorizontalPager(state = pager, userScrollEnabled = !zoomed, modifier = Modifier.fillMaxSize()) { page ->
        ZoomableImage(
          url = urls[page],
          description = "$title, picture ${page + 1} of ${urls.size}",
          onZoomChange = { if (page == pager.currentPage) zoomed = it },
          resetKey = pager.currentPage,
        )
      }
      Row(
        Modifier
          .fillMaxWidth()
          .align(Alignment.TopCenter)
          // A fade from black keeps the title readable over a zoomed picture.
          .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
          .safeDrawingPadding()
          .padding(4.dp)
          .padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onDismiss,
          colors =
            IconButtonDefaults.iconButtonColors(
              containerColor = Color.Black.copy(alpha = 0.5f),
              contentColor = Color.White,
            ),
        ) {
          Icon(Icons.Rounded.Close, "Close")
        }
        Text(
          title,
          Modifier.weight(1f).padding(horizontal = 8.dp),
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (urls.size > 1) {
          Text(
            "${pager.currentPage + 1} / ${urls.size}",
            Modifier.padding(end = 12.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/**
 * One picture, fitted to the screen. Two fingers zoom around their centre; once zoomed, one finger pans within the
 * picture's edges. At 1x single-finger drags are left alone so the pager can turn the page. Zoom resets when the
 * page changes ([resetKey]).
 */
@Composable
private fun ZoomableImage(
  url: String,
  description: String,
  onZoomChange: (Boolean) -> Unit,
  resetKey: Any,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var size by remember { mutableStateOf(IntSize.Zero) }
  var loading by remember(url) { mutableStateOf(true) }

  fun clamp(
    value: Offset,
    s: Float,
  ): Offset {
    val maxX = size.width * (s - 1) / 2
    val maxY = size.height * (s - 1) / 2
    return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
  }

  fun set(
    s: Float,
    o: Offset,
  ) {
    scale = s.coerceIn(1f, MAX_ZOOM)
    offset = clamp(o, scale)
    onZoomChange(scale > 1f)
  }

  LaunchedEffect(resetKey) { set(1f, Offset.Zero) }

  Box(
    Modifier
      .fillMaxSize()
      .onSizeChanged { size = it }
      .pointerInput(Unit) {
        detectTapGestures(
          onDoubleTap = { tap ->
            if (scale > 1f) {
              set(1f, Offset.Zero)
            } else {
              // Zoom in on the tapped spot: move it towards the centre by the zoom factor.
              val centre = Offset(size.width / 2f, size.height / 2f)
              set(DOUBLE_TAP_ZOOM, (centre - tap) * (DOUBLE_TAP_ZOOM - 1))
            }
          },
        )
      }.pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          while (true) {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            // The last finger lifted: there is no centre to zoom around any more (it would be NaN).
            if (fingers == 0) break
            val centroid = event.calculateCentroid()
            if ((fingers >= 2 || scale > 1f) && centroid.isSpecified) {
              val zoom = event.calculateZoom()
              val pan = event.calculatePan()
              val newScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
              // Keep the point under the fingers where it is while zooming.
              val centre = Offset(size.width / 2f, size.height / 2f)
              val anchor = centroid - centre
              val factor = newScale / scale
              set(newScale, (offset - anchor) * factor + anchor + pan)
              event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    if (loading) {
      // A poster-shaped sheen where the picture will appear (most of MAL's pictures are posters).
      Box(
        Modifier
          .fillMaxWidth(0.7f)
          .aspectRatio(225f / 318f)
          .clip(RoundedCornerShape(12.dp))
          .shimmer(dark = true),
      )
    }
    AsyncImage(
      model = url,
      contentDescription = description,
      contentScale = ContentScale.Fit,
      onSuccess = { loading = false },
      onError = { loading = false },
      modifier =
        Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
          },
    )
  }
}
