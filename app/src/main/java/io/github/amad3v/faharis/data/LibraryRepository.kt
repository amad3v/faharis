package io.github.amad3v.faharis.data

import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.data.local.LibraryDao
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.data.local.OutboxDao
import io.github.amad3v.faharis.data.local.OutboxEntry
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.ListStatusDto
import io.github.amad3v.faharis.data.remote.MalApi
import io.github.amad3v.faharis.di.ApplicationScope
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.WatchStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The user's list, mirrored in Room so it shows instantly and offline; MAL stays the source of truth.
 *
 * Two kinds of change:
 * - **Quick changes** ([incrementEpisode], [markCompleted]) show at once and reach MAL [SEND_DELAY] later, so they
 *   can be taken back with [undo] (nothing is sent then) and quick repeats (+1, +1, +1) go out as one request.
 *   [flushPending] sends whatever is waiting, e.g. when the app goes to the background.
 * - **Direct changes** ([update], [add], [remove]) are sent at once; they supersede a quick change still waiting
 *   for the same anime.
 *
 * Either kind that can't reach MAL (no connection, or MAL down: see [isTransient]) is kept and queued in the outbox,
 * which is sent when the connection comes back ([flushOutbox]), on the next start, and before every sync; a sync
 * keeps queued changes over what MAL says. A change MAL refuses (a 4xx answer) is undone instead, and reported.
 *
 * Both fill in MAL's start and finish dates the way MAL's own site does ([withAutoDates]); dates already set are
 * never changed.
 */
