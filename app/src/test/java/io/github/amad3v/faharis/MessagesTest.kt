package io.github.amad3v.faharis

import io.github.amad3v.faharis.core.describe
import io.github.amad3v.faharis.data.auth.OAuthException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class MessagesTest {
  @Test
  fun `a token endpoint rejection is not reported as a network failure`() {
    assertEquals("MAL rejected the login, try again", describe(OAuthException(400, """{"error":"invalid_grant"}""")))
    assertEquals("MAL login error (HTTP 503)", describe(OAuthException(503, "")))
    assertEquals("no connection", describe(IOException("timeout")))
  }
}
