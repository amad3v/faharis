package io.github.amad3v.faharis.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.di.ApplicationScope
import io.github.amad3v.faharis.model.LibraryOrder
import io.github.amad3v.faharis.model.LibrarySort
import io.github.amad3v.faharis.model.SyncAge
import io.github.amad3v.faharis.model.TitleSearch
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.episodesLabel
import io.github.amad3v.faharis.model.formatMediaType
import io.github.amad3v.faharis.model.formatScore
import io.github.amad3v.faharis.model.preferredTitle
import io.github.amad3v.faharis.ui.components.Cover
import io.github.amad3v.faharis.ui.components.EmptyState
import io.github.amad3v.faharis.ui.shownTitle
import io.github.amad3v.faharis.ui.signin.SignInEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * My Anime as shown: each status's entries, and the sort and filter they were arranged by. The [order] travels with
 * the data so a page can start a new arrangement from the top exactly when that arrangement arrives.
 */
data class LibraryView(
  val groups: Map<WatchStatus, List<LibraryEntry>>,
  val order: String,
)

/**
 * A list entry with its titles pre-normalized for filtering.
 */
private class Searchable(
  val entry: LibraryEntry,
  val key: String,
)

@HiltViewModel
class LibraryViewModel
  @Inject
  constructor(
    private val auth: AuthRepository,
    private val library: LibraryRepository,
    private val messages: AppMessages,
    private val settings: SettingsRepository,
    @ApplicationScope private val appScope: CoroutineScope,
  ) : ViewModel() {
    val loggedIn = auth.isLoggedIn.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val selectedStatus = MutableStateFlow(WatchStatus.Watching)
    val selected = selectedStatus.asStateFlow()

    private val query = MutableStateFlow("")
    val filter = query.asStateFlow()

    // Normalized once per database change, not once per keystroke.
    private val searchable =
      library.observeAll().map { all -> all.map { Searchable(it, TitleSearch.key(it.title, it.titleEn)) } }

    val sort = settings.librarySort
    val ascending = settings.librarySortAscending

    fun setSort(by: LibrarySort) = settings.setLibrarySort(by)

    fun setAscending(value: Boolean) = settings.setLibrarySortAscending(value)

    /**
     * What the filter leaves, in the chosen order, split by status (each pager page shows one). Null until the
     * database has answered once, so nothing flashes "empty" on the way in.
     */
    val view: StateFlow<LibraryView?> =
      combine(searchable, query, sort, ascending, settings.titleLanguage) { all, q, by, asc, language ->
        val words = TitleSearch.words(q)
        val matching =
          if (words.isEmpty()) {
            all.map { it.entry }
          } else {
            all.filter { TitleSearch.matches(it.key, words) }.map { it.entry }
          }
        // A rewatch stays Completed on MAL but is being watched: MAL's own list shows it under Watching.
        val grouped =
          LibraryOrder.sort(matching, by, asc, language).groupBy {
            if (it.isRewatching) WatchStatus.Watching.api else it.status
          }
        LibraryView(WatchStatus.entries.associateWith { grouped[it.api].orEmpty() }, order = "$by/$asc/${words.joinToString(" ")}")
      }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val refreshingState = MutableStateFlow(false)
    val refreshing = refreshingState.asStateFlow()

    /**
     * When the list was last downloaded from MAL, for "Synced 5 min ago".
     */
    val lastSynced = library.lastSynced

    /**
     * Entries changed offline and not sent to MAL yet.
     */
    val waiting = library.waiting.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
      viewModelScope.launch { auth.isLoggedIn.filter { it }.collect { sync(force = false) } }
    }

    fun select(status: WatchStatus) {
      selectedStatus.value = status
    }

    fun setFilter(text: String) {
      query.value = text
    }

    fun refresh() = viewModelScope.launch { sync(force = true) }

    fun beginLogin(): Uri = auth.beginLogin()

    private val finishPromptState = MutableStateFlow<FinishPrompt?>(null)

    /**
     * The "Finished it?" sheet, while it is open.
     */
    val finishPrompt = finishPromptState.asStateFlow()

    private val quickActionsState = MutableStateFlow<LibraryEntry?>(null)

    /**
     * The entry whose long-press sheet is open, if any.
     */
    val quickActions = quickActionsState.asStateFlow()

    private fun titleOf(entry: LibraryEntry) = preferredTitle(entry.title, entry.titleEn, settings.titleLanguage.value)

    /**
     * +1 with an Undo snackbar. Reaching the last known episode files the show as completed: at once when it is
     * scored (the snackbar's Undo then keeps the +1), through the finish prompt when it is not.
     */
    fun increment(entry: LibraryEntry) =
      viewModelScope.launch {
        runCatching { library.incrementEpisode(entry) }
          .onSuccess { after ->
            // An unchanged entry (gone from the list, or already at the end) has nothing to report or undo.
            if (after.episodesWatched == entry.episodesWatched) return@onSuccess
            val finished = LibraryActions.promptsFinish(entry, after)
            if (finished && !LibraryActions.doneAsksScore(after)) {
              finish(FinishPrompt(after, episodesToKeep = after.episodesWatched), score = null)
              return@onSuccess
            }
            // Shown even when the prompt opens: it waits under the sheet, so "Not now" still leaves its Undo.
            messages.show(LibraryActions.episodeMessage(after.episodesWatched, titleOf(after)), "Undo") {
              undo(after.animeId)
            }
            if (finished) {
              finishPromptState.value = FinishPrompt(after, episodesToKeep = after.episodesWatched)
            }
          }.onFailure { messages.error("Couldn't update", it) }
      }

    /**
     * The row's "Done" button: the same prompt, without a +1 to look after, for a show not scored yet; a scored
     * one is filed as completed at once, with Undo on the snackbar.
     */
    fun askFinish(entry: LibraryEntry) {
      if (LibraryActions.doneAsksScore(entry)) {
        finishPromptState.value = FinishPrompt(entry)
      } else {
        finish(FinishPrompt(entry), score = null)
      }
    }

    fun dismissFinish() {
      finishPromptState.value = null
    }

    /**
     * "Mark completed" in the prompt, with [score] picked there (0 = no score).
     */
    fun confirmFinish(score: Int) {
      val prompt = finishPromptState.value ?: return
      finishPromptState.value = null
      finish(prompt, LibraryActions.finishScore(prompt.entry.score, score))
    }

    /**
     * Files [prompt]'s show as completed, with [score] (null keeps the current one), and offers Undo.
     */
    private fun finish(
      prompt: FinishPrompt,
      score: Int?,
    ) {
      val entry = prompt.entry
      viewModelScope.launch {
        runCatching { library.markCompleted(entry, score) }
          .onSuccess {
            messages.show(LibraryActions.finishedMessage(entry, titleOf(it)), "Undo") {
              undo(entry.animeId, keepEpisodes = prompt.episodesToKeep)
            }
          }.onFailure { messages.error("Couldn't update", it) }
      }
    }

    /**
     * Takes back the staged quick changes to [animeId]. They are undone together, so undoing a completion that
     * followed a +1 still in its send delay also drops that +1; [keepEpisodes] then stages it again, so the entry
     * ends up where it was before the completion. Runs in the app scope: the snackbar can outlive this screen.
     */
    private fun undo(
      animeId: Int,
      keepEpisodes: Int? = null,
    ) {
      appScope.launch {
        if (!library.undo(animeId)) {
          messages.show("Too late to undo: already sent to MAL")
          return@launch
        }
        if (keepEpisodes == null) return@launch
        val now = library.observeEntry(animeId).first() ?: return@launch
        if (now.episodesWatched < keepEpisodes) {
          runCatching { library.incrementEpisode(now) }.onFailure { messages.error("Couldn't update", it) }
        }
      }
    }

    fun openQuickActions(entry: LibraryEntry) {
      quickActionsState.value = entry
    }

    fun dismissQuickActions() {
      quickActionsState.value = null
    }

    /**
     * "Save" in the long-press sheet: a direct change, sent to MAL at once (or queued while offline).
     */
    fun applyQuickEdit(edit: ListEdit) {
      val opened = quickActionsState.value ?: return
      quickActionsState.value = null
      viewModelScope.launch {
        // The row the sheet opened from may be a moment old; start from the entry as stored now.
        val entry = library.observeEntry(opened.animeId).first() ?: opened
        if (!LibraryActions.changes(entry, edit)) return@launch
        runCatching { library.update(entry, edit) }
          .onSuccess {
            val title = titleOf(it.entry)
            messages.show(
              if (it.offline) LibraryRepository.offlineMessage(title) else LibraryActions.editMessage(entry, edit, title),
            )
          }.onFailure { messages.error("Couldn't update", it) }
      }
    }

    private suspend fun sync(force: Boolean) {
      refreshingState.value = true
      runCatching { library.sync(force) }.onFailure { messages.error("Couldn't sync your list", it) }
      refreshingState.value = false
    }
  }

