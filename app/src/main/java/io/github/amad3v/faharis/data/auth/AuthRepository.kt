package io.github.amad3v.faharis.data.auth

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.remote.MalApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository
  @Inject
  constructor(
    @ApplicationContext context: Context,
    private val tokenStore: TokenStore,
    private val oauth: MalOAuth,
    private val library: LibraryRepository,
    private val api: MalApi,
  ) {
    // The verifier and state must outlive the process: Android may kill the app while the browser is open.
    private val pending = context.getSharedPreferences("oauth_pending", Context.MODE_PRIVATE)

    val isLoggedIn: Flow<Boolean> = tokenStore.tokens.map { it != null }.distinctUntilChanged()

    private val exchanging = MutableStateFlow(false)

    /**
     * True while MAL's code is being swapped for tokens, after the browser hands back to the app.
     */
    val signingIn: StateFlow<Boolean> = exchanging.asStateFlow()

    /**
     * Starts a login: returns the MAL consent page to open in a Custom Tab.
     */
    fun beginLogin(): Uri {
      val verifier = MalOAuth.newVerifier()
      val state = MalOAuth.newState()
      pending.edit(commit = true) {
        putString(KEY_VERIFIER, verifier)
        putString(KEY_STATE, state)
      }
      return oauth.authorizeUrl(verifier, state).toString().toUri()
    }

    /**
     * Handles `faharis://oauth?code=...&state=...`; returns the MAL username when it can be read (it is only for
     * the welcome message, so failing to read it doesn't fail the sign-in).
     */
    suspend fun completeLogin(redirect: Uri): Result<String?> =
      runCatching {
        redirect.getQueryParameter("error")?.let { error ->
          if (error == "access_denied") throw SignInCancelledException()
          throw IllegalStateException(redirect.getQueryParameter("hint") ?: redirect.getQueryParameter("message") ?: error)
        }
        val code = requireNotNull(redirect.getQueryParameter("code")) { "MAL sent no authorization code" }
        val verifier = pending.getString(KEY_VERIFIER, null)
        check(verifier != null && redirect.getQueryParameter("state") == pending.getString(KEY_STATE, null)) {
          "This login link doesn't match the login started here; try again"
        }
        exchanging.value = true
        try {
          val tokens = withContext(Dispatchers.IO) { oauth.exchangeCode(code, verifier) }
          tokenStore.save(tokens)
          pending.edit { clear() }
          runCatching { api.me(fields = "").name }.getOrNull()
        } finally {
          exchanging.value = false
        }
      }

    suspend fun logout() {
      tokenStore.clear()
      library.clearLocal()
    }

    private companion object {
      const val KEY_VERIFIER = "verifier"
      const val KEY_STATE = "state"
    }
  }

/**
 * The user pressed "Deny" on MyAnimeList's consent page.
 */
class SignInCancelledException : Exception("Sign-in cancelled")
