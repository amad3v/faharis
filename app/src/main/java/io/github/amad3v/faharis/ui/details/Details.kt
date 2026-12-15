package io.github.amad3v.faharis.ui.details

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.core.describe
import io.github.amad3v.faharis.data.DiscoverRepository
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.ListEdit
import io.github.amad3v.faharis.data.SettingsRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.model.SeasonChain
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.episodesLabel
import io.github.amad3v.faharis.model.formatEnum
import io.github.amad3v.faharis.model.formatMediaType
import io.github.amad3v.faharis.model.formatScore
import io.github.amad3v.faharis.model.toCard
import io.github.amad3v.faharis.ui.components.AnimeCardItem
import io.github.amad3v.faharis.ui.components.Cover
import io.github.amad3v.faharis.ui.components.EmptyState
import io.github.amad3v.faharis.ui.components.RewatchSettings
import io.github.amad3v.faharis.ui.components.ScoreChips
import io.github.amad3v.faharis.ui.components.StatusChips
import io.github.amad3v.faharis.ui.components.openCustomTab
import io.github.amad3v.faharis.ui.library.LibraryActions
import io.github.amad3v.faharis.ui.secondaryTitle
import io.github.amad3v.faharis.ui.shownTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat

/**
 * What the user has for this anime: the Room copy if it is on their list, else what the details call said.
 */
data class MyStatus(
  val status: WatchStatus,
  val score: Int,
  val episodesWatched: Int,
  val rewatching: Boolean = false,
  val timesRewatched: Int = 0,
)

/**
 * The anime's series: what comes [before] it (oldest first) and [after] it, with each end still loading or not.
 */
data class SeasonsState(
  val before: List<AnimeDto> = emptyList(),
  val after: List<AnimeDto> = emptyList(),
  val loadingBefore: Boolean = false,
  val loadingAfter: Boolean = false,
) {
  val ids: Set<Int> get() = (before + after).mapTo(mutableSetOf()) { it.id }
  val isEmpty: Boolean get() = before.isEmpty() && after.isEmpty()
}

