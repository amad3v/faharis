package io.github.amad3v.faharis.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the time of the last full list sync is kept, so "Synced 5 min ago" survives a restart.
 */
interface SyncTimeStore {
  /**
   * Epoch millis, 0 if never.
   */
  fun load(): Long

  fun save(millis: Long)
}

@Singleton
class PrefsSyncTimeStore
  @Inject
  constructor(
    @ApplicationContext context: Context,
  ) : SyncTimeStore {
    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)

    override fun load(): Long = prefs.getLong(KEY, 0L)

    override fun save(millis: Long) = prefs.edit { putLong(KEY, millis) }

    private companion object {
      const val KEY = "library_synced_at"
    }
  }

class InMemorySyncTimeStore(
  private var millis: Long = 0L,
) : SyncTimeStore {
  override fun load(): Long = millis

  override fun save(millis: Long) {
    this.millis = millis
  }
}
