package io.github.amad3v.faharis.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.core.describe
import io.github.amad3v.faharis.data.CardPage
import io.github.amad3v.faharis.data.DiscoverFeed
import io.github.amad3v.faharis.data.DiscoverRepository
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.model.AnimeCard
import io.github.amad3v.faharis.model.AnimeSeason
import io.github.amad3v.faharis.model.SeasonName
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.ui.components.AnimeCardItem
import io.github.amad3v.faharis.ui.components.EmptyState
import io.github.amad3v.faharis.ui.components.shimmer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs

data class DiscoverState(
  val feed: DiscoverFeed = DiscoverFeed.Seasonal,
  /**
   * The season [DiscoverFeed.Seasonal] shows.
   */
  val season: AnimeSeason = AnimeSeason.current(),
  val query: String = "",
  val items: List<AnimeCard> = emptyList(),
  /**
   * How many cards were loaded from MAL; more than [items] when anime on the list are hidden.
   */
  val loadedCount: Int = 0,
  /**
   * Leave out anime already on the user's list.
   */
  val hideListed: Boolean = false,
  val nextOffset: Int? = 0,
  val loading: Boolean = false,
  /**
   * Pull-to-refresh: the first page is being fetched again while the current one stays on screen.
   */
  val refreshing: Boolean = false,
  val error: String? = null,
) {
  val searching: Boolean get() = query.trim().length >= MIN_QUERY

  companion object {
    const val MIN_QUERY = 3
  }
}