@Composable
fun LibraryScreen(
  onOpenAnime: (Int) -> Unit,
  vm: LibraryViewModel = hiltViewModel(),
) {
  val loggedIn by vm.loggedIn.collectAsStateWithLifecycle()
  val filter by vm.filter.collectAsStateWithLifecycle()
  var filtering by rememberSaveable { mutableStateOf(false) }
  val closeFilter = {
    filtering = false
    vm.setFilter("")
  }
  BackHandler(enabled = filtering, onBack = closeFilter)

  Scaffold(
    topBar = {
      if (filtering) {
        FilterBar(filter, onChange = vm::setFilter, onClose = closeFilter)
      } else {
        TopAppBar(
          title = {
            Column {
              Text("My Anime")
              if (loggedIn == true) SyncedNote(vm)
            }
          },
          actions = {
            if (loggedIn == true) {
              IconButton(onClick = { filtering = true }) { Icon(Icons.Rounded.Search, "Filter My Anime") }
              SortMenu(vm)
            }
          },
        )
      }
    },
  ) { padding ->
    when (loggedIn) {
      null -> Unit
      false ->
        SignInEntry(vm::beginLogin) { signIn ->
          EmptyState(
            icon = Icons.Rounded.VideoLibrary,
            title = "Your MyAnimeList, here",
            body = "Sign in to see your anime, track episodes and get suggestions.",
            modifier = Modifier.padding(padding),
            action = "Sign in with MyAnimeList",
            onAction = signIn,
          )
        }
      true -> LibraryContent(vm, filter, onOpenAnime, Modifier.padding(padding))
    }
  }
}

