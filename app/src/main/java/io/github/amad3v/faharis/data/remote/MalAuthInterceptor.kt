package io.github.amad3v.faharis.data.remote

import io.github.amad3v.faharis.data.auth.MalOAuth
import io.github.amad3v.faharis.data.auth.OAuthException
import io.github.amad3v.faharis.data.auth.TokenStore
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Signed in: `Authorization: Bearer`. Signed out: `X-MAL-CLIENT-ID`, enough for every public endpoint.
 */
class MalAuthInterceptor(
  private val tokens: TokenStore,
  private val clientId: String,
) : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val access = tokens.current()?.accessToken
    val request =
      chain.request().newBuilder().apply {
        if (access != null) {
          header("Authorization", "Bearer $access")
        } else {
          header("X-MAL-CLIENT-ID", clientId)
        }
      }
    return chain.proceed(request.build())
  }
}

/**
 * On a 401 to a bearer request: refresh the token once and retry. Concurrent 401s share one refresh (the second
 * sees the token already changed). If MAL rejects the refresh token itself, the user is signed out; a network
 * failure leaves the tokens alone.
 */
class TokenRefreshAuthenticator(
  private val tokens: TokenStore,
  private val oauth: MalOAuth,
) : Authenticator {
  override fun authenticate(
    route: Route?,
    response: Response,
  ): Request? {
    val sent = response.request.header("Authorization")?.removePrefix("Bearer ") ?: return null
    if (response.priorResponse != null) return null
    synchronized(this) {
      val current = tokens.current() ?: return null
      val fresh =
        if (current.accessToken != sent) {
          current
        } else {
          try {
            oauth.refresh(current.refreshToken).also(tokens::save)
          } catch (e: OAuthException) {
            if (e.code in 400..401) tokens.clear()
            return null
          } catch (_: Exception) {
            return null
          }
        }
      return response.request
        .newBuilder()
        .header("Authorization", "Bearer ${fresh.accessToken}")
        .build()
    }
  }
}