@HiltViewModel
class DiscoverViewModel
  @Inject
  constructor(
    private val repo: DiscoverRepository,
    private val library: LibraryRepository,
    private val messages: AppMessages,
    private val settings: SettingsRepository,
    auth: AuthRepository,
  ) : ViewModel() {
    /**
     * What was loaded from MAL; [state] is this with the list badges kept current.
     */
    private val mutable = MutableStateFlow(DiscoverState())

    val loggedIn = auth.isLoggedIn.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * The loaded cards with each badge from the local list, so adding or moving an anime (from the quick-add sheet
     * or anywhere else) shows on its card at once, minus the listed ones when they are hidden (signed in only:
     * signed out there is no list). The list starts empty so the screen never waits on Room.
     */
    private val localStatuses = library.observeAll().map(::statusesById).onStart { emit(emptyMap()) }

    /**
     * Whether anime on the list are left out: the setting, when signed in (signed out there is no list).
     */
    private val hiding = combine(settings.discoverHidesListed, loggedIn) { hide, signedIn -> hide && signedIn }

    val state =
      combine(mutable, localStatuses, hiding) { s, local, hide ->
        s.copy(items = present(s.items, local, hide), loadedCount = s.items.size, hideListed = hide)
      }.stateIn(viewModelScope, SharingStarted.Eagerly, mutable.value)

    // The first page of each season seen or fetched ahead, so swiping to a season shows its covers at once.
    private val seasonPages = MutableStateFlow<Map<AnimeSeason, CardPage>>(emptyMap())
    private val prefetching = mutableSetOf<AnimeSeason>()

    /**
     * Those first pages as shown (badges, hiding), for the seasons beside the one on screen while swiping.
     */
    val seasonPreviews =
      combine(seasonPages, localStatuses, hiding) { pages, local, hide ->
        pages.mapValues { (_, page) -> present(page.items, local, hide) }
      }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun setHideListed(hide: Boolean) = settings.setDiscoverHidesListed(hide)

    /**
     * Shows [season]'s anime: at once from its first page when it was seen or fetched ahead, otherwise loaded. The
     * seasons either side are then fetched ahead, ready for the next swipe.
     */
    fun selectSeason(season: AnimeSeason) {
      val s = mutable.value
      if (season == s.season && s.feed == DiscoverFeed.Seasonal && !s.searching) return
      mutable.update { it.copy(season = season, feed = DiscoverFeed.Seasonal, query = "") }
      val cached = seasonPages.value[season]
      if (cached != null) {
        job?.cancel()
        mutable.update { it.copy(items = cached.items, nextOffset = cached.nextOffset, loading = false, error = null) }
      } else {
        reload()
      }
      prefetchAround(season)
    }

    private fun prefetchAround(season: AnimeSeason) {
      for (neighbour in listOf(season.previous(), season.next())) {
        // Nothing to fetch outside MAL's seasons; the ones ahead are fetched by lookAhead() as it finds them.
        if (neighbour < SeasonIndex.first || neighbour > newest.value) continue
        if (neighbour in seasonPages.value || !prefetching.add(neighbour)) continue
        viewModelScope.launch {
          // Only a head start: if it fails, the season loads normally when it is shown.
          runCatching { repo.feed(DiscoverFeed.Seasonal, 0, neighbour) }
            .onSuccess { page -> seasonPages.update { it + (neighbour to page) } }
          prefetching.remove(neighbour)
        }
      }
    }

    /**
     * Keeps the first page of a season just loaded or refreshed, for swiping back to it.
     */
    private fun keepSeasonPage(
      s: DiscoverState,
      page: CardPage,
    ) {
      if (s.feed == DiscoverFeed.Seasonal && !s.searching) seasonPages.update { it + (s.season to page) }
    }

    private val newest = MutableStateFlow(AnimeSeason.current())

    /**
     * The newest season MAL has a page for: the seasons in Discover end there. It starts at the current season and
     * grows as [lookAhead] finds the ones after it.
     */
    val newestSeason: StateFlow<AnimeSeason> = newest.asStateFlow()
    private var newestSettled = false
    private var lookAheadJob: Job? = null

    /**
     * Finds the newest season by loading the ones after the current season until MAL says "not found", keeping
     * each page found for swiping to it. Tried again on retry and refresh if it was cut short (offline).
     */
    private fun lookAhead() {
      if (newestSettled || lookAheadJob?.isActive == true) return
      lookAheadJob =
        viewModelScope.launch {
          val found =
            findNewestSeason(newest.value, MAX_SEASONS_AHEAD) { season ->
              val page = repo.feed(DiscoverFeed.Seasonal, 0, season)
              seasonPages.update { it + (season to page) }
              newest.update { maxOf(it, season) }
            }
          newestSettled = found.settled
        }
    }

    private var job: Job? = null

    init {
      reload()
      prefetchAround(mutable.value.season)
      lookAhead()
    }

    fun selectFeed(feed: DiscoverFeed) {
      if (feed == mutable.value.feed && !mutable.value.searching) return
      mutable.update { it.copy(feed = feed, query = "") }
      reload()
    }

    fun setQuery(query: String) {
      val wasSearching = mutable.value.searching
      mutable.update { it.copy(query = query) }
      if (mutable.value.searching || wasSearching) reload(debounceMs = 400)
    }

    fun retry() {
      lookAhead()
      reload()
    }

    /**
     * Fetches the first page again; what is on screen stays until the new page replaces it.
     */
    fun refresh() {
      if (mutable.value.refreshing) return
      lookAhead()
      job?.cancel()
      job =
        viewModelScope.launch {
          val s = mutable.value
          mutable.update { it.copy(refreshing = true) }
          try {
            val page = if (s.searching) repo.search(s.query.trim(), 0) else repo.feed(s.feed, 0, s.season)
            keepSeasonPage(s, page)
            mutable.update {
              it.copy(items = page.items.distinctBy(AnimeCard::id), nextOffset = page.nextOffset, loading = false, error = null)
            }
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            // With covers on screen, keep them and say so; with none, the empty state offers a retry.
            if (mutable.value.items.isEmpty()) {
              mutable.update { it.copy(loading = false, error = describe(e)) }
            } else {
              messages.error("Couldn't refresh", e)
            }
          } finally {
            mutable.update { it.copy(refreshing = false) }
          }
        }
    }

    /**
     * After a failed next page: try that page again, keeping what is loaded.
     */
    fun retryMore() {
      mutable.update { it.copy(error = null) }
      loadMore()
    }

    /**
     * Puts [card] on the list under [status], or moves it there, then says so; a new entry can be taken back with
     * Undo (a move can't: removing would lose more than the move changed).
     */
    fun setStatus(
      card: AnimeCard,
      status: WatchStatus,
    ) {
      viewModelScope.launch {
        var existing: LibraryEntry? = null
        var offline = false
        try {
          existing = library.observeEntry(card.id).first()
          // MAL says it is listed but the local copy hasn't caught up (changed elsewhere since the last sync):
          // add() would start from a blank entry and reset MAL's score and progress, so fetch the list first.
          if (existing == null && card.myStatus != null) {
            library.sync(force = true)
            existing = library.observeEntry(card.id).first()
          }
          if (existing?.status == status.api) return@launch
          offline = library.add(card, status).offline
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Worded after what the sheet offered: "Add to your list" or "Move to".
          messages.error(if (card.myStatus == null) "Couldn't add" else "Couldn't move", e)
          return@launch
        }
        val text = quickAddMessage(wasOnList = existing != null, status) + if (offline) " · sent to MAL when you're back online" else ""
        if (existing != null) messages.show(text) else messages.show(text, "Undo") { undoAdd(card.id) }
      }
    }

    private fun undoAdd(animeId: Int) {
      viewModelScope.launch {
        try {
          library.remove(animeId)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          messages.error("Couldn't undo", e)
        }
      }
    }

    fun loadMore() {
      val s = mutable.value
      if (s.loading || s.nextOffset == null || s.error != null || job?.isActive == true) return
      job = viewModelScope.launch { fetch(s.nextOffset) }
    }

    private fun reload(debounceMs: Long = 0) {
      job?.cancel()
      mutable.update { it.copy(items = emptyList(), nextOffset = 0, error = null, loading = true) }
      job =
        viewModelScope.launch {
          delay(debounceMs)
          fetch(0)
        }
    }

    private suspend fun fetch(offset: Int) {
      val s = mutable.value
      mutable.update { it.copy(loading = true, error = null) }
      try {
        val page: CardPage =
          if (s.searching) repo.search(s.query.trim(), offset) else repo.feed(s.feed, offset, s.season)
        if (offset == 0) keepSeasonPage(s, page)
        mutable.update {
          // Rankings can repeat an id across page boundaries; keep the first.
          val merged = (it.items + page.items).distinctBy(AnimeCard::id)
          it.copy(items = merged, nextOffset = page.nextOffset, loading = false)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        // A season past the newest one (reached before looking ahead had finished): the seasons now end before it,
        // and the pager, shrinking to match, settles on the newest one.
        if (s.feed == DiscoverFeed.Seasonal && !s.searching && e.isNotFound() && s.season > AnimeSeason.current()) {
          newest.value = minOf(newest.value, s.season.previous())
          newestSettled = true
        }
        mutable.update { it.copy(loading = false, error = describe(e)) }
      }
    }
  }

@Composable
fun DiscoverScreen(
  onOpenAnime: (Int) -> Unit,
  vm: DiscoverViewModel = hiltViewModel(),
) {
  val state by vm.state.collectAsStateWithLifecycle()
  val loggedIn by vm.loggedIn.collectAsStateWithLifecycle()
  // The id, not the card: the sheet then follows the card's live status, and closes if a reload drops it.
  var quickAddId by rememberSaveable { mutableStateOf<Int?>(null) }
  val quickAddCard = quickAddId?.let { id -> state.items.firstOrNull { it.id == id } }
  val focus = LocalFocusManager.current
  val grid = rememberLazyGridState()

  val nearEnd by remember {
    derivedStateOf {
      val info = grid.layoutInfo
      info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 8
    }
  }
  LaunchedEffect(nearEnd, state.loadedCount) { if (nearEnd) vm.loadMore() }
  // Every card of the pages so far is on the list and hidden: nothing on screen to scroll to the end of, so fetch on.
  val allHidden = state.items.isEmpty() && state.loadedCount > 0 && !state.loading && state.error == null
  LaunchedEffect(allHidden, state.loadedCount) { if (allHidden) vm.loadMore() }
  LaunchedEffect(state.feed, state.searching, state.season) { grid.scrollToItem(0) }

  // The seasonal feed is a pager of seasons: swipe sideways for the season before or after. It settles on a page,
  // then that season becomes the one shown; the arrows and "back to" move the pager the same way.
  // The pages end at the newest season MAL has, so a swipe (or the arrow) can't go past it.
  val newest by vm.newestSeason.collectAsStateWithLifecycle()
  val seasonCount = SeasonIndex.of(newest) + 1
  val seasonPager = rememberPagerState(initialPage = SeasonIndex.of(state.season)) { seasonCount }
  val scope = rememberCoroutineScope()
  LaunchedEffect(seasonPager) { snapshotFlow { seasonPager.settledPage }.collect { vm.selectSeason(SeasonIndex.at(it)) } }
  LaunchedEffect(state.season) {
    val page = SeasonIndex.of(state.season)
    if (seasonPager.currentPage != page && !seasonPager.isScrollInProgress) seasonPager.scrollToPage(page)
  }
  val goToSeason: (Int) -> Unit = { page ->
    scope.launch {
      // A short hop slides; a long one (back to now from years away) jumps.
      if (abs(page - seasonPager.currentPage) <= 2) {
        seasonPager.animateScrollToPage(page)
      } else {
        seasonPager.scrollToPage(page)
      }
    }
  }
  val seasonPreviews by vm.seasonPreviews.collectAsStateWithLifecycle()

  Scaffold(
    topBar = {
      Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        TopAppBar(
          title = { Text("Discover") },
          actions = {
            if (loggedIn) {
              IconToggleButton(checked = state.hideListed, onCheckedChange = vm::setHideListed) {
                Icon(
                  if (state.hideListed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  if (state.hideListed) "Show anime on your list" else "Hide anime on your list",
                )
              }
            }
          },
        )
        TextField(
          value = state.query,
          onValueChange = vm::setQuery,
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
          placeholder = { Text("Search anime") },
          leadingIcon = { Icon(Icons.Rounded.Search, null) },
          trailingIcon = {
            if (state.query.isNotEmpty()) {
              IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Rounded.Close, "Clear") }
            }
          },
          singleLine = true,
          shape = CircleShape,
          colors =
            TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        )
        if (!state.searching) {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(DiscoverFeed.entries.filter { !it.needsLogin || loggedIn }) { feed ->
              FilterChip(
                selected = feed == state.feed,
                onClick = { vm.selectFeed(feed) },
                label = { Text(if (feed == DiscoverFeed.Seasonal) state.season.label else feed.label) },
              )
            }
          }
          if (state.feed == DiscoverFeed.Seasonal) {
            // Follows the pager while it is dragged, not only once it settles.
            val page = seasonPager.currentPage
            SeasonBar(
              SeasonIndex.at(page),
              canGoBack = page > 0,
              canGoForward = page < seasonCount - 1,
              onMove = { by -> goToSeason((page + by).coerceIn(0, seasonCount - 1)) },
              onCurrent = { goToSeason(SeasonIndex.of(AnimeSeason.current())) },
            )
          }
        }
      }
    },
  ) { padding ->
    PullToRefreshBox(
      isRefreshing = state.refreshing,
      onRefresh = vm::refresh,
      modifier = Modifier.padding(padding).fillMaxSize(),
    ) {
      val content: @Composable BoxScope.() -> Unit = {
        FeedContent(state, grid, loggedIn, vm, onOpenAnime, onQuickAdd = { quickAddId = it })
      }
      if (state.feed == DiscoverFeed.Seasonal && !state.searching) {
        HorizontalPager(state = seasonPager, key = { it }, modifier = Modifier.fillMaxSize()) { page ->
          val season = SeasonIndex.at(page)
          Box(Modifier.fillMaxSize()) {
            if (season == state.season) {
              content()
            } else {
              SeasonPreview(seasonPreviews[season], onOpenAnime)
            }
          }
        }
      } else {
        content()
      }
    }
  }

  if (quickAddCard != null && loggedIn) {
    QuickAddSheet(
      card = quickAddCard,
      onDismiss = { quickAddId = null },
      onPick = { status -> vm.setStatus(quickAddCard, status) },
      onOpenDetails = { onOpenAnime(quickAddCard.id) },
    )
  }
}

