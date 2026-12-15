package io.github.amad3v.faharis

import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.data.Connectivity
import io.github.amad3v.faharis.data.InMemorySyncTimeStore
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.LibraryRepository.Companion.SEND_DELAY
import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.local.LibraryDao
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.data.local.OutboxDao
import io.github.amad3v.faharis.data.local.OutboxEntry
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.ListStatusDto
import io.github.amad3v.faharis.data.remote.MalApi
import io.github.amad3v.faharis.data.remote.NodeEntryDto
import io.github.amad3v.faharis.data.remote.NodePageDto
import io.github.amad3v.faharis.data.remote.UserDto
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.WatchStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class LibraryRepositoryTest {
  private class FakeDao : LibraryDao {
    val rows = MutableStateFlow<Map<Int, LibraryEntry>>(emptyMap())

    override fun observeAll(): Flow<List<LibraryEntry>> = rows.map { it.values.toList() }

    override fun observe(id: Int): Flow<LibraryEntry?> = rows.map { it[id] }

    override suspend fun get(id: Int) = rows.value[id]

    override suspend fun count() = rows.value.size

    override suspend fun upsert(entry: LibraryEntry) {
      rows.value = rows.value + (entry.animeId to entry)
    }

    override suspend fun upsertAll(entries: List<LibraryEntry>) = entries.forEach { upsert(it) }

    override suspend fun delete(id: Int) {
      rows.value = rows.value - id
    }

    override suspend fun clear() {
      rows.value = emptyMap()
    }
  }

  private class FakeOutbox : OutboxDao {
    val rows = MutableStateFlow<Map<Int, OutboxEntry>>(emptyMap())

    override suspend fun all() = rows.value.values.sortedBy { it.seq }

    override suspend fun get(id: Int) = rows.value[id]

    override fun observeIds(): Flow<List<Int>> = rows.map { it.keys.toList() }

    override suspend fun put(entry: OutboxEntry) {
      rows.value = rows.value + (entry.animeId to entry)
    }

    override suspend fun remove(
      id: Int,
      seq: Long,
    ) {
      if ((rows.value[id]?.seq ?: Long.MAX_VALUE) <= seq) rows.value = rows.value - id
    }

    override suspend fun clear() {
      rows.value = emptyMap()
    }
  }

  private class FakeConnectivity : Connectivity {
    override val online = MutableStateFlow(true)
  }

  /**
   * Records every PATCH and DELETE; answers with what was sent. While [failing] there is no connection (an
   * IOException); while [refusing] MAL answers 400.
   */
  private class FakeApi : MalApi {
    val patches = mutableListOf<Pair<Int, Map<String, String>>>()
    val deletes = mutableListOf<Int>()
    var failing = false
    var refusing = false

    /**
     * Only PATCH fails for want of a connection.
     */
    var patchOffline = false

    /**
     * What MAL has, for a sync.
     */
    var malList: List<NodeEntryDto> = emptyList()

    /**
     * How long each PATCH takes, in virtual time.
     */
    var latency = 0L

    override suspend fun updateListStatus(
      id: Int,
      fields: Map<String, String>,
    ): ListStatusDto {
      delay(latency)
      if (failing || patchOffline) throw IOException("offline")
      if (refusing) throw HttpException(Response.error<Unit>(400, "bad".toResponseBody()))
      patches += id to fields
      return ListStatusDto(
        status = fields["status"],
        score = fields["score"]!!.toInt(),
        episodesWatched = fields["num_watched_episodes"]!!.toInt(),
        updatedAt = "2026-12-14T12:00:00+00:00",
        startDate = fields["start_date"],
        finishDate = fields["finish_date"],
        isRewatching = fields["is_rewatching"].toBoolean(),
        timesRewatched = fields["num_times_rewatched"]?.toInt(),
      )
    }

    override suspend fun deleteListStatus(id: Int): Response<Unit> {
      if (failing) throw IOException("offline")
      deletes += id
      return Response.success(Unit)
    }

    override suspend fun search(
      query: String,
      offset: Int,
      limit: Int,
      fields: String,
      nsfw: Boolean,
    ): NodePageDto = unused()

    override suspend fun ranking(
      type: String,
      offset: Int,
      limit: Int,
      fields: String,
      nsfw: Boolean,
    ): NodePageDto = unused()

    override suspend fun seasonal(
      year: Int,
      season: String,
      offset: Int,
      sort: String,
      limit: Int,
      fields: String,
      nsfw: Boolean,
    ): NodePageDto = unused()

    override suspend fun suggestions(
      offset: Int,
      limit: Int,
      fields: String,
      nsfw: Boolean,
    ): NodePageDto = unused()

    override suspend fun details(
      id: Int,
      fields: String,
    ): AnimeDto = unused()

    override suspend fun myList(
      offset: Int,
      limit: Int,
      fields: String,
      sort: String,
      nsfw: Boolean,
    ): NodePageDto {
      if (failing) throw IOException("offline")
      return NodePageDto(malList)
    }

    override suspend fun me(fields: String): UserDto = unused()

    private fun unused(): Nothing = error("not used by these tests")
  }

  private val today = "2026-12-14"
  private val clock = Clock.fixed(Instant.parse("${today}T12:00:00Z"), ZoneOffset.UTC)

  private fun entry(
    eps: Int = 3,
    status: WatchStatus = WatchStatus.Watching,
    total: Int = 12,
    start: String? = null,
    finish: String? = null,
  ) = LibraryEntry(7, "Frieren", null, null, "tv", null, total, 9.2, 2023, "fall", status.api, 0, eps, false, null, start, finish)

  private class Setup(
    val repo: LibraryRepository,
    val dao: FakeDao,
    val api: FakeApi,
    val messages: AppMessages,
    val outbox: FakeOutbox,
    val net: FakeConnectivity,
    val shown: MutableList<String>,
  )

  private fun TestScope.setup(initial: LibraryEntry? = entry()): Setup {
    val dao = FakeDao()
    initial?.let { dao.rows.value = mapOf(it.animeId to it) }
    val api = FakeApi()
    val messages = AppMessages()
    val outbox = FakeOutbox()
    val net = FakeConnectivity()
    val shown = mutableListOf<String>()
    backgroundScope.launch { messages.messages.collect { shown += it.text } }
    val repo = LibraryRepository(api, dao, outbox, messages, backgroundScope, clock, InMemorySyncTimeStore(), net)
    runCurrent() // the message collector and the connectivity watcher are running
    return Setup(repo, dao, api, messages, outbox, net, shown)
  }

  /**
   * No connection from now on, as the device would report it (and the repository has seen it go).
   */
  private fun TestScope.goOffline(s: Setup) {
    s.api.failing = true
    s.net.online.value = false
    runCurrent()
  }

  private fun TestScope.goOnline(s: Setup) {
    s.api.failing = false
    s.net.online.value = true
    runCurrent()
  }

  @Test
  fun `quick +1s show at once and go to MAL as one request after the delay`() =
    runTest {
      val s = setup()
      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      assertEquals(6, s.dao.get(7)!!.episodesWatched)
      assertTrue(s.api.patches.isEmpty())

      advanceTimeBy(SEND_DELAY + 1)
      assertEquals(1, s.api.patches.size)
      assertEquals(
        "6",
        s.api.patches
          .single()
          .second["num_watched_episodes"],
      )
    }

  @Test
  fun `undo before the delay sends nothing and restores the entry`() =
    runTest {
      val s = setup()
      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      assertTrue(s.repo.undo(7))
      assertEquals(3, s.dao.get(7)!!.episodesWatched)

      advanceTimeBy(SEND_DELAY * 2)
      assertTrue(s.api.patches.isEmpty())
      assertFalse("nothing left to undo", s.repo.undo(7))
    }

  @Test
  fun `progress stops at the episode count`() =
    runTest {
      val s = setup(entry(eps = 12))
      s.repo.incrementEpisode(s.dao.get(7)!!)
      assertEquals(12, s.dao.get(7)!!.episodesWatched)
    }

  @Test
  fun `first episode sets the start date, completing sets the finish date and the score`() =
    runTest {
      val s = setup(entry(eps = 0, status = WatchStatus.PlanToWatch))
      s.repo.incrementEpisode(s.dao.get(7)!!)
      assertEquals(today, s.dao.get(7)!!.startDate)
      assertNull(s.dao.get(7)!!.finishDate)

      s.repo.markCompleted(s.dao.get(7)!!, score = 9)
      advanceTimeBy(SEND_DELAY + 1)
      val sent =
        s.api.patches
          .single()
          .second
      assertEquals("completed", sent["status"])
      assertEquals("12", sent["num_watched_episodes"])
      assertEquals("9", sent["score"])
      assertEquals(today, sent["start_date"])
      assertEquals(today, sent["finish_date"])
    }

  @Test
  fun `dates already set are kept`() =
    runTest {
      val s = setup(entry(start = "2023-10-01"))
      s.repo.markCompleted(s.dao.get(7)!!)
      assertEquals("2023-10-01", s.dao.get(7)!!.startDate)
      assertEquals(today, s.dao.get(7)!!.finishDate)
    }

  @Test
  fun `a send MAL refuses puts the entry back and says so`() =
    runTest {
      val s = setup()
      s.api.refusing = true
      s.repo.incrementEpisode(s.dao.get(7)!!)
      advanceTimeBy(SEND_DELAY + 1)
      runCurrent()
      assertEquals(3, s.dao.get(7)!!.episodesWatched)
      assertTrue(s.shown.single().startsWith("Couldn't update Frieren"))
      assertTrue(
        s.outbox.rows.value
          .isEmpty(),
      )
    }

  @Test
  fun `offline quick changes stay, are queued once, and go out when back online`() =
    runTest {
      val s = setup()
      goOffline(s)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      advanceTimeBy(SEND_DELAY + 1)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      advanceTimeBy(SEND_DELAY + 1)
      runCurrent()
      assertEquals(5, s.dao.get(7)!!.episodesWatched)
      assertEquals(setOf(7), s.outbox.rows.value.keys)
      assertEquals(1, s.shown.count { it.startsWith("No connection") })

      goOnline(s)
      assertEquals(
        "5",
        s.api.patches
          .single()
          .second["num_watched_episodes"],
      )
      assertTrue(
        s.outbox.rows.value
          .isEmpty(),
      )
      assertEquals("Sent your offline change to MAL", s.shown.last())
    }

  @Test
  fun `an offline direct change is kept and reported as offline`() =
    runTest {
      val s = setup()
      goOffline(s)
      val saved = s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.OnHold, 9, 5))
      assertTrue(saved.offline)
      assertEquals("on_hold", s.dao.get(7)!!.status)
      assertEquals(setOf(7), s.outbox.rows.value.keys)

      goOnline(s)
      assertEquals(
        "on_hold",
        s.api.patches
          .single()
          .second["status"],
      )
      assertTrue(
        s.outbox.rows.value
          .isEmpty(),
      )
    }

  @Test
  fun `an offline removal is queued and sent later`() =
    runTest {
      val s = setup()
      goOffline(s)
      assertTrue(s.repo.remove(7))
      assertNull(s.dao.get(7))
      assertTrue(
        s.outbox.rows.value
          .getValue(7)
          .delete,
      )

      goOnline(s)
      assertEquals(listOf(7), s.api.deletes)
      assertTrue(
        s.outbox.rows.value
          .isEmpty(),
      )
    }

  @Test
  fun `a sync keeps queued changes over MAL's copy`() =
    runTest {
      val s = setup()
      goOffline(s)
      s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.OnHold, 9, 5))
      // The list download gets through but the queued PATCH still doesn't.
      s.api.failing = false
      s.api.patchOffline = true
      s.api.malList =
        listOf(
          NodeEntryDto(AnimeDto(id = 7, title = "Frieren"), ListStatusDto(status = "watching", episodesWatched = 3)),
          NodeEntryDto(AnimeDto(id = 8, title = "Dandadan"), ListStatusDto(status = "completed")),
        )
      s.repo.sync(force = true)
      assertEquals("on_hold", s.dao.get(7)!!.status)
      assertEquals("completed", s.dao.get(8)!!.status)
      assertEquals(setOf(7), s.outbox.rows.value.keys)
    }

  @Test
  fun `a queued change MAL refuses is dropped and reported`() =
    runTest {
      val s = setup()
      goOffline(s)
      s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.OnHold, 9, 5))
      s.api.failing = false
      s.api.refusing = true
      s.net.online.value = true
      runCurrent()
      assertTrue(
        s.outbox.rows.value
          .isEmpty(),
      )
      assertTrue(s.shown.any { it.startsWith("MAL refused the change to Frieren") })
    }

  @Test
  fun `flush sends without waiting, and a direct change supersedes a staged one`() =
    runTest {
      val s = setup()
      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.flushPending()
      runCurrent()
      assertEquals(
        "4",
        s.api.patches
          .single()
          .second["num_watched_episodes"],
      )

      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.OnHold, 7, 5))
      advanceTimeBy(SEND_DELAY * 2)
      assertEquals(2, s.api.patches.size) // the staged +1 was never sent separately
      assertEquals(
        "on_hold",
        s.api.patches
          .last()
          .second["status"],
      )
      assertFalse(s.repo.undo(7))
    }

  @Test
  fun `a reply arriving after a newer change does not overwrite it`() =
    runTest {
      val s = setup(entry(eps = 11))
      s.api.latency = 1_000
      s.repo.incrementEpisode(s.dao.get(7)!!)
      advanceTimeBy(SEND_DELAY + 500) // the +1 is now on its way to MAL
      s.repo.markCompleted(s.dao.get(7)!!, score = 8)
      advanceTimeBy(600) // the +1's reply arrives
      assertEquals("completed", s.dao.get(7)!!.status)
      assertEquals(8, s.dao.get(7)!!.score)

      advanceTimeBy(SEND_DELAY + 2_000)
      assertEquals(listOf("watching", "completed"), s.api.patches.map { it.second["status"] })
      assertEquals("completed", s.dao.get(7)!!.status)
    }

  @Test
  fun `adding a card puts it on the list with that status`() =
    runTest {
      val s = setup(initial = null)
      val card =
        AnimeCard(
          id = 9,
          title = "Kusuriya no Hitorigoto",
          titleEn = "The Apothecary Diaries",
          pictureUrl = null,
          mean = 8.6,
          mediaType = "tv",
          numEpisodes = 24,
        )
      s.repo.add(card, WatchStatus.PlanToWatch)
      val added = s.dao.get(9)!!
      assertEquals("plan_to_watch", added.status)
      assertEquals("The Apothecary Diaries", added.titleEn)
      assertNull(added.startDate)

      s.repo.add(card, WatchStatus.Completed)
      assertEquals(24, s.dao.get(9)!!.episodesWatched)
      assertEquals(today, s.dao.get(9)!!.finishDate)
    }

  @Test
  fun `finishing a rewatch counts it, clears the flag and leaves the dates alone`() =
    runTest {
      val rewatch =
        entry(
          eps = 11,
          status = WatchStatus.Completed,
          start = "2020-01-01",
          finish = "2020-03-01",
        ).copy(isRewatching = true, timesRewatched = 1)
      val s = setup(rewatch)
      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.markCompleted(s.dao.get(7)!!)
      val done = s.dao.get(7)!!
      assertFalse(done.isRewatching)
      assertEquals(2, done.timesRewatched)
      assertEquals(12, done.episodesWatched)
      assertEquals("2020-01-01", done.startDate)
      assertEquals("2020-03-01", done.finishDate)

      advanceTimeBy(SEND_DELAY + 1)
      val sent =
        s.api.patches
          .single()
          .second
      assertEquals("false", sent["is_rewatching"])
      assertEquals("2", sent["num_times_rewatched"])
    }

  @Test
  fun `starting a rewatch keeps it completed and sends the flag`() =
    runTest {
      val s = setup(entry(eps = 12, status = WatchStatus.Completed))
      s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.Completed, 0, 0, rewatching = true))
      val now = s.dao.get(7)!!
      assertTrue(now.isRewatching)
      assertTrue(now.inProgress)
      assertEquals(WatchStatus.Completed.api, now.status)
      assertNull(now.startDate)
      assertEquals(
        "true",
        s.api.patches
          .single()
          .second["is_rewatching"],
      )
    }

  @Test
  fun `rewatching is dropped with any status but Completed`() =
    runTest {
      val s = setup(entry(eps = 12, status = WatchStatus.Completed).copy(isRewatching = true))
      s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.OnHold, 0, 4, rewatching = true))
      assertFalse(s.dao.get(7)!!.isRewatching)
    }

  @Test
  fun `refreshing details adopts MAL's status unless a local change is waiting`() =
    runTest {
      val s = setup()
      val anime = AnimeDto(id = 7, title = "Frieren", myListStatus = ListStatusDto(status = "watching", episodesWatched = 9))
      s.repo.refreshFrom(7) { anime }
      assertEquals(9, s.dao.get(7)!!.episodesWatched)

      s.repo.incrementEpisode(s.dao.get(7)!!)
      s.repo.refreshFrom(7) { anime }
      assertEquals(10, s.dao.get(7)!!.episodesWatched)

      advanceTimeBy(SEND_DELAY + 1)
      s.repo.refreshFrom(7) { anime.copy(myListStatus = null) }
      assertNull(s.dao.get(7))
    }

  @Test
  fun `a change made during the details fetch wins over it`() =
    runTest {
      val s = setup()
      s.repo.refreshFrom(7) {
        s.repo.update(s.dao.get(7)!!, ListEdit(WatchStatus.Watching, 8, 5))
        AnimeDto(id = 7, title = "Frieren", myListStatus = ListStatusDto(status = "watching", episodesWatched = 1))
      }
      assertEquals(5, s.dao.get(7)!!.episodesWatched)
      assertEquals(8, s.dao.get(7)!!.score)
    }
}
