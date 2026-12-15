package io.github.amad3v.faharis.data.auth

import io.github.amad3v.faharis.data.remote.MalJson
import io.github.amad3v.faharis.data.remote.TokenResponseDto
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.SecureRandom

/**
 * The token endpoint answered with an error status (as opposed to a network failure).
 */
class OAuthException(
  val code: Int,
  body: String,
) : IOException("token endpoint HTTP $code: ${body.take(200)}")

/**
 * MAL's OAuth2 Authorization Code flow with PKCE. MAL only accepts the `plain` challenge method, so the challenge
 * is the verifier itself. App type "other"/"android": no client secret.
 */
class MalOAuth(
  private val client: OkHttpClient,
  private val clientId: String,
  private val redirectUri: String,
  private val baseUrl: HttpUrl = "https://myanimelist.net/v1/oauth2/".toHttpUrl(),
  private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
  fun authorizeUrl(
    verifier: String,
    state: String,
  ): HttpUrl =
    baseUrl
      .newBuilder()
      .addPathSegment("authorize")
      .addQueryParameter("response_type", "code")
      .addQueryParameter("client_id", clientId)
      .addQueryParameter("code_challenge", verifier)
      .addQueryParameter("code_challenge_method", "plain")
      .addQueryParameter("state", state)
      .addQueryParameter("redirect_uri", redirectUri)
      .build()

  /**
   * Blocking: call off the main thread.
   */
  fun exchangeCode(
    code: String,
    verifier: String,
  ): Tokens =
    token(
      "grant_type" to "authorization_code",
      "code" to code,
      "code_verifier" to verifier,
      "redirect_uri" to redirectUri,
    )

  /**
   * Blocking: call off the main thread.
   */
  fun refresh(refreshToken: String): Tokens = token("grant_type" to "refresh_token", "refresh_token" to refreshToken)

  private fun token(vararg params: Pair<String, String>): Tokens {
    val form = FormBody.Builder().add("client_id", clientId)
    params.forEach { (k, v) -> form.add(k, v) }
    val request =
      Request
        .Builder()
        .url(baseUrl.resolve("token")!!)
        .post(form.build())
        .build()
    client.newCall(request).execute().use { response ->
      val body = response.body.string()
      if (!response.isSuccessful) throw OAuthException(response.code, body)
      return Tokens.from(MalJson.decodeFromString(TokenResponseDto.serializer(), body), clock())
    }
  }

  companion object {
    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private val random = SecureRandom()

    /**
     * RFC 7636 verifier: 128 characters from the unreserved set (the maximum length allowed).
     */
    fun newVerifier(): String = randomString(128)

    fun newState(): String = randomString(32)

    private fun randomString(length: Int) = buildString(length) { repeat(length) { append(UNRESERVED[random.nextInt(UNRESERVED.length)]) } }
  }
}