/**
 * The season Discover shows, with arrows to the one before and after (off at either end: MAL's oldest season and
 * its newest); when it isn't the current season, a tap on its name goes back to the current one.
 */
@Composable
private fun SeasonBar(
  season: AnimeSeason,
  canGoBack: Boolean,
  canGoForward: Boolean,
  onMove: (Int) -> Unit,
  onCurrent: () -> Unit,
) {
  val current = AnimeSeason.current()
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    IconButton(onClick = { onMove(-1) }, enabled = canGoBack) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous season") }
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(season.label, style = MaterialTheme.typography.titleMedium)
      val relation =
        when (season) {
          current -> "This season"
          current.next() -> "Next season"
          current.previous() -> "Last season"
          else -> null
        }
      if (season == current) {
        Text(relation!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      } else {
        TextButton(
          onClick = onCurrent,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(24.dp),
        ) {
          Text(
            listOfNotNull(relation, "back to ${current.label}").joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
    IconButton(onClick = { onMove(1) }, enabled = canGoForward) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next season") }
  }
}

/**
 * The feed or search results on screen: the grid with its paging, or why there is nothing to show.
 */
@Composable
private fun BoxScope.FeedContent(
  state: DiscoverState,
  grid: LazyGridState,
  loggedIn: Boolean,
  vm: DiscoverViewModel,
  onOpenAnime: (Int) -> Unit,
  onQuickAdd: (Int) -> Unit,
) {
  when {
    state.items.isEmpty() && state.error != null ->
      EmptyState(Icons.Rounded.CloudOff, "Couldn't load", state.error!!, action = "Retry", onAction = vm::retry)
    state.items.isEmpty() && state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
    state.items.isEmpty() && state.searching ->
      EmptyState(Icons.Rounded.SearchOff, "No results", "Nothing on MAL matches “${state.query.trim()}”.")
    state.items.isEmpty() && state.query.isNotBlank() ->
      EmptyState(Icons.Rounded.Search, "Keep typing", "Search needs at least ${DiscoverState.MIN_QUERY} characters.")
    state.items.isEmpty() && state.hideListed && state.loadedCount > 0 && state.nextOffset == null ->
      EmptyState(
        Icons.Rounded.VisibilityOff,
        "All on your list",
        "Everything here is already on your list.",
        action = "Show them",
        onAction = { vm.setHideListed(false) },
      )
    state.items.isEmpty() && state.hideListed && state.loadedCount > 0 ->
      CircularProgressIndicator(Modifier.align(Alignment.Center))
    else ->
      LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(state.items, key = { it.id }) { card ->
          AnimeCardItem(
            card,
            onClick = { onOpenAnime(card.id) },
            // Signed out there is no list to add to, so a long press does nothing.
            onLongClick = if (loggedIn) ({ onQuickAdd(card.id) }) else null,
            onLongClickLabel =
              when {
                !loggedIn -> null
                card.myStatus == null -> "Add to your list"
                else -> "Change list status"
              },
          )
        }
        if (state.loading || state.error != null) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
              if (state.error != null) {
                OutlinedButton(onClick = vm::retryMore) { Text("Retry") }
              } else {
                CircularProgressIndicator()
              }
            }
          }
        }
      }
  }
}

