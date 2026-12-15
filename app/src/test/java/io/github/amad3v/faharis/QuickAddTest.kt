package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.ui.discover.ADD_ORDER
import io.github.amad3v.faharis.ui.discover.quickAddMessage
import io.github.amad3v.faharis.ui.discover.statusesById
import io.github.amad3v.faharis.ui.discover.withListStatuses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class QuickAddTest {
  private fun card(
    id: Int,
    myStatus: WatchStatus? = null,
    rank: Int? = null,
  ) = AnimeCard(id, "Anime $id", null, null, 8.0, "tv", 12, rank = rank, myStatus = myStatus)

  private fun entry(
    id: Int,
    status: String,
  ) = LibraryEntry(id, "Anime $id", null, null, "tv", null, 12, null, null, null, status, 0, 0, false, null)

  @Test
  fun `the local list sets the badge, overriding what MAL said at load time`() {
    val cards = listOf(card(1), card(2, WatchStatus.PlanToWatch), card(3, WatchStatus.Watching))
    val local = mapOf(1 to WatchStatus.PlanToWatch, 2 to WatchStatus.Watching)
    assertEquals(
      listOf(WatchStatus.PlanToWatch, WatchStatus.Watching, WatchStatus.Watching),
      cards.withListStatuses(local).map { it.myStatus },
    )
  }

  @Test
  fun `cards not on the local list keep MAL's status`() {
    val cards = listOf(card(1, WatchStatus.Completed), card(2))
    val shown = cards.withListStatuses(mapOf(99 to WatchStatus.Dropped))
    assertEquals(listOf(WatchStatus.Completed, null), shown.map { it.myStatus })
  }

  @Test
  fun `unchanged cards are the same instances, and only the status changes`() {
    val same = card(1, WatchStatus.Watching)
    val moved = card(2, WatchStatus.PlanToWatch, rank = 7)
    val shown = listOf(same, moved).withListStatuses(mapOf(1 to WatchStatus.Watching, 2 to WatchStatus.Completed))
    assertSame(same, shown[0])
    assertEquals(moved.copy(myStatus = WatchStatus.Completed), shown[1])

    val cards = listOf(card(3))
    assertSame(cards, cards.withListStatuses(emptyMap()))
  }

  @Test
  fun `local entries map to statuses by id, skipping unknown ones`() {
    val local = statusesById(listOf(entry(1, "watching"), entry(2, "plan_to_watch"), entry(3, "something_new")))
    assertEquals(mapOf(1 to WatchStatus.Watching, 2 to WatchStatus.PlanToWatch), local)
  }

  @Test
  fun `adding offers plan to watch first and every status once`() {
    assertEquals(WatchStatus.PlanToWatch, ADD_ORDER.first())
    assertEquals(WatchStatus.entries.toSet(), ADD_ORDER.toSet())
    assertEquals(WatchStatus.entries.size, ADD_ORDER.size)
  }

  @Test
  fun `the snackbar says added for a new entry and moved for an existing one`() {
    assertEquals("Added to Plan to watch", quickAddMessage(wasOnList = false, WatchStatus.PlanToWatch))
    assertEquals("Moved to Watching", quickAddMessage(wasOnList = true, WatchStatus.Watching))
  }

  @Test
  fun `statuses run from most to least interesting`() {
    assertEquals(
      listOf(WatchStatus.Watching, WatchStatus.PlanToWatch, WatchStatus.Completed, WatchStatus.OnHold, WatchStatus.Dropped),
      WatchStatus.entries,
    )
  }
}
