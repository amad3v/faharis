package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.scoreName
import io.github.amad3v.faharis.ui.library.LibraryActions
import io.github.amad3v.faharis.ui.library.SheetEdit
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

  @Test
  fun `reaching the last episode files any status but Completed as completed`() {
    for (status in listOf(WatchStatus.Watching, WatchStatus.PlanToWatch, WatchStatus.OnHold, WatchStatus.Dropped)) {
      val start = SheetEdit(ListEdit(status, 8, 5))
      val all = LibraryActions.withEpisodes(start, 12, 12)
      assertEquals(SheetEdit(ListEdit(WatchStatus.Completed, 8, 12), before = start.edit), all)
      // One + at a time ends the same way.
      assertEquals(all.edit, LibraryActions.withEpisodes(SheetEdit(ListEdit(status, 8, 11)), 12, 12).edit)
    }
  }

  @Test
  fun `going back below the last episode undoes the automatic move, keeping the score`() {
    val all = LibraryActions.withEpisodes(SheetEdit(ListEdit(WatchStatus.OnHold, 0, 5)), 12, 12)
    val back = LibraryActions.withEpisodes(all.copy(edit = all.edit.copy(score = 9)), 11, 12)
    assertEquals(SheetEdit(ListEdit(WatchStatus.OnHold, 9, 11)), back)
  }

  @Test
  fun `the user's own status after an automatic move is the one kept`() {
    val all = LibraryActions.withEpisodes(SheetEdit(ListEdit(WatchStatus.Watching, 0, 5)), 12, 12)
    // Back to Watching by hand: it stays there at the last episode, and going down later keeps it too.
    val mine = SheetEdit(LibraryActions.withStatus(all.edit, WatchStatus.Watching, 12))
    assertEquals(SheetEdit(ListEdit(WatchStatus.Watching, 0, 12)), mine)
    assertEquals(SheetEdit(ListEdit(WatchStatus.Watching, 0, 11)), LibraryActions.withEpisodes(mine, 11, 12))
    // Dropped by hand works the same way.
    val dropped = SheetEdit(LibraryActions.withStatus(all.edit, WatchStatus.Dropped, 12))
    assertEquals(SheetEdit(ListEdit(WatchStatus.Dropped, 0, 11)), LibraryActions.withEpisodes(dropped, 11, 12))
  }

  @Test
  fun `the end of a rewatch counts it, and going back resumes it`() {
    val rewatch = SheetEdit(ListEdit(WatchStatus.Completed, 8, 11, rewatching = true, timesRewatched = 1))
    val end = LibraryActions.withEpisodes(rewatch, 12, 12)
    assertEquals(ListEdit(WatchStatus.Completed, 8, 12, rewatching = false, timesRewatched = 2), end.edit)
    assertEquals(rewatch, LibraryActions.withEpisodes(end, 11, 12))
  }

  @Test
  fun `episodes alone leave other cases as they are`() {
    // Completed is not moved back by going down; an unknown count has no last episode.
    assertEquals(
      SheetEdit(ListEdit(WatchStatus.Completed, 0, 11)),
      LibraryActions.withEpisodes(SheetEdit(ListEdit(WatchStatus.Completed, 0, 12)), 11, 12),
    )
    assertEquals(
      SheetEdit(ListEdit(WatchStatus.Watching, 0, 40)),
      LibraryActions.withEpisodes(SheetEdit(ListEdit(WatchStatus.Watching, 0, 39)), 40, 0),
    )
    // A sheet opened at the last episode under Watching stays there: nothing was reached.
    val atEnd = SheetEdit(ListEdit(WatchStatus.Watching, 0, 12))
    assertEquals(atEnd, LibraryActions.withEpisodes(atEnd, 13, 12))
  }

  @Test
  fun `Done asks for a score only when the show has none`() {
    assertTrue(LibraryActions.doneAsksScore(entry(12)))
    assertFalse(LibraryActions.doneAsksScore(entry(12, score = 7)))
  }

  @Test
  fun `every episode watched but not completed looks finished`() {
    assertTrue(entry(12).looksFinished)
    assertTrue(entry(12, status = WatchStatus.OnHold).looksFinished)
    assertTrue(entry(12, status = WatchStatus.Dropped).looksFinished)
    assertFalse(entry(12, status = WatchStatus.Completed).looksFinished)
    assertTrue(entry(12, status = WatchStatus.PlanToWatch).looksFinished)
    assertFalse(entry(11).looksFinished)
    assertFalse(entry(12, total = 0).looksFinished)
  }

  @Test
  fun `saving the end of a rewatch says it was finished`() {
    val e = entry(11, status = WatchStatus.Completed).copy(isRewatching = true, timesRewatched = 1)
    val edit = ListEdit(WatchStatus.Completed, 0, 12, rewatching = false, timesRewatched = 2)
    assertEquals("Rewatch finished · Overgeared", LibraryActions.editMessage(e, edit, "Overgeared"))
  }

  @Test
  fun `scores carry MAL's names, no score has none`() {
    assertEquals("Appalling", scoreName(1))
    assertEquals("Very good", scoreName(8))
    assertEquals("Masterpiece", scoreName(10))
    assertNull(scoreName(0))
  }
}