/**
 * "Synced 5 min ago" under the title, kept current while the screen is open; "Syncing…" during a sync.
 */
@Composable
private fun SyncedNote(vm: LibraryViewModel) {
  val synced by vm.lastSynced.collectAsStateWithLifecycle()
  val refreshing by vm.refreshing.collectAsStateWithLifecycle()
  val waiting by vm.waiting.collectAsStateWithLifecycle()
  val now by produceState(System.currentTimeMillis()) {
    while (true) {
      delay(30_000)
      value = System.currentTimeMillis()
    }
  }
  val status = if (refreshing) "Syncing…" else synced?.let { "Synced ${SyncAge.describe(it, now)}" }
  val queued = waiting.size.takeIf { it > 0 }?.let { "$it waiting to send" }
  val text = listOfNotNull(status, queued).joinToString(" · ").ifEmpty { return }
  Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * The order of every status's list: a field, then a direction worded for that field ("A to Z", "Highest first").
 */
@Composable
private fun SortMenu(vm: LibraryViewModel) {
  val sort by vm.sort.collectAsStateWithLifecycle()
  val ascending by vm.ascending.collectAsStateWithLifecycle()
  var open by remember { mutableStateOf(false) }
  Box {
    IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      MenuHeading("Sort by")
      LibrarySort.entries.forEach { option ->
        DropdownMenuItem(
          text = { Text(option.label) },
          leadingIcon = { CheckSlot(option == sort) },
          onClick = {
            vm.setSort(option)
            open = false
          },
        )
      }
      HorizontalDivider()
      val (up, down) = sort.directionLabels()
      listOf(true to up, false to down).forEach { (asc, label) ->
        DropdownMenuItem(
          text = { Text(label) },
          leadingIcon = { CheckSlot(asc == ascending) },
          onClick = {
            vm.setAscending(asc)
            open = false
          },
        )
      }
    }
  }
}

/**
 * Ascending and descending, in words that fit the field.
 */
private fun LibrarySort.directionLabels(): Pair<String, String> =
  when (this) {
    LibrarySort.Title -> "A to Z" to "Z to A"
    LibrarySort.LastUpdated, LibrarySort.Season -> "Oldest first" to "Newest first"
    LibrarySort.YourScore, LibrarySort.MalScore -> "Lowest first" to "Highest first"
  }