@HiltViewModel(assistedFactory = DetailsViewModel.Factory::class)
class DetailsViewModel
  @AssistedInject
  constructor(
    @Assisted val animeId: Int,
    private val discover: DiscoverRepository,
    private val library: LibraryRepository,
    private val messages: AppMessages,
    auth: AuthRepository,
    settings: SettingsRepository,
  ) : ViewModel() {
    @AssistedFactory
    interface Factory {
      fun create(animeId: Int): DetailsViewModel
    }

    private val detailsState = MutableStateFlow<AnimeDto?>(null)
    val details = detailsState.asStateFlow()
    private val errorState = MutableStateFlow<String?>(null)
    val error = errorState.asStateFlow()
    private val savingState = MutableStateFlow(false)
    val saving = savingState.asStateFlow()
    private val refreshingState = MutableStateFlow(false)

    /**
     * Pull-to-refresh: the page stays as it is while it loads again.
     */
    val refreshing = refreshingState.asStateFlow()

    val entry = library.observeEntry(animeId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Whether this anime's list entry was changed offline and is waiting to be sent.
     */
    val waiting = library.waiting.map { animeId in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val loggedIn = auth.isLoggedIn.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val showRecommendations = settings.showRecommendations

    init {
      load()
    }

    fun load() =
      viewModelScope.launch {
        errorState.value = null
        // The details carry the user's status as MAL has it, which also brings the local copy up to date.
        runCatching { library.refreshFrom(animeId) { discover.details(animeId) } }
          .onSuccess {
            detailsState.value = it
            walkSeasons(it)
          }.onFailure { errorState.value = describe(it) }
      }

    /**
     * Loads the page again; on failure the page stays and a message says so.
     */
    fun refresh() {
      if (refreshingState.value) return
      if (detailsState.value == null) {
        load()
        return
      }
      viewModelScope.launch {
        refreshingState.value = true
        runCatching { library.refreshFrom(animeId) { discover.details(animeId) } }
          .onSuccess {
            val seasonsChanged = it.relatedAnime != detailsState.value?.relatedAnime
            detailsState.value = it
            if (seasonsChanged) walkSeasons(it)
          }.onFailure { messages.error("Couldn't refresh", it) }
        refreshingState.value = false
      }
    }

    private val seasonsState = MutableStateFlow(SeasonsState())

    /**
     * The series around this anime, oldest first; filled in a step at a time in both directions.
     */
    val seasons = seasonsState.asStateFlow()

    /**
     * The user's status per anime id from the local list: fresher than what MAL said when the chain was fetched.
     */
    val listStatuses: StateFlow<Map<Int, WatchStatus>> =
      library
        .observeAll()
        .map { all -> all.mapNotNull { e -> WatchStatus.fromApi(e.status)?.let { e.animeId to it } }.toMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private var seasonsJob: Job? = null

    private fun walkSeasons(anime: AnimeDto) {
      seasonsJob?.cancel()
      // Only touched on the main thread (viewModelScope), so both walkers can share it.
      val visited = mutableSetOf(anime.id)
      val previous = SeasonChain.pick(anime.relatedAnime, SeasonChain.PREQUEL, visited)?.also { visited += it.id }
      val next = SeasonChain.pick(anime.relatedAnime, SeasonChain.SEQUEL, visited)?.also { visited += it.id }
      seasonsState.value =
        SeasonsState(
          before = listOfNotNull(previous),
          after = listOfNotNull(next),
          loadingBefore = previous != null,
          loadingAfter = next != null,
        )
      seasonsJob =
        viewModelScope.launch {
          launch {
            walk(
              previous,
              SeasonChain.PREQUEL,
              visited,
            ) { step -> seasonsState.update { it.copy(before = listOf(step) + it.before) } }
            seasonsState.update { it.copy(loadingBefore = false) }
          }
          launch {
            walk(next, SeasonChain.SEQUEL, visited) { step -> seasonsState.update { it.copy(after = it.after + step) } }
            seasonsState.update { it.copy(loadingAfter = false) }
          }
        }
    }

    /**
     * From [start], keeps following [relation] until the series ends, a step fails, or the safety limit.
     */
    private suspend fun walk(
      start: AnimeDto?,
      relation: String,
      visited: MutableSet<Int>,
      add: (AnimeDto) -> Unit,
    ) {
      var node = start ?: return
      repeat(SeasonChain.MAX_STEPS) {
        val step =
          try {
            discover.seriesStep(node.id)
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            return // what is shown so far stays; the rest of the chain is just missing
          }
        val following = SeasonChain.pick(step.relatedAnime, relation, visited) ?: return
        visited += following.id
        add(following)
        node = following
      }
    }

    fun myStatus(
      entry: LibraryEntry?,
      details: AnimeDto?,
    ): MyStatus? =
      entry?.let {
        MyStatus(
          WatchStatus.fromApi(it.status) ?: WatchStatus.Watching,
          it.score,
          it.episodesWatched,
          it.isRewatching,
          it.timesRewatched,
        )
      }
        ?: details?.myListStatus?.let { s ->
          WatchStatus.fromApi(s.status)?.let { MyStatus(it, s.score, s.episodesWatched, s.isRewatching, s.timesRewatched ?: 0) }
        }

    fun save(
      edit: ListEdit,
      onDone: () -> Unit,
    ) {
      val anime = detailsState.value ?: return
      viewModelScope.launch {
        savingState.value = true
        runCatching { library.update(anime, edit) }
          .onSuccess {
            messages.show(
              when {
                it.offline -> LibraryRepository.offlineMessage(it.entry.title)
                it.entry.isRewatching -> "Saved · rewatching"
                else -> "Saved to ${edit.status.label}"
              },
            )
            onDone()
          }.onFailure { messages.error("Couldn't save", it) }
        savingState.value = false
      }
    }

    fun remove(onDone: () -> Unit) =
      viewModelScope.launch {
        savingState.value = true
        runCatching { library.remove(animeId) }
          .onSuccess {
            // The details call's my_list_status is stale now.
            detailsState.value = detailsState.value?.copy(myListStatus = null)
            messages.show(
              if (it) "No connection · removed here, and from MAL when you're back online" else "Removed from your list",
            )
            onDone()
          }.onFailure { messages.error("Couldn't remove", it) }
        savingState.value = false
      }
  }

/**
 * The details of [animeId]. [onBack] is null when the details are shown beside the list on a wide window: there is
 * no screen to go back to there, so the app bar has no back arrow (system back still pops, see App.kt).
 */
@Composable
fun DetailsScreen(
  animeId: Int,
  onBack: (() -> Unit)?,
  onOpenAnime: (Int) -> Unit,
) {
  val vm =
    hiltViewModel<DetailsViewModel, DetailsViewModel.Factory>(key = "details-$animeId") { it.create(animeId) }
  val details by vm.details.collectAsStateWithLifecycle()
  val error by vm.error.collectAsStateWithLifecycle()
  val entry by vm.entry.collectAsStateWithLifecycle()
  val loggedIn by vm.loggedIn.collectAsStateWithLifecycle()
  val showRecommendations by vm.showRecommendations.collectAsStateWithLifecycle()
  val seasons by vm.seasons.collectAsStateWithLifecycle()
  val listStatuses by vm.listStatuses.collectAsStateWithLifecycle()
  val saving by vm.saving.collectAsStateWithLifecycle()
  val refreshing by vm.refreshing.collectAsStateWithLifecycle()
  val waiting by vm.waiting.collectAsStateWithLifecycle()
  var editing by rememberSaveable { mutableStateOf(false) }
  // The picture open full screen (0 = the cover), or null.
  var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
  val context = LocalContext.current

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(details?.shownTitle.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
          }
        },
        actions = {
          IconButton(onClick = { context.openCustomTab("https://myanimelist.net/anime/$animeId".toUri()) }) {
            Icon(Icons.Rounded.OpenInBrowser, "Open on MyAnimeList")
          }
        },
      )
    },
  ) { padding ->
    val anime = details
    when {
      anime == null && error != null ->
        EmptyState(Icons.Rounded.CloudOff, "Couldn't load", error!!, Modifier.padding(padding), "Retry") { vm.load() }
      anime == null -> Box(Modifier.padding(padding).fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
      else -> {
        val mine = vm.myStatus(entry, anime)
        // The bar stays above the pull indicator; the list scrolls under nothing but the content padding.
        PullToRefreshBox(
          isRefreshing = refreshing,
          onRefresh = vm::refresh,
          modifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize(),
        ) {
          DetailsContent(
            anime = anime,
            mine = mine,
            waiting = waiting,
            loggedIn = loggedIn,
            showRecommendations = showRecommendations,
            seasons = seasons,
            listStatuses = listStatuses,
            onEdit = { editing = true },
            onOpenAnime = onOpenAnime,
            onViewPicture = { viewing = it },
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
          )
        }
        viewing?.let { start ->
          PictureViewer(
            urls = anime.pictureUrls(),
            start = start,
            title = anime.shownTitle,
            onDismiss = { viewing = null },
          )
        }
        if (editing) {
          EditSheet(
            anime = anime,
            initial = mine,
            saving = saving,
            onDismiss = { editing = false },
            onSave = { edit -> vm.save(edit) { editing = false } },
            onRemove = { vm.remove { editing = false } },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsContent(
  anime: AnimeDto,
  mine: MyStatus?,
  waiting: Boolean,
  loggedIn: Boolean,
  showRecommendations: Boolean,
  seasons: SeasonsState,
  listStatuses: Map<Int, WatchStatus>,
  onEdit: () -> Unit,
  onOpenAnime: (Int) -> Unit,
  onViewPicture: (Int) -> Unit,
  contentPadding: PaddingValues,
) {
  val numbers = remember { NumberFormat.getIntegerInstance() }
  LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
    item {
      Row(Modifier.padding(16.dp)) {
        val pictures = anime.pictureUrls().size
        Box(
          Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = pictures > 0, onClickLabel = "View pictures") { onViewPicture(0) },
        ) {
          Cover(anime.mainPicture?.large ?: anime.mainPicture?.medium, Modifier.fillMaxWidth())
          // More than the cover itself: say how many, so the cover reads as a way in.
          if (pictures > 1) {
            Surface(
              Modifier.align(Alignment.BottomEnd).padding(6.dp),
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            ) {
              Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(pictures.toString(), style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
          Text(anime.shownTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
          anime.secondaryTitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Spacer(Modifier.height(8.dp))
          val facts =
            listOfNotNull(
              formatMediaType(anime.mediaType),
              "${episodesLabel(anime.numEpisodes)} eps",
              anime.startSeason?.let { "${it.season.replaceFirstChar(Char::titlecase)} ${it.year}" },
              formatEnum(anime.status),
              anime.studios.firstOrNull()?.name,
            )
          Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
      }
    }
    item {
      Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
      ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
          Stat("Score", formatScore(anime.mean) ?: "–", anime.numScoringUsers?.let { "${numbers.format(it)} users" })
          Stat("Ranked", anime.rank?.let { "#$it" } ?: "–")
          Stat("Popularity", anime.popularity?.let { "#$it" } ?: "–")
          Stat("Members", anime.numListUsers?.let { compact(it) } ?: "–")
        }
      }
    }
    if (loggedIn) {
      item { MyListCard(anime, mine, waiting, onEdit, Modifier.padding(16.dp)) }
    }
    if (!seasons.isEmpty) {
      item {
        Section("Seasons") {
          val statusOf = { a: AnimeDto -> listStatuses[a.id] ?: WatchStatus.fromApi(a.myListStatus?.status) }
          if (seasons.loadingBefore) FindingSeasons()
          seasons.before.forEach { SeasonRow(it, statusOf(it), current = false, onClick = { onOpenAnime(it.id) }) }
          SeasonRow(anime, mine?.status, current = true, onClick = {})
          seasons.after.forEach { SeasonRow(it, statusOf(it), current = false, onClick = { onOpenAnime(it.id) }) }
          if (seasons.loadingAfter) FindingSeasons()
        }
      }
    }
    if (anime.genres.isNotEmpty()) {
      item {
        FlowRow(
          Modifier.padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          anime.genres.forEach { SuggestionChip(onClick = {}, label = { Text(it.name) }) }
        }
      }
    }
    anime.synopsis?.takeIf { it.isNotBlank() }?.let { synopsis ->
      item { Section("Synopsis") { ExpandableText(synopsis) } }
    }
    val info =
      listOfNotNull(
        anime.source?.let { "Source" to formatEnum(it)!! },
        anime.startDate?.let { "Aired" to listOfNotNull(it, anime.endDate).joinToString(" → ") },
        anime.broadcast?.dayOfWeek?.let { "Broadcast" to "${formatEnum(it)} ${anime.broadcast.startTime.orEmpty()} JST".trim() },
        anime.averageEpisodeDuration?.takeIf { it > 0 }?.let { "Episode length" to "${it / 60} min" },
        anime.rating?.let { "Rating" to it.uppercase().replace('_', '-') },
        anime.studios.takeIf { it.isNotEmpty() }?.let { "Studios" to it.joinToString { s -> s.name } },
      )
    if (info.isNotEmpty()) {
      item {
        Section("Information") {
          info.forEach { (k, v) ->
            Row(Modifier.padding(vertical = 2.dp)) {
              Text(
                k,
                Modifier.width(120.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(v, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    }
    val inSeasons = seasons.ids
    val related = anime.relatedAnime.filter { it.node.id !in inSeasons }
    if (related.isNotEmpty()) {
      item {
        Carousel(
          "Related",
          related.map { it.node.toCard() to formatEnum(it.relationTypeFormatted ?: it.relationType) },
          onOpenAnime,
        )
      }
    }
    if (showRecommendations && anime.recommendations.isNotEmpty()) {
      item {
        Carousel("If you liked this", anime.recommendations.map { it.node.toCard() to null }, onOpenAnime)
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }
}

@Composable
private fun MyListCard(
  anime: AnimeDto,
  mine: MyStatus?,
  waiting: Boolean,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        if (mine == null) {
          Text("Not on your list", style = MaterialTheme.typography.titleMedium)
        } else {
          Text(
            if (mine.rewatching) "Rewatching" else mine.status.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            "Episode ${mine.episodesWatched} / ${episodesLabel(anime.numEpisodes)}",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (waiting) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CloudUpload, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.width(4.dp))
              Text(
                "Waiting to send to MAL",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (mine.timesRewatched > 0) {
            Text(
              if (mine.timesRewatched == 1) "Rewatched once" else "Rewatched ${mine.timesRewatched} times",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      if (mine != null) {
        // Same place and width scored or not, so the card doesn't shift; unscored stays blank.
        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Text("Your score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            if (mine.score > 0) mine.score.toString() else "",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Spacer(Modifier.width(8.dp))
      }
      if (mine == null) {
        Button(onClick = onEdit) {
          Icon(Icons.Rounded.Add, null)
          Spacer(Modifier.width(4.dp))
          Text("Add")
        }
      } else {
        FilledTonalButton(onClick = onEdit) {
          Icon(Icons.Rounded.Edit, null)
          Spacer(Modifier.width(4.dp))
          Text("Edit")
        }
      }
    }
  }
}

@Composable
private fun EditSheet(
  anime: AnimeDto,
  initial: MyStatus?,
  saving: Boolean,
  onDismiss: () -> Unit,
  onSave: (ListEdit) -> Unit,
  onRemove: () -> Unit,
) {
  val total = anime.numEpisodes
  var status by rememberSaveable { mutableStateOf(initial?.status ?: WatchStatus.PlanToWatch) }
  var score by rememberSaveable { mutableIntStateOf(initial?.score ?: 0) }
  var episodes by rememberSaveable { mutableIntStateOf(initial?.episodesWatched ?: 0) }
  var rewatching by rememberSaveable { mutableStateOf(initial?.rewatching ?: false) }
  var timesRewatched by rememberSaveable { mutableIntStateOf(initial?.timesRewatched ?: 0) }
  val edit = ListEdit(status, score, episodes, rewatching, timesRewatched)
  val adopt = { next: ListEdit ->
    status = next.status
    episodes = next.episodesWatched
    rewatching = next.rewatching
  }
  val scope = rememberCoroutineScope()
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(anime.shownTitle, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Status", style = MaterialTheme.typography.labelLarge)
        StatusChips(status) { adopt(LibraryActions.withStatus(edit, it, total)) }
      }

      Column {
        Text("Episodes watched", style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
          FilledTonalIconButton(onClick = { episodes = (episodes - 1).coerceAtLeast(0) }, enabled = episodes > 0) {
            Icon(Icons.Rounded.Remove, "One fewer")
          }
          Text(
            "$episodes / ${episodesLabel(total)}",
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleLarge,
          )
          FilledTonalIconButton(
            onClick = { episodes += 1 },
            enabled = total == 0 || episodes < total,
          ) { Icon(Icons.Rounded.Add, "One more") }
          if (total > 0 && episodes < total) {
            TextButton(onClick = { episodes = total }) { Text("All") }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Your score", style = MaterialTheme.typography.labelLarge)
        ScoreChips(score) { score = it }
      }

      if (status == WatchStatus.Completed) {
        RewatchSettings(
          rewatching = rewatching,
          onRewatching = { adopt(LibraryActions.withRewatching(edit, it, total)) },
          timesRewatched = timesRewatched,
          onTimesRewatched = { timesRewatched = it.coerceAtLeast(0) },
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (initial != null) {
          OutlinedButton(onClick = onRemove, enabled = !saving) {
            Icon(Icons.Rounded.Delete, null)
            Spacer(Modifier.width(4.dp))
            Text("Remove")
          }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }) { Text("Cancel") }
        Button(onClick = { onSave(edit) }, enabled = !saving) { Text(if (saving) "Saving…" else "Save") }
      }
    }
  }
}

@Composable
private fun Stat(
  label: String,
  value: String,
  sub: String? = null,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    Text(
      value,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
  }
}

@Composable
private fun Section(
  title: String,
  content: @Composable () -> Unit,
) {
  Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    content()
  }
}

@Composable
private fun ExpandableText(text: String) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  Column(Modifier.animateContentSize().clickable { expanded = !expanded }) {
    Text(
      text,
      style = MaterialTheme.typography.bodyMedium,
      maxLines = if (expanded) Int.MAX_VALUE else 6,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      if (expanded) "Show less" else "Show more",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun Carousel(
  title: String,
  cards: List<Pair<io.github.amad3v.faharis.model.AnimeCard, String?>>,
  onOpenAnime: (Int) -> Unit,
) {
  Column(Modifier.padding(vertical = 12.dp)) {
    Text(title, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      items(cards, key = { it.first.id }) { (card, relation) ->
        Column(Modifier.width(120.dp)) {
          AnimeCardItem(card, onClick = { onOpenAnime(card.id) })
          if (relation != null) {
            AssistChip(
              onClick = { onOpenAnime(card.id) },
              label = { Text(relation, maxLines = 1) },
              modifier = Modifier.padding(start = 4.dp),
            )
          }
        }
      }
    }
  }
}

private fun compact(n: Int): String =
  when {
    n >= 1_000_000 -> String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format(java.util.Locale.ROOT, "%.0fK", n / 1_000.0)
    else -> n.toString()
  }

/**
 * One entry of the Seasons list: cover, title, type, season, episodes, MAL score and the user's status. The anime
 * being viewed sits at its place in the series, tinted and marked "Now viewing", and isn't a link.
 */
@Composable
private fun SeasonRow(
  anime: AnimeDto,
  status: WatchStatus?,
  current: Boolean,
  onClick: () -> Unit,
) {
  val card = anime.toCard()
  val shape = RoundedCornerShape(12.dp)
  Row(
    Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp)
      .clip(shape)
      .then(if (current) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier.clickable(onClick = onClick))
      .padding(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Cover(card.pictureUrl, Modifier.width(48.dp), corner = 8)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      if (current) {
        Text("Now viewing", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
      }
      Text(card.shownTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
      val facts =
        listOfNotNull(
          formatMediaType(anime.mediaType),
          anime.startSeason?.let { "${it.season.replaceFirstChar(Char::titlecase)} ${it.year}" },
          anime.numEpisodes.takeIf { it > 0 }?.let { "$it eps" },
          formatScore(anime.mean)?.let { "MAL $it" },
        )
      Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (status != null) {
      Spacer(Modifier.width(8.dp))
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer,
      ) {
        Text(
          status.label,
          Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }
  }
}

/**
 * Shown at an end of the Seasons list while further entries are being looked up.
 */
@Composable
private fun FindingSeasons() {
  Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
    Spacer(Modifier.width(12.dp))
    Text("Finding more seasons…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
