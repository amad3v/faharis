package io.github.amad3v.faharis.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.ListStatusDto
import kotlinx.coroutines.flow.Flow

/**
 * One anime on the user's MAL list: the show's summary plus the user's status for it.
 */
@Entity(tableName = "library")
data class LibraryEntry(
  @PrimaryKey val animeId: Int,
  val title: String,
  val titleEn: String?,
  val pictureUrl: String?,
  val mediaType: String?,
  val airingStatus: String?,
  val numEpisodes: Int,
  val mean: Double?,
  val seasonYear: Int?,
  val season: String?,
  val status: String,
  val score: Int,
  val episodesWatched: Int,
  /**
   * Watching a completed show again: it stays Completed on MAL, with [episodesWatched] counting the rewatch.
   */
  val isRewatching: Boolean,
  /**
   * ISO-8601 from MAL, all in +00:00, so it sorts as text.
   */
  val updatedAt: String?,
  /**
   * When the user started and finished it, yyyy-MM-dd (MAL's list dates); null until set.
   */
  val startDate: String? = null,
  val finishDate: String? = null,
  val timesRewatched: Int = 0,
  /**
   * Genre names, "|"-separated ("" until a sync fills them in).
   */
  val genres: String = "",
) {
  val genreList: List<String>
    get() = if (genres.isEmpty()) emptyList() else genres.split('|')

  /**
   * Being watched: filed under Watching, or a completed show being rewatched (MAL lists both as watching).
   */
  val inProgress: Boolean
    get() = status == "watching" || isRewatching

  /**
   * Watched every known episode but not filed as completed (whatever list it is under), or a rewatch at its end.
   */
  val looksFinished: Boolean
    get() = (status != "completed" || isRewatching) && numEpisodes > 0 && episodesWatched >= numEpisodes

  fun withListStatus(s: ListStatusDto) =
    copy(
      status = s.status ?: status,
      score = s.score,
      episodesWatched = s.episodesWatched,
      isRewatching = s.isRewatching,
      updatedAt = s.updatedAt ?: updatedAt,
      startDate = s.startDate ?: startDate,
      finishDate = s.finishDate ?: finishDate,
      timesRewatched = s.timesRewatched ?: timesRewatched,
    )

  companion object {
    fun from(
      anime: AnimeDto,
      s: ListStatusDto,
    ) = LibraryEntry(
      animeId = anime.id,
      title = anime.title,
      titleEn = anime.alternativeTitles?.en,
      pictureUrl = anime.mainPicture?.large ?: anime.mainPicture?.medium,
      mediaType = anime.mediaType,
      airingStatus = anime.status,
      numEpisodes = anime.numEpisodes,
      mean = anime.mean,
      seasonYear = anime.startSeason?.year,
      season = anime.startSeason?.season,
      status = s.status ?: "plan_to_watch",
      score = s.score,
      episodesWatched = s.episodesWatched,
      isRewatching = s.isRewatching,
      updatedAt = s.updatedAt,
      startDate = s.startDate,
      finishDate = s.finishDate,
      timesRewatched = s.timesRewatched ?: 0,
      genres = anime.genres.joinToString("|") { it.name },
    )
  }
}

@Dao
interface LibraryDao {
  /**
   * The whole list, most recently updated first: a few hundred rows, filtered and grouped in memory.
   */
  @Query("SELECT * FROM library ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<LibraryEntry>>

  @Query("SELECT * FROM library WHERE animeId = :id")
  fun observe(id: Int): Flow<LibraryEntry?>

  @Query("SELECT * FROM library WHERE animeId = :id")
  suspend fun get(id: Int): LibraryEntry?

  @Query("SELECT COUNT(*) FROM library")
  suspend fun count(): Int

  @Upsert suspend fun upsert(entry: LibraryEntry)

  @Upsert suspend fun upsertAll(entries: List<LibraryEntry>)

  @Query("DELETE FROM library WHERE animeId = :id")
  suspend fun delete(id: Int)

  @Query("DELETE FROM library")
  suspend fun clear()

  @Transaction
  suspend fun replaceAll(entries: List<LibraryEntry>) {
    clear()
    upsertAll(entries)
  }
}

/**
 * A change made without a connection, waiting to be sent: the entry as it stands in [LibraryEntry] ([delete] false)
 * or its removal. One row per anime: a later change replaces it, since sending the entry sends all of it. [seq]
 * orders the changes and tells a row apart from one queued again while it was being sent.
 */
@Entity(tableName = "outbox")
data class OutboxEntry(
  @PrimaryKey val animeId: Int,
  val delete: Boolean,
  val seq: Long,
)

@Dao
interface OutboxDao {
  @Query("SELECT * FROM outbox ORDER BY seq")
  suspend fun all(): List<OutboxEntry>

  @Query("SELECT * FROM outbox WHERE animeId = :id")
  suspend fun get(id: Int): OutboxEntry?

  @Query("SELECT animeId FROM outbox")
  fun observeIds(): Flow<List<Int>>

  @Upsert suspend fun put(entry: OutboxEntry)

  /**
   * Drops the row for [id] if it was queued no later than [seq] (a newer one stays).
   */
  @Query("DELETE FROM outbox WHERE animeId = :id AND seq <= :seq")
  suspend fun remove(
    id: Int,
    seq: Long,
  )

  @Query("DELETE FROM outbox")
  suspend fun clear()
}

// Below version 5 the database is only a cache of MAL, so the destructive fallback plus a re-sync migrates it. The
// outbox holds changes MAL hasn't seen yet: from version 5 on, a schema change needs a real migration so they
// aren't lost.
@Database(entities = [LibraryEntry::class, OutboxEntry::class], version = 5, exportSchema = false)
abstract class MalDatabase : RoomDatabase() {
  abstract fun libraryDao(): LibraryDao

  abstract fun outboxDao(): OutboxDao
}