@Composable
private fun MenuHeading(text: String) {
  Text(
    text,
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
  )
}

/**
 * A tick for the chosen item, or the same empty space so the labels line up.
 */
@Composable
private fun CheckSlot(checked: Boolean) {
  if (checked) Icon(Icons.Rounded.Check, null) else Spacer(Modifier.size(24.dp))
}

/**
 * The top bar while filtering: a focused text field that narrows the list with every keystroke.
 */
@Composable
private fun FilterBar(
  text: String,
  onChange: (String) -> Unit,
  onClose: () -> Unit,
) {
  val focus = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  LaunchedEffect(Unit) { focus.requestFocus() }
  TopAppBar(
    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close filter") } },
    title = {
      TextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text("Filter My Anime") },
        singleLine = true,
        colors =
          TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
          ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
      )
    },
    actions = {
      if (text.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Clear") }
    },
  )
}

@Composable
private fun LibraryContent(
  vm: LibraryViewModel,
  filter: String,
  onOpenAnime: (Int) -> Unit,
  modifier: Modifier,
) {
  val view by vm.view.collectAsStateWithLifecycle()
  val byStatus = view?.groups
  val refreshing by vm.refreshing.collectAsStateWithLifecycle()
  val waiting by vm.waiting.collectAsStateWithLifecycle()
  val selected by vm.selected.collectAsStateWithLifecycle()
  val statuses = WatchStatus.entries
  // Swiping and tapping a tab both move the pager; the tab row follows it. The pager loops: its pages are the
  // statuses over and over, starting mid-way, so a swipe past Dropped lands on Watching and back again.
  val pager = rememberPagerState(initialPage = LOOP_START + selected.ordinal) { statuses.size * LOOPS }
  val shown = pager.currentPage % statuses.size
  val scope = rememberCoroutineScope()
  LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { vm.select(statuses[it % statuses.size]) } }
  // Each status keeps its own scroll position however many times round the pager goes (its pages differ each lap).
  // One state per arrangement: a new sort or filter starts from the top (a lazy list would otherwise keep whatever
  // item was first on screen, wherever it moved to), while coming back to the status keeps its position.
  val order = view?.order
  val listStates = statuses.map { key(it) { rememberSaveable(order, saver = LazyListState.Saver) { LazyListState() } } }

  Column(modifier.fillMaxSize()) {
    PrimaryScrollableTabRow(selectedTabIndex = shown, edgePadding = 16.dp) {
      statuses.forEachIndexed { i, status ->
        Tab(
          selected = shown == i,
          // Within the lap on screen, so the slide goes the way the tabs are laid out.
          onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - shown + i) } },
          text = { Text(byStatus?.let { "${status.label} (${it[status]?.size ?: 0})" } ?: status.label) },
        )
      }
    }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.refresh() }, modifier = Modifier.fillMaxSize()) {
      HorizontalPager(state = pager, key = { it }, modifier = Modifier.fillMaxSize()) { page ->
        val current = view
        if (current != null) {
          StatusPage(
            status = statuses[page % statuses.size],
            groups = current.groups,
            filter = filter,
            listState = listStates[page % statuses.size],
            refreshing = refreshing,
            waiting = waiting,
            onOpenAnime = onOpenAnime,
            onIncrement = vm::increment,
            onComplete = vm::askFinish,
            onLongPress = vm::openQuickActions,
          )
        }
      }
    }
  }

  val finish by vm.finishPrompt.collectAsStateWithLifecycle()
  finish?.let { FinishSheet(it.entry, onConfirm = vm::confirmFinish, onDismiss = vm::dismissFinish) }
  val quick by vm.quickActions.collectAsStateWithLifecycle()
  quick?.let { entry ->
    QuickActionsSheet(
      entry,
      onApply = vm::applyQuickEdit,
      onOpenDetails = {
        vm.dismissQuickActions()
        onOpenAnime(entry.animeId)
      },
      onDismiss = vm::dismissQuickActions,
    )
  }
}

/**
 * One status's list, or why it is empty.
 */