@Singleton
class LibraryRepository
  @Inject
  constructor(
    private val api: MalApi,
    private val dao: LibraryDao,
    private val outbox: OutboxDao,
    private val messages: AppMessages,
    @ApplicationScope private val scope: CoroutineScope,
    private val clock: Clock,
    private val syncTimes: SyncTimeStore,
    connectivity: Connectivity,
  ) {
    private val lastSyncedState = MutableStateFlow(syncTimes.load().takeIf { it > 0 })

    /**
     * When the whole list was last downloaded from MAL (epoch millis), kept across restarts; null if never.
     */
    val lastSynced: StateFlow<Long?> = lastSyncedState.asStateFlow()

    private class Pending(
      val before: LibraryEntry,
      val job: Job,
    )

    private val mutex = Mutex()
    private val pending = HashMap<Int, Pending>()

    // Bumped on every local change to an anime (guarded by [mutex]). A reply from MAL is written to Room only if
    // nothing changed while it was in flight; otherwise it would overwrite the newer change.
    private val versions = HashMap<Int, Int>()

    private fun bumpLocked(animeId: Int) {
      versions[animeId] = (versions[animeId] ?: 0) + 1
    }

    // Orders outbox rows; starts from the clock so it keeps rising across restarts.
    private val seq = AtomicLong(clock.millis() * 1000)

    private val flushMutex = Mutex()

    init {
      // Back online (and at start, when already online): send what was queued meanwhile.
      scope.launch { connectivity.online.filter { it }.collect { flushOutbox() } }
    }

    /**
     * Anime with a change waiting in the outbox, for a "waiting to send" mark.
     */
    val waiting: Flow<Set<Int>> = outbox.observeIds().map { it.toSet() }

    fun observeAll(): Flow<List<LibraryEntry>> = dao.observeAll()

    fun observeEntry(animeId: Int): Flow<LibraryEntry?> = dao.observe(animeId)

    /**
     * Re-downloads the whole list (one request per 1000 entries). [force] = false skips it if synced < 10 min ago.
     */
    suspend fun sync(force: Boolean) {
      val last = lastSyncedState.value ?: 0L
      if (!force && clock.millis() - last < 10 * 60_000 && dao.count() > 0) return
      flushPendingNow() // a sync would otherwise overwrite changes not sent yet
      flushOutbox(resync = false) // this sync is about to fetch MAL's version anyway
      val fetched =
        buildList {
          var offset = 0
          while (true) {
            val page = api.myList(offset = offset)
            page.data.forEach { e -> e.listStatus?.let { add(LibraryEntry.from(e.node, it)) } }
            if (page.paging?.next == null || page.data.isEmpty()) break
            offset += page.data.size
          }
        }
      // Changes still queued (the outbox couldn't be sent, or was refilled meanwhile) win over MAL's copy.
      val queued = outbox.all().associateBy { it.animeId }
      val kept =
        queued.values
          .filter { !it.delete }
          .mapNotNull { dao.get(it.animeId) }
          .associateBy { it.animeId }
      val all = fetched.filter { queued[it.animeId] == null } + kept.values
      dao.replaceAll(all)
      val now = clock.millis()
      syncTimes.save(now)
      lastSyncedState.value = now
    }

    /**
     * Fetches an anime's details with [fetch] and, when they carry the user's status for it, brings the local copy
     * up to date (it may have changed on MAL's site since the last sync). Skipped while a change of the app's own
     * is waiting or was made during the fetch: that change is newer than what MAL said.
     */
    suspend fun refreshFrom(
      animeId: Int,
      fetch: suspend () -> AnimeDto,
    ): AnimeDto {
      val version = mutex.withLock { versions[animeId] }
      val anime = fetch()
      mutex.withLock {
        if (versions[animeId] != version || animeId in pending || outbox.get(animeId) != null) return anime
        val existing = dao.get(animeId)
        val status = anime.myListStatus
        when {
          status != null -> dao.upsert(existing?.withListStatus(status) ?: LibraryEntry.from(anime, status))
          existing != null -> dao.delete(animeId) // removed on MAL meanwhile
        }
      }
      return anime
    }

    // ---- Quick changes: shown now, sent after SEND_DELAY, undoable until then.

    /**
     * One more episode watched (capped at the episode count when MAL knows it). Undoable.
     */
    suspend fun incrementEpisode(entry: LibraryEntry): LibraryEntry =
      stage(entry.animeId) {
        val next = it.episodesWatched + 1
        it.copy(episodesWatched = if (it.numEpisodes > 0) next.coerceAtMost(it.numEpisodes) else next)
      } ?: entry

    /**
     * Completed, every episode watched, and optionally a score (null keeps the current one). For a rewatch this
     * finishes it: the rewatch flag goes and the times rewatched goes up by one. Undoable.
     */
    suspend fun markCompleted(
      entry: LibraryEntry,
      score: Int? = null,
    ): LibraryEntry =
      stage(entry.animeId) {
        it.copy(
          status = WatchStatus.Completed.api,
          episodesWatched = maxOf(it.episodesWatched, it.numEpisodes),
          score = score ?: it.score,
          isRewatching = false,
          timesRewatched = it.timesRewatched + if (it.isRewatching) 1 else 0,
        )
      } ?: entry

    /**
     * Takes back the quick changes to [animeId] not sent yet: the entry returns to how it was before the first of
     * them. False when there is nothing left to undo (already sent, or nothing staged).
     */
    suspend fun undo(animeId: Int): Boolean =
      mutex.withLock {
        val p = pending.remove(animeId) ?: return false
        p.job.cancel()
        bumpLocked(animeId)
        dao.upsert(p.before)
        true
      }

    /**
     * Sends every waiting quick change now, without waiting for the delay. Safe to call from any thread.
     */
    fun flushPending() {
      scope.launch { flushPendingNow() }
    }

    private suspend fun flushPendingNow() {
      val ids = mutex.withLock { pending.keys.toList() }
      ids.forEach { send(it) }
    }

    private suspend fun stage(
      animeId: Int,
      change: (LibraryEntry) -> LibraryEntry,
    ): LibraryEntry? =
      mutex.withLock {
        val current = dao.get(animeId) ?: return null
        val next = withAutoDates(current, change(current), LocalDate.now(clock))
        bumpLocked(animeId)
        dao.upsert(next)
        val previous = pending.remove(animeId)
        previous?.job?.cancel()
        val job =
          scope.launch {
            delay(SEND_DELAY)
            send(animeId)
          }
        pending[animeId] = Pending(before = previous?.before ?: current, job = job)
        next
      }

    /**
     * Sends the staged state of [animeId], if any. MAL's answer (its updated_at, any dates it set) is kept only if
     * nothing changed locally meanwhile. Without a connection the change stays and is queued. If MAL refuses it, the
     * entry goes back to how it was, unless a newer change is already waiting: that one will send the whole state
     * again, so it just takes over the older rollback point.
     */
    private suspend fun send(animeId: Int) {
      val (staged, version) = mutex.withLock { (pending.remove(animeId) ?: return) to versions[animeId] }
      val latest = dao.get(animeId) ?: return
      val sentSeq = seq.incrementAndGet()
      try {
        val answer = api.updateListStatus(animeId, latest.patchFields())
        outbox.remove(animeId, sentSeq) // the whole entry went, so anything queued before is sent too
        mutex.withLock { if (versions[animeId] == version) dao.upsert(latest.withListStatus(answer)) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (e.isTransient()) {
          if (queue(animeId, delete = false)) messages.show(offlineMessage(latest.title))
          return
        }
        mutex.withLock {
          val newer = pending[animeId]
          when {
            newer != null -> pending[animeId] = Pending(before = staged.before, job = newer.job)
            versions[animeId] == version -> dao.upsert(staged.before)
          }
        }
        messages.error("Couldn't update ${latest.title}", e)
      }
    }

    /**
     * Queues [animeId] in the outbox; true if it wasn't queued already (so the caller says so once).
     */
    private suspend fun queue(
      animeId: Int,
      delete: Boolean,
    ): Boolean {
      val fresh = outbox.get(animeId) == null
      outbox.put(OutboxEntry(animeId, delete, seq.incrementAndGet()))
      return fresh
    }

    /**
     * Sends the changes queued while offline, oldest first; stops at the first one that still can't get through.
     * One MAL refuses is dropped and reported, and (when [resync]) the list synced again to show MAL's version. Safe
     * to call any time: one flush runs at once, and anything with a quick change still pending is left to that change.
     */
    suspend fun flushOutbox(resync: Boolean = true) {
      var sent = 0
      val refused = mutableListOf<String>()
      flushMutex.withLock {
        for (item in outbox.all()) {
          val id = item.animeId
          if (mutex.withLock { id in pending }) continue
          val entry = dao.get(id)
          try {
            if (item.delete) {
              val response = api.deleteListStatus(id)
              if (!response.isSuccessful && response.code() != 404) throw HttpException(response)
            } else if (entry != null) {
              val version = mutex.withLock { versions[id] }
              val answer = api.updateListStatus(id, entry.patchFields())
              mutex.withLock { if (versions[id] == version) dao.upsert(entry.withListStatus(answer)) }
            } else {
              outbox.remove(id, item.seq) // the entry is gone (a sign-out cleared it): nothing to send
              continue
            }
            outbox.remove(id, item.seq)
            sent++
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            if (e.isTransient()) break // still offline: the rest would fail the same way
            outbox.remove(id, item.seq)
            refused += entry?.title ?: "an anime"
          }
        }
      }
      if (sent > 0) messages.show(if (sent == 1) "Sent your offline change to MAL" else "Sent $sent offline changes to MAL")
      if (refused.isNotEmpty()) {
        messages.show("MAL refused the change to ${refused.joinToString()}; showing MAL's version")
        if (resync) runCatching { sync(force = true) }
      }
    }

    // ---- Direct changes: sent at once. Offline they are queued ([Saved.offline]); a refusal is thrown.

    /**
     * Sets status, score, progress and rewatching of [anime], adding it to the list if needed.
     */
    suspend fun update(
      anime: AnimeDto,
      edit: ListEdit,
    ): Saved {
      val existing = dao.get(anime.id)
      val base = existing ?: LibraryEntry.from(anime, ListStatusDto())
      return commit(existing, base.edited(edit))
    }

    /**
     * The same for an entry already on the list (quick actions on a row).
     */
    suspend fun update(
      entry: LibraryEntry,
      edit: ListEdit,
    ): Saved = commit(dao.get(entry.animeId) ?: entry, entry.edited(edit))

    /**
     * Puts the anime of [card] on the list under [status] (or moves it there if it is already on it). Completed
     * counts every known episode as watched. A card lacks the season; the next sync fills it in.
     */
    suspend fun add(
      card: AnimeCard,
      status: WatchStatus,
    ): Saved {
      val existing = dao.get(card.id)
      val base =
        existing
          ?: LibraryEntry(
            animeId = card.id,
            title = card.title,
            titleEn = card.titleEn,
            pictureUrl = card.pictureUrl,
            mediaType = card.mediaType,
            airingStatus = null,
            numEpisodes = card.numEpisodes,
            mean = card.mean,
            seasonYear = null,
            season = null,
            status = status.api,
            score = 0,
            episodesWatched = 0,
            isRewatching = false,
            updatedAt = null,
          )
      val episodes = if (status == WatchStatus.Completed) maxOf(base.episodesWatched, base.numEpisodes) else base.episodesWatched
      return commit(existing, base.copy(status = status.api, episodesWatched = episodes))
    }

    /**
     * Takes [animeId] off the list; offline the removal is queued (the result is true then).
     */
    suspend fun remove(animeId: Int): Boolean {
      val before = takeOverPending(animeId) ?: dao.get(animeId)
      dao.delete(animeId)
      val sentSeq = seq.incrementAndGet()
      try {
        val response = api.deleteListStatus(animeId)
        // 404: it was not on the MAL list in the first place.
        if (!response.isSuccessful && response.code() != 404) throw HttpException(response)
        outbox.remove(animeId, sentSeq)
        return false
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (e.isTransient()) {
          queue(animeId, delete = true)
          return true
        }
        before?.let { dao.upsert(it) }
        throw e
      }
    }

    suspend fun clearLocal() {
      mutex.withLock {
        pending.values.forEach { it.job.cancel() }
        pending.clear()
      }
      dao.clear()
      outbox.clear() // signing out: changes not sent yet go with the account
      syncTimes.save(0)
      lastSyncedState.value = null
    }

    /**
     * Cancels a quick change still waiting for [animeId] and marks the anime as changed (so a reply still in flight
     * won't overwrite what comes next); returns the state before the cancelled change, to roll back to.
     */
    private suspend fun takeOverPending(animeId: Int): LibraryEntry? =
      mutex.withLock {
        bumpLocked(animeId)
        pending.remove(animeId)?.also { it.job.cancel() }?.before
      }

    /**
     * Writes the change to Room first so the UI moves at once, then to MAL; Room then takes MAL's answer. Without a
     * connection the change stays and is queued. If MAL refuses it, Room goes back to what it was and the exception
     * is rethrown.
     */
    private suspend fun commit(
      before: LibraryEntry?,
      change: LibraryEntry,
    ): Saved {
      val id = change.animeId
      val rollback = takeOverPending(id) ?: before
      val version = mutex.withLock { versions[id] }
      val optimistic = withAutoDates(before, change, LocalDate.now(clock))
      dao.upsert(optimistic)
      val sentSeq = seq.incrementAndGet()
      try {
        val confirmed = optimistic.withListStatus(api.updateListStatus(id, optimistic.patchFields()))
        outbox.remove(id, sentSeq)
        // A change made while this was in flight wins over MAL's answer to this one.
        mutex.withLock { if (versions[id] == version) dao.upsert(confirmed) }
        return Saved(confirmed, offline = false)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (e.isTransient()) {
          queue(id, delete = false)
          return Saved(optimistic, offline = true)
        }
        mutex.withLock {
          if (versions[id] == version) {
            if (rollback != null) dao.upsert(rollback) else dao.delete(id)
          }
        }
        throw e
      }
    }

    companion object {
      /**
       * Longer than a short snackbar (4 s), so its Undo always arrives before the change is sent.
       */
      const val SEND_DELAY = 6_000L

      /**
       * What to say when a change is kept for later: "No connection · Frieren is saved here…".
       */
      fun offlineMessage(title: String) = "No connection · $title is saved here and goes to MAL when you're back online"

      /**
       * MAL's start and finish dates, filled in like MAL's site does: the start date the first time the anime is
       * started (an episode watched, or moved to Watching or Completed), the finish date when it is completed.
       * Dates already set, by the user or earlier, are kept.
       */
      fun withAutoDates(
        before: LibraryEntry?,
        after: LibraryEntry,
        today: LocalDate,
      ): LibraryEntry {
        // A rewatch is a second time through: the dates belong to the first.
        if (before?.isRewatching == true || after.isRewatching) return after
        val started =
          after.episodesWatched > (before?.episodesWatched ?: 0) ||
            (after.status != before?.status && after.status in STARTED_STATUSES)
        val finished = after.status == WatchStatus.Completed.api && before?.status != WatchStatus.Completed.api
        val day = today.toString()
        return after.copy(
          startDate = after.startDate ?: day.takeIf { started || finished },
          finishDate = after.finishDate ?: day.takeIf { finished },
        )
      }

      private val STARTED_STATUSES = setOf(WatchStatus.Watching.api, WatchStatus.Completed.api)
    }
  }

/**
 * A direct change's result: the entry as it now stands, and whether it waits in the outbox for a connection.
 */
data class Saved(
  val entry: LibraryEntry,
  val offline: Boolean,
)

/**
 * Whether a failed request may well work later: no connection (any IOException, which includes timeouts) or MAL
 * having trouble (5xx, rate limiting). Anything else is MAL refusing this particular change.
 */
internal fun Throwable.isTransient(): Boolean =
  when (this) {
    is HttpException -> code() >= 500 || code() == 429
    is IOException -> true
    else -> false
  }

/**
 * A change made in an edit sheet. Rewatching only exists for completed shows (as on MAL), so any other status drops
 * it; [timesRewatched] is MAL's "Total times re-watched".
 */
data class ListEdit(
  val status: WatchStatus,
  val score: Int,
  val episodesWatched: Int,
  val rewatching: Boolean = false,
  val timesRewatched: Int = 0,
)

internal fun LibraryEntry.edited(edit: ListEdit) =
  copy(
    status = edit.status.api,
    score = edit.score,
    episodesWatched = edit.episodesWatched,
    isRewatching = edit.rewatching && edit.status == WatchStatus.Completed,
    timesRewatched = edit.timesRewatched.coerceAtLeast(0),
  )

/**
 * The fields MAL's PATCH my_list_status takes for an entry; dates only when set (an empty one would clear it).
 */
internal fun LibraryEntry.patchFields(): Map<String, String> =
  buildMap {
    put("status", status)
    put("score", score.toString())
    put("num_watched_episodes", episodesWatched.toString())
    put("is_rewatching", isRewatching.toString())
    put("num_times_rewatched", timesRewatched.toString())
    startDate?.let { put("start_date", it) }
    finishDate?.let { put("finish_date", it) }
  }
