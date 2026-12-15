package io.github.amad3v.faharis.model

/**
 * How long ago a sync was, in the few words a subtitle has room for.
 */
object SyncAge {
  fun describe(
    thenMillis: Long,
    nowMillis: Long,
  ): String {
    val minutes = ((nowMillis - thenMillis).coerceAtLeast(0)) / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
      minutes < 1 -> "just now"
      minutes < 60 -> "$minutes min ago"
      hours < 24 -> "$hours h ago"
      days == 1L -> "yesterday"
      else -> "$days days ago"
    }
  }
}
