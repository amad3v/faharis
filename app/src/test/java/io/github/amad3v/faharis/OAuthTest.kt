package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.auth.InMemoryTokenStore
import io.github.amad3v.faharis.data.auth.MalOAuth
import io.github.amad3v.faharis.data.auth.OAuthException
import io.github.amad3v.faharis.data.auth.Tokens
import io.github.amad3v.faharis.data.remote.MalAuthInterceptor
import io.github.amad3v.faharis.data.remote.TokenRefreshAuthenticator
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OAuthTest {
  private val server = MockWebServer()
  private lateinit var oauth: MalOAuth
  private val client = OkHttpClient()

  private val tokenJson =
    """{"token_type":"Bearer","expires_in":2678400,"access_token":"new-access","refresh_token":"new-refresh"}"""

  @Before
  fun setUp() {
    server.start()
    oauth = MalOAuth(client, "CLIENT", "faharis://oauth", server.url("/v1/oauth2/"), clock = { 1_000 })
  }

  @After fun tearDown() = server.close()

  private fun RecordedRequest.form(): Map<String, String> =
    body!!.utf8().split('&').associate { kv ->
      val (k, v) = kv.split('=', limit = 2)
      java.net.URLDecoder.decode(k, "UTF-8") to java.net.URLDecoder.decode(v, "UTF-8")
    }

  private fun json(
    code: Int,
    body: String,
  ) = MockResponse
    .Builder()
    .code(code)
    .body(body)
    .build()

  @Test
  fun `authorize URL uses plain PKCE with the verifier as challenge`() {
    val verifier = MalOAuth.newVerifier()
    val url = oauth.authorizeUrl(verifier, "STATE")
    assertEquals("/v1/oauth2/authorize", url.encodedPath)
    assertEquals("code", url.queryParameter("response_type"))
    assertEquals("CLIENT", url.queryParameter("client_id"))
    assertEquals("plain", url.queryParameter("code_challenge_method"))
    assertEquals(verifier, url.queryParameter("code_challenge"))
    assertEquals("STATE", url.queryParameter("state"))
    assertEquals("faharis://oauth", url.queryParameter("redirect_uri"))
  }

  @Test
  fun `verifiers are 128 unreserved characters and differ`() {
    val a = MalOAuth.newVerifier()
    assertEquals(128, a.length)
    assertTrue(a.all { it.isLetterOrDigit() || it in "-._~" })
    assertFalse(a == MalOAuth.newVerifier())
  }

  @Test
  fun `code exchange posts the verifier and no client secret`() {
    server.enqueue(json(200, tokenJson))
    val tokens = oauth.exchangeCode("CODE", "VERIFIER")
    assertEquals(Tokens("new-access", "new-refresh", 1_000 + 2_678_400), tokens)

    val form = server.takeRequest().form()
    assertEquals(
      mapOf(
        "client_id" to "CLIENT",
        "grant_type" to "authorization_code",
        "code" to "CODE",
        "code_verifier" to "VERIFIER",
        "redirect_uri" to "faharis://oauth",
      ),
      form,
    )
  }

  @Test
  fun `token endpoint errors surface their status`() {
    server.enqueue(json(400, """{"error":"invalid_grant"}"""))
    val e = assertThrows(OAuthException::class.java) { oauth.refresh("old") }
    assertEquals(400, e.code)
  }

  private fun apiClient(store: InMemoryTokenStore) =
    client
      .newBuilder()
      .addInterceptor(MalAuthInterceptor(store, "CLIENT"))
      .authenticator(TokenRefreshAuthenticator(store, oauth))
      .build()

  private fun get(c: OkHttpClient) = c.newCall(Request.Builder().url(server.url("/v2/users/@me")).build()).execute()

  @Test
  fun `signed out requests carry the client id only`() {
    server.enqueue(json(200, "{}"))
    get(apiClient(InMemoryTokenStore())).close()
    val req = server.takeRequest()
    assertEquals("CLIENT", req.headers["X-MAL-CLIENT-ID"])
    assertNull(req.headers["Authorization"])
  }

  @Test
  fun `a 401 refreshes the token once and retries`() {
    val store = InMemoryTokenStore(Tokens("old-access", "old-refresh", 0))
    server.enqueue(json(401, """{"error":"invalid_token"}"""))
    server.enqueue(json(200, tokenJson))
    server.enqueue(json(200, """{"id":1,"name":"amad3v"}"""))

    get(apiClient(store)).use { assertEquals(200, it.code) }

    assertEquals("Bearer old-access", server.takeRequest().headers["Authorization"])
    val refresh = server.takeRequest()
    assertEquals("/v1/oauth2/token", refresh.url.encodedPath)
    assertEquals("old-refresh", refresh.form()["refresh_token"])
    assertEquals("Bearer new-access", server.takeRequest().headers["Authorization"])
    assertEquals("new-access", store.current()?.accessToken)
  }

  @Test
  fun `a rejected refresh token signs the user out`() {
    val store = InMemoryTokenStore(Tokens("old-access", "old-refresh", 0))
    server.enqueue(json(401, """{"error":"invalid_token"}"""))
    server.enqueue(json(400, """{"error":"invalid_grant"}"""))

    get(apiClient(store)).use { assertEquals(401, it.code) }
    assertNull(store.current())
  }
}
