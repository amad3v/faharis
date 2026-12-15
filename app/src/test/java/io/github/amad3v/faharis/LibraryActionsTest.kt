package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.ui.library.LibraryActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryActionsTest {
  private fun entry(
    eps: Int,
    total: Int = 12,
    status: WatchStatus = WatchStatus.Watching,
    score: Int = 0,
  ) = LibraryEntry(
    7,
    "Overgeared",
    null,
    null,
    "tv",
    null,
    total,
    7.5,
    2024,
    "fall",
    status.api,
    score,
    eps,
    false,
    null,
  )

  @Test
  fun `a +1 onto the last episode asks to finish`() {
    assertTrue(LibraryActions.promptsFinish(entry(11), entry(12)))
  }

  @Test
  fun `a +1 short of the end, past an unknown count, or changing nothing does not ask`() {
    assertFalse(LibraryActions.promptsFinish(entry(10), entry(11)))
    // Episode count unknown (still airing with no total): there is no "last" episode to reach.
    assertFalse(LibraryActions.promptsFinish(entry(11, total = 0), entry(12, total = 0)))
    // Already at the end: the capped +1 changed nothing, so it shouldn't ask again.
    assertFalse(LibraryActions.promptsFinish(entry(12), entry(12)))
    // Not watching any more (e.g. moved elsewhere meanwhile).
    assertFalse(LibraryActions.promptsFinish(entry(11), entry(12, status = WatchStatus.OnHold)))
  }

  @Test
  fun `the +1 snackbar names the episode and the show`() {
    assertEquals("Episode 6 · Overgeared", LibraryActions.episodeMessage(6, "Overgeared"))
  }

  @Test
  fun `the finish score is null when kept, the pick otherwise, 0 clearing it`() {
    assertNull(LibraryActions.finishScore(current = 8, picked = 8))
    assertNull(LibraryActions.finishScore(current = 0, picked = 0))
    assertEquals(9, LibraryActions.finishScore(current = 0, picked = 9))
    assertEquals(0, LibraryActions.finishScore(current = 8, picked = 0))
  }

  @Test
  fun `the score picker starts on the current score or no score`() {
    assertEquals(8, LibraryActions.initialScore(entry(3, score = 8)))
    assertEquals(0, LibraryActions.initialScore(entry(3)))
  }

  @Test
  fun `episodes stay within zero and the known count`() {
    assertEquals(0, LibraryActions.clampEpisodes(-1, 12))
    assertEquals(12, LibraryActions.clampEpisodes(13, 12))
    assertEquals(5, LibraryActions.clampEpisodes(5, 12))
    assertEquals(40, LibraryActions.clampEpisodes(40, 0))
    assertEquals(0, LibraryActions.clampEpisodes(-1, 0))
  }

  @Test
  fun `picking Completed fills in every known episode, other statuses keep the count`() {
    val start = ListEdit(WatchStatus.Watching, 0, 5)
    assertEquals(
      ListEdit(WatchStatus.Completed, 0, 12),
      LibraryActions.withStatus(start, WatchStatus.Completed, 12),
    )
    assertEquals(ListEdit(WatchStatus.Completed, 0, 5), LibraryActions.withStatus(start, WatchStatus.Completed, 0))
    assertEquals(ListEdit(WatchStatus.OnHold, 0, 5), LibraryActions.withStatus(start, WatchStatus.OnHold, 12))
  }

  @Test
  fun `an untouched sheet changes nothing, any field does`() {
    val e = entry(5, score = 7)
    val initial = LibraryActions.initialEdit(e)
    assertEquals(ListEdit(WatchStatus.Watching, 7, 5), initial)
    assertFalse(LibraryActions.changes(e, initial))
    assertTrue(LibraryActions.changes(e, initial.copy(status = WatchStatus.Dropped)))
    assertTrue(LibraryActions.changes(e, initial.copy(score = 0)))
    assertTrue(LibraryActions.changes(e, initial.copy(episodesWatched = 6)))
  }

  @Test
  fun `the quick edit confirmation says where it moved, or that it was saved`() {
    val e = entry(5)
    assertEquals(
      "Moved to On hold · Overgeared",
      LibraryActions.editMessage(e, ListEdit(WatchStatus.OnHold, 0, 5), "Overgeared"),
    )
    assertEquals(
      "Saved · Overgeared",
      LibraryActions.editMessage(e, ListEdit(WatchStatus.Watching, 8, 5), "Overgeared"),
    )
  }

  @Test
  fun `a rewatch at its last episode asks to finish too`() {
    val rewatch = entry(11, status = WatchStatus.Completed).copy(isRewatching = true)
    assertTrue(LibraryActions.promptsFinish(rewatch, rewatch.copy(episodesWatched = 12)))
    assertEquals("Rewatch finished · Overgeared", LibraryActions.finishedMessage(rewatch, "Overgeared"))
    assertEquals("Moved to Completed · Overgeared", LibraryActions.finishedMessage(entry(11), "Overgeared"))
  }

  @Test
  fun `starting a rewatch counts from 0 and stopping one puts every episode back`() {
    val done = ListEdit(WatchStatus.Completed, 8, 12, timesRewatched = 1)
    val started = LibraryActions.withRewatching(done, true, 12)
    assertEquals(ListEdit(WatchStatus.Completed, 8, 0, rewatching = true, timesRewatched = 1), started)
    assertEquals(done, LibraryActions.withRewatching(started.copy(episodesWatched = 4), false, 12))
    // Picking another status ends the rewatch; Completed during a rewatch keeps its progress.
    assertFalse(LibraryActions.withStatus(started, WatchStatus.OnHold, 12).rewatching)
    assertEquals(started, LibraryActions.withStatus(started, WatchStatus.Completed, 12))
  }

  @Test
  fun `rewatch changes count as changes and say so`() {
    val e = entry(12, status = WatchStatus.Completed)
    val edit = LibraryActions.withRewatching(LibraryActions.initialEdit(e), true, 12)
    assertTrue(LibraryActions.changes(e, edit))
    assertEquals("Rewatching · Overgeared", LibraryActions.editMessage(e, edit, "Overgeared"))
    assertTrue(LibraryActions.changes(e, LibraryActions.initialEdit(e).copy(timesRewatched = 2)))
  }
}
