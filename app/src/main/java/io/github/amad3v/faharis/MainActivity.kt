package io.github.amad3v.faharis

import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.core.describe
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.data.auth.SignInCancelledException
import io.github.amad3v.faharis.data.auth.TokenStore
import io.github.amad3v.faharis.ui.FaharisRoot
import io.github.amad3v.faharis.ui.theme.FaharisTheme
import io.github.amad3v.faharis.ui.theme.isDark
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp class FaharisApp : Application()

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var auth: AuthRepository

  @Inject lateinit var messages: AppMessages

  @Inject lateinit var settings: SettingsRepository

  @Inject lateinit var tokenStore: TokenStore

  @Inject lateinit var library: LibraryRepository

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    DevTools.importTokens(this, tokenStore)
    // Only a fresh launch carries a new redirect; a recreated activity would replay the old one.
    if (savedInstanceState == null) handleRedirect(intent)
    setContent {
      val mode by settings.themeMode.collectAsStateWithLifecycle()
      val palette by settings.palette.collectAsStateWithLifecycle()
      val materialYou by settings.materialYou.collectAsStateWithLifecycle()
      val background by settings.ownBackground.collectAsStateWithLifecycle()
      val dark = mode.isDark()
      // The bar icons follow the app's theme, not the system's: a forced Light theme on a dark system still
      // needs dark icons.
      LaunchedEffect(dark) {
        enableEdgeToEdge(
          statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
          navigationBarStyle = SystemBarStyle.auto(LIGHT_NAV_SCRIM, DARK_NAV_SCRIM) { dark },
        )
      }
      FaharisTheme(mode, materialYou, palette, background) { FaharisRoot(messages, settings, auth) }
    }
  }

  override fun onStop() {
    super.onStop()
    // Changes still in their undo window go out now: the app may not come back to send them.
    library.flushPending()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleRedirect(intent)
  }

  private companion object {
    // androidx.activity's own defaults for three-button navigation, which needs a scrim to stay readable.
    val LIGHT_NAV_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
    val DARK_NAV_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
  }

  private fun handleRedirect(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme + "://" + uri.host != BuildConfig.MAL_REDIRECT_URI) return
    intent.data = null
    lifecycleScope.launch {
      auth
        .completeLogin(uri)
        .onSuccess { name -> messages.show(if (name != null) "Welcome, $name!" else "Signed in to MyAnimeList") }
        .onFailure {
          messages.show(if (it is SignInCancelledException) "Sign-in cancelled" else "Sign-in failed: ${describe(it)}")
        }
    }
  }
}