@Composable
private fun StatusPage(
  status: WatchStatus,
  groups: Map<WatchStatus, List<LibraryEntry>>,
  filter: String,
  listState: LazyListState,
  refreshing: Boolean,
  waiting: Set<Int>,
  onOpenAnime: (Int) -> Unit,
  onIncrement: (LibraryEntry) -> Unit,
  onComplete: (LibraryEntry) -> Unit,
  onLongPress: (LibraryEntry) -> Unit,
) {
  val entries = groups[status].orEmpty()
  when {
    entries.isEmpty() && filter.isNotBlank() -> {
      val elsewhere = WatchStatus.entries.filter { it != status && groups[it].orEmpty().isNotEmpty() }
      EmptyState(
        Icons.Rounded.SearchOff,
        "No matches in ${status.label}",
        if (elsewhere.isEmpty()) {
          "Nothing on your list matches “${filter.trim()}”."
        } else {
          "Found in " + elsewhere.joinToString { "${it.label} (${groups[it].orEmpty().size})" } + "."
        },
      )
    }
    entries.isEmpty() && !refreshing ->
      EmptyState(Icons.Rounded.VideoLibrary, "Nothing here", "No anime filed under ${status.label}.")
    else ->
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(entries, key = { it.animeId }) { entry ->
          LibraryRow(
            entry = entry,
            waiting = entry.animeId in waiting,
            onClick = { onOpenAnime(entry.animeId) },
            onIncrement = { onIncrement(entry) },
            onComplete = { onComplete(entry) },
            onLongPress = { onLongPress(entry) },
            modifier = Modifier.animateItem(),
          )
        }
      }
  }
}

@Composable
private fun LibraryRow(
  entry: LibraryEntry,
  waiting: Boolean,
  onClick: () -> Unit,
  onIncrement: () -> Unit,
  onComplete: () -> Unit,
  onLongPress: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  // A long press rather than swipes for quick actions: a sideways swipe on a row would fight the status pager.
  // combinedClickable gives the long press its own HapticFeedbackType.LongPress buzz.
  Row(
    modifier
      .fillMaxWidth()
      .combinedClickable(
        onClickLabel = "Open details",
        onLongClickLabel = "Quick actions",
        onLongClick = onLongPress,
        onClick = onClick,
      ).padding(vertical = 6.dp, horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Cover(entry.pictureUrl, Modifier.width(64.dp), corner = 8)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text(entry.shownTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
      val meta =
        listOfNotNull(
          "Rewatching".takeIf { entry.isRewatching },
          formatMediaType(entry.mediaType),
          entry.season?.let { s -> "${s.replaceFirstChar(Char::titlecase)} ${entry.seasonYear}" },
          formatScore(entry.mean)?.let { "MAL $it" },
        )
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (waiting) {
          // Changed offline: MAL hasn't got it yet.
          Icon(
            Icons.Rounded.CloudUpload,
            "Waiting to send to MAL",
            Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(4.dp))
        }
        Text(
          meta.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
      Spacer(Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (entry.numEpisodes > 0) {
          LinearProgressIndicator(
            progress = { entry.episodesWatched.toFloat() / entry.numEpisodes },
            modifier = Modifier.weight(1f),
            strokeCap = StrokeCap.Round,
            drawStopIndicator = {},
          )
          Spacer(Modifier.width(8.dp))
        }
        Text(
          "${entry.episodesWatched} / ${episodesLabel(entry.numEpisodes)}",
          style = MaterialTheme.typography.labelMedium,
        )
        if (entry.score > 0) {
          Spacer(Modifier.width(8.dp))
          Icon(Icons.Rounded.Star, null, Modifier.height(14.dp), tint = MaterialTheme.colorScheme.primary)
          Text(entry.score.toString(), style = MaterialTheme.typography.labelMedium)
        }
      }
    }
    Spacer(Modifier.width(8.dp))
    when {
      entry.looksFinished ->
        FilledTonalButton(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onComplete()
          },
          contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
          Icon(Icons.Rounded.Check, null, Modifier.height(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Done")
        }
      entry.inProgress ->
        FilledTonalIconButton(
          onClick = {
            // A light tick, not a buzz: +1 is a small, frequent step.
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onIncrement()
          },
        ) {
          Icon(Icons.Rounded.Add, "Watched one more episode")
        }
    }
  }
}

/**
 * Laps of the statuses in My Anime's looping pager: far more than anyone swipes through.
 */
private const val LOOPS = 1000

/**
 * The first page shown: Watching, half-way through the laps, with as many laps to either side.
 */
private val LOOP_START = WatchStatus.entries.size * (LOOPS / 2)
