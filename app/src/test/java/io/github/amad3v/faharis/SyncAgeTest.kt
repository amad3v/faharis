package io.github.amad3v.faharis

import io.github.amad3v.faharis.model.SyncAge
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncAgeTest {
  private val now = 1_000_000_000_000L

  private fun ago(minutes: Long) = SyncAge.describe(now - minutes * 60_000, now)

  @Test
  fun `minutes, hours, then days`() {
    assertEquals("just now", ago(0))
    assertEquals("5 min ago", ago(5))
    assertEquals("59 min ago", ago(59))
    assertEquals("1 h ago", ago(60))
    assertEquals("23 h ago", ago(24 * 60 - 1))
    assertEquals("yesterday", ago(24 * 60))
    assertEquals("3 days ago", ago(3 * 24 * 60))
  }

  @Test
  fun `a clock that went backwards reads as just now`() {
    assertEquals("just now", SyncAge.describe(now + 60_000, now))
  }
}
