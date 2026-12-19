package io.github.amad3v.faharis.model

import io.github.amad3v.faharis.data.remote.AnimeDto
import java.time.LocalDate
import java.util.Locale

/**
 * The list statuses in the app's order, most interesting first: what is being watched, what is next, then what is
 * finished, paused or given up. My Anime's tabs and every status picker follow it.
 */
enum class WatchStatus(
  val api: String,
  val label: String,
) {
  Watching("watching", "Watching"),
  PlanToWatch("plan_to_watch", "Plan to watch"),
  Completed("completed", "Completed"),
  OnHold("on_hold", "On hold"),
  Dropped("dropped", "Dropped"),
  ;

  companion object {
    fun fromApi(value: String?): WatchStatus? = entries.firstOrNull { it.api == value }
  }
}

enum class SeasonName(
  val api: String,
) {
  Winter("winter"),
  Spring("spring"),
  Summer("summer"),
  Fall("fall"),
  ;

  val label: String get() = name
}

data class AnimeSeason(
  val year: Int,
  val season: SeasonName,
) : Comparable<AnimeSeason> {
  val label: String get() = "${season.label} $year"

  /**
   * Seasons counted from year 0: one apart for neighbours, so two seasons compare and subtract as numbers.
   */
  val index: Int get() = year * 4 + season.ordinal

  override fun compareTo(other: AnimeSeason): Int = index.compareTo(other.index)

  /**
   * The season after this one (Fall 2026 → Winter 2027).
   */
  fun next(): AnimeSeason = shift(1)

  fun previous(): AnimeSeason = shift(-1)

  private fun shift(by: Int): AnimeSeason = at(index + by)

  companion object {
    /**
     * The season at [index] (see [AnimeSeason.index]).
     */
    fun at(index: Int): AnimeSeason = AnimeSeason(Math.floorDiv(index, 4), SeasonName.entries[Math.floorMod(index, 4)])

    /**
     * MAL's seasons: winter Jan–Mar, spring Apr–Jun, summer Jul–Sep, fall Oct–Dec.
     */
    fun of(date: LocalDate): AnimeSeason = AnimeSeason(date.year, SeasonName.entries[(date.monthValue - 1) / 3])

    fun current(): AnimeSeason = of(LocalDate.now())
  }
}

/**
 * Which title the app shows first. MAL's main title is the original one (romaji for Japanese shows).
 */
enum class TitleLanguage(
  val label: String,
) {
  Original("Original"),
  English("English"),
}

/**
 * The English title when asked for and MAL has one (it has none for ~1 in 13 shows), else the original.
 */
fun preferredTitle(
  original: String,
  english: String?,
  language: TitleLanguage,
): String = if (language == TitleLanguage.English && !english.isNullOrBlank()) english.trim() else original

/**
 * The title not shown first, if it says something different.
 */
fun otherTitle(
  original: String,
  english: String?,
  language: TitleLanguage,
): String? {
  val shown = preferredTitle(original, english, language)
  val other = if (shown == original) english?.trim() else original
  return other?.takeIf { it.isNotBlank() && !it.equals(shown, ignoreCase = true) }
}

/**
 * What a poster card needs, from any list endpoint.
 */
data class AnimeCard(
  val id: Int,
  val title: String,
  val titleEn: String?,
  val pictureUrl: String?,
  val mean: Double?,
  val mediaType: String?,
  val numEpisodes: Int,
  val rank: Int? = null,
  val myStatus: WatchStatus? = null,
)

fun AnimeDto.toCard(rank: Int? = null) =
  AnimeCard(
    id = id,
    title = title,
    titleEn = alternativeTitles?.en,
    pictureUrl = mainPicture?.large ?: mainPicture?.medium,
    mean = mean,
    mediaType = mediaType,
    numEpisodes = numEpisodes,
    rank = rank,
    myStatus = WatchStatus.fromApi(myListStatus?.status),
  )

/**
 * "tv" -> "TV", "ona" -> "ONA", "movie" -> "Movie", "tv_special" -> "TV Special".
 */
fun formatMediaType(type: String?): String? =
  when (type) {
    null, "", "unknown" -> null
    "tv", "ova", "ona" -> type.uppercase(Locale.ROOT)
    "tv_special" -> "TV Special"
    else -> type.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) }
  }

/**
 * "currently_airing" -> "Currently airing".
 */
fun formatEnum(value: String?): String? =
  value?.takeIf { it.isNotBlank() }?.replace('_', ' ')?.replaceFirstChar { it.titlecase(Locale.ROOT) }

/**
 * Episode total, with "?" for the 0 MAL returns when it doesn't know.
 */
fun episodesLabel(total: Int): String = if (total > 0) total.toString() else "?"

/**
 * MAL's name for a score from 1 to 10, as its own site shows it; null for no score.
 */
fun scoreName(score: Int): String? =
  when (score) {
    1 -> "Appalling"
    2 -> "Horrible"
    3 -> "Very bad"
    4 -> "Bad"
    5 -> "Average"
    6 -> "Fine"
    7 -> "Good"
    8 -> "Very good"
    9 -> "Great"
    10 -> "Masterpiece"
    else -> null
  }

fun formatScore(mean: Double?): String? = mean?.let { String.format(Locale.ROOT, "%.2f", it) }
