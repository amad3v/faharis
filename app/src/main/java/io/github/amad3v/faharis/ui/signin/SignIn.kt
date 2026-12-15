package io.github.amad3v.faharis.ui.signin

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.amad3v.faharis.ui.theme.isDark
import kotlinx.coroutines.launch

/**
 * The way into sign-in from any screen: [content] gets a `start` action that first explains what happens (an
 * in-app sheet), then opens MyAnimeList's consent page in a Custom Tab shown as a sheet over the app.
 */
@Composable
fun SignInEntry(
  beginLogin: () -> Uri,
  content: @Composable (start: () -> Unit) -> Unit,
) {
  var explaining by rememberSaveable { mutableStateOf(false) }
  val context = LocalContext.current
  val colors = MaterialTheme.colorScheme
  val dark = colors.isDark
  // Partial Custom Tabs need a launch "for result"; closing the tab without signing in just returns here.
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

  content { explaining = true }

  if (explaining) {
    SignInExplainer(
      onContinue = {
        explaining = false
        try {
          launcher.launch(signInTabIntent(context, beginLogin(), colors, dark))
        } catch (_: ActivityNotFoundException) {
          Toast.makeText(context, "Signing in needs a web browser, and none is installed", Toast.LENGTH_LONG).show()
        }
      },
      onDismiss = { explaining = false },
    )
  }
}

/**
 * MAL's page in a Custom Tab that opens as a tall sheet over the app (Chrome 107+; other browsers fall back to a
 * full-screen tab), coloured like the app, without the share, bookmark and download actions a login page doesn't
 * need.
 */
private fun signInTabIntent(
  context: Context,
  uri: Uri,
  colors: ColorScheme,
  dark: Boolean,
): Intent {
  val heightPx = (context.resources.displayMetrics.heightPixels * 0.9f).toInt()
  val toolbar =
    CustomTabColorSchemeParams
      .Builder()
      .setToolbarColor(colors.surfaceContainer.toArgb())
      .setNavigationBarColor(colors.surfaceContainer.toArgb())
      .build()
  return CustomTabsIntent
    .Builder()
    .setInitialActivityHeightPx(heightPx, CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE)
    .setToolbarCornerRadiusDp(16)
    .setDefaultColorSchemeParams(toolbar)
    .setColorScheme(if (dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT)
    .setShowTitle(true)
    .setUrlBarHidingEnabled(false)
    .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
    .setBookmarksButtonEnabled(false)
    .setDownloadButtonEnabled(false)
    .build()
    .intent
    .setData(uri)
}

@Composable
private fun SignInExplainer(
  onContinue: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    Column(
      Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text("Sign in with MyAnimeList", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
      Point(Icons.Rounded.Public, "You'll sign in on MyAnimeList's own website, in a secure browser window that opens over the app.")
      Point(Icons.Rounded.Lock, "Faharis never sees your password: you type it on MyAnimeList, not here.")
      Point(Icons.Rounded.Key, "MyAnimeList then gives Faharis a key to your profile and your lists, so it can show and update them.")
      Point(Icons.AutoMirrored.Rounded.Logout, "Signing out in Faharis deletes that key from this device.")
      Spacer(Modifier.height(4.dp))
      Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Continue to MyAnimeList") }
      TextButton(
        onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Not now")
      }
    }
  }
}

@Composable
private fun Point(
  icon: ImageVector,
  text: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(16.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium)
  }
}

/**
 * Shown while the code MyAnimeList sent back is swapped for tokens: the app is busy, not frozen.
 */
@Composable
fun SigningInDialog() {
  AlertDialog(
    onDismissRequest = {},
    confirmButton = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    title = { Text("Signing you in…", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
    text = {
      Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Finishing up with MyAnimeList", style = MaterialTheme.typography.bodyMedium)
      }
    },
  )
}