/**
 * A season beside the one shown, while the pager is dragged: its first page when fetched ahead, or placeholder
 * covers. It becomes the full feed (paging, long press) once the pager settles on it.
 */
@Composable
private fun SeasonPreview(
  cards: List<AnimeCard>?,
  onOpenAnime: (Int) -> Unit,
) {
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 112.dp),
    contentPadding = PaddingValues(12.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize(),
    userScrollEnabled = false,
  ) {
    if (cards == null) {
      items(12) { PlaceholderCard() }
    } else {
      items(cards, key = { it.id }) { card -> AnimeCardItem(card, onClick = { onOpenAnime(card.id) }) }
    }
  }
}

/**
 * A card-shaped sheen: cover and a title line.
 */
@Composable
private fun PlaceholderCard() {
  Column(Modifier.padding(4.dp)) {
    Box(
      Modifier
        .fillMaxWidth()
        .aspectRatio(225f / 318f)
        .clip(RoundedCornerShape(12.dp))
        .shimmer(),
    )
    Spacer(Modifier.height(8.dp))
    Box(
      Modifier
        .fillMaxWidth(0.8f)
        .height(14.dp)
        .clip(RoundedCornerShape(4.dp))
        .shimmer(),
    )
  }
}

/**
 * Seasons as pager pages: Winter 1917 (MAL's oldest) is page 0. The last page is the newest season MAL has, which
 * the view model finds ([DiscoverViewModel.newestSeason]).
 */
internal object SeasonIndex {
  val first = AnimeSeason(1917, SeasonName.Winter)

  fun of(season: AnimeSeason): Int = (season.index - first.index).coerceAtLeast(0)

  fun at(page: Int): AnimeSeason = AnimeSeason.at(first.index + page)
}
