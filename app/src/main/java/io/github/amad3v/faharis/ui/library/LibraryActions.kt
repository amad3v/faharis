package io.github.amad3v.faharis.ui.library

import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.WatchStatus

/**
 * The "Finished it?" prompt for [entry]. [episodesToKeep] is set when the prompt follows a +1: that +1 may still be
 * staged when the show is marked completed, and undoing the completion would then take the +1 back with it, so the
 * undo puts it back to this many episodes.
 */
data class FinishPrompt(
  val entry: LibraryEntry,
  val episodesToKeep: Int? = null,
)

/**
 * An edit sheet's values, and what an automatic move to Completed replaced in them: [before] is null while every
 * value is the user's own. Going back below the last episode puts [before] back; any status, rewatch or times
 * rewatched the user picks afterwards clears it, so their choice is the one kept.
 */
data class SheetEdit(
  val edit: ListEdit,
  val before: ListEdit? = null,
)

/**
 * Pure decisions behind the My Anime row actions, kept apart from Compose so they can be unit-tested.
 */
internal object LibraryActions {
  /**
   * Whether a +1 that turned [before] into [after] should ask to mark the show completed: it moved the progress
   * onto the last known episode of a show still being watched (or rewatched). A +1 that changed nothing (already
   * at the end, or the entry gone) does not ask again.
   */
  fun promptsFinish(
    before: LibraryEntry,
    after: LibraryEntry,
  ): Boolean =
    after.inProgress &&
      after.numEpisodes > 0 &&
      after.episodesWatched == after.numEpisodes &&
      before.episodesWatched < after.episodesWatched

  /**
   * What the row's "Done" button does to [entry]: with a score already given, it files the show as completed right
   * away (the snackbar's Undo takes it back); without one, it opens the finish sheet to pick a score on the way.
   */
  fun doneAsksScore(entry: LibraryEntry): Boolean = entry.score <= 0

  /**
   * The +1 snackbar: "Episode 6 · Overgeared".
   */
  fun episodeMessage(
    episodesWatched: Int,
    title: String,
  ) = "Episode $episodesWatched · $title"

  /**
   * The score to pass to markCompleted: null when the user kept the one already set (so a score changed elsewhere
   * meanwhile is not overwritten), otherwise the pick, where 0 clears it.
   */
  fun finishScore(
    current: Int,
    picked: Int,
  ): Int? = picked.takeIf { it != current }

  /**
   * The score picker's starting value: the current score, or "No score".
   */
  fun initialScore(entry: LibraryEntry): Int = entry.score.coerceIn(0, 10)

  /**
   * Episodes kept within 0 and, when MAL knows it, the episode count.
   */
  fun clampEpisodes(
    value: Int,
    numEpisodes: Int,
  ): Int = if (numEpisodes > 0) value.coerceIn(0, numEpisodes) else value.coerceAtLeast(0)

  /**
   * An edit sheet after picking [status]: Completed means every known episode watched (as on MAL's own site);
   * other statuses keep the episode count as it is, and end a rewatch (only completed shows are rewatched).
   */
  fun withStatus(
    edit: ListEdit,
    status: WatchStatus,
    numEpisodes: Int,
  ): ListEdit =
    edit.copy(
      status = status,
      episodesWatched =
        if (status == WatchStatus.Completed && numEpisodes > 0 && !edit.rewatching) {
          numEpisodes
        } else {
          edit.episodesWatched
        },
      rewatching = edit.rewatching && status == WatchStatus.Completed,
    )

  /**
   * An edit sheet after setting the episodes watched to [episodes] (kept within the known count). Reaching the
   * last known episode of a show not filed as completed moves it to Completed, and the end of a
   * rewatch counts that rewatch, as MAL's site does. This is only a convenience: the user can pick any status
   * afterwards. Going back below the last episode undoes the automatic move, unless the user changed it since.
   */
  fun withEpisodes(
    sheet: SheetEdit,
    episodes: Int,
    numEpisodes: Int,
  ): SheetEdit {
    val edit = sheet.edit
    val count = clampEpisodes(episodes, numEpisodes)
    val atEnd = numEpisodes > 0 && count == numEpisodes
    return when {
      atEnd && edit.episodesWatched < numEpisodes && finishesAtEnd(edit) ->
        SheetEdit(
          edit.copy(
            status = WatchStatus.Completed,
            episodesWatched = count,
            rewatching = false,
            timesRewatched = edit.timesRewatched + if (edit.rewatching) 1 else 0,
          ),
          before = edit,
        )
      !atEnd && sheet.before != null -> SheetEdit(sheet.before.copy(score = edit.score, episodesWatched = count))
      else -> sheet.copy(edit = edit.copy(episodesWatched = count))
    }
  }

  private fun finishesAtEnd(edit: ListEdit): Boolean = edit.rewatching || edit.status != WatchStatus.Completed

  /**
   * An edit sheet after switching rewatching on or off. Starting a rewatch counts episodes from 0 again, as MAL's
   * site does; stopping one puts back every known episode. Finishing a rewatch from the +1 or Done counts it in
   * the times rewatched; here that number is the user's to set.
   */
  fun withRewatching(
    edit: ListEdit,
    rewatching: Boolean,
    numEpisodes: Int,
  ): ListEdit =
    when {
      rewatching == edit.rewatching -> edit
      rewatching -> edit.copy(status = WatchStatus.Completed, rewatching = true, episodesWatched = 0)
      else -> edit.copy(rewatching = false, episodesWatched = if (numEpisodes > 0) numEpisodes else edit.episodesWatched)
    }

  /**
   * The sheet's starting values for [entry]; an unknown status (never seen from MAL) reads as Watching.
   */
  fun initialEdit(entry: LibraryEntry): ListEdit =
    ListEdit(
      status = WatchStatus.fromApi(entry.status) ?: WatchStatus.Watching,
      score = initialScore(entry),
      episodesWatched = entry.episodesWatched,
      rewatching = entry.isRewatching,
      timesRewatched = entry.timesRewatched,
    )

  /**
   * Whether applying [edit] would change [entry] at all; an unchanged sheet sends nothing to MAL.
   */
  fun changes(
    entry: LibraryEntry,
    edit: ListEdit,
  ): Boolean =
    edit.status.api != entry.status ||
      edit.score != entry.score ||
      edit.episodesWatched != entry.episodesWatched ||
      edit.rewatching != entry.isRewatching ||
      edit.timesRewatched != entry.timesRewatched

  /**
   * The confirmation after a quick edit: a rewatch started, where it moved to, or just that it was saved.
   */
  fun editMessage(
    entry: LibraryEntry,
    edit: ListEdit,
    title: String,
  ): String =
    when {
      edit.rewatching && !entry.isRewatching -> "Rewatching · $title"
      entry.isRewatching && !edit.rewatching && edit.timesRewatched > entry.timesRewatched -> "Rewatch finished · $title"
      edit.status.api != entry.status -> "Moved to ${edit.status.label} · $title"
      else -> "Saved · $title"
    }

  /**
   * The +1 snackbar's and finish prompt's wording for a rewatch versus a first watch.
   */
  fun finishedMessage(
    entry: LibraryEntry,
    title: String,
  ): String = if (entry.isRewatching) "Rewatch finished · $title" else "Moved to Completed · $title"
}
