package io.github.amad3v.faharis.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amad3v.faharis.core.AppMessages
import io.github.amad3v.faharis.data.DiscoverRepository
import io.github.amad3v.faharis.data.LibraryRepository
import io.github.amad3v.faharis.data.auth.AuthRepository
import io.github.amad3v.faharis.data.remote.UserDto
import io.github.amad3v.faharis.model.ListStats
import io.github.amad3v.faharis.ui.signin.SignInEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel
  @Inject
  constructor(
    private val auth: AuthRepository,
    private val repo: DiscoverRepository,
    private val messages: AppMessages,
    library: LibraryRepository,
  ) : ViewModel() {
    /**
     * Charts' figures, from the local copy of the list (so they work offline and follow every change).
     */
    val stats =
      library
        .observeAll()
        .map { ListStats.of(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val loggedIn = auth.isLoggedIn.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val userState = MutableStateFlow<UserDto?>(null)
    val user = userState.asStateFlow()
    private val refreshingState = MutableStateFlow(false)
    val refreshing = refreshingState.asStateFlow()

    init {
      viewModelScope.launch {
        auth.isLoggedIn.collect { signedIn ->
          userState.value = null
          if (signedIn) {
            runCatching { repo.me() }.onSuccess { userState.value = it }.onFailure {
              messages.error(
                "Couldn't load profile",
                it,
              )
            }
          }
        }
      }
    }

    /**
     * Pull-to-refresh: fetches the profile and statistics again, keeping the current ones on screen meanwhile.
     */
    fun refresh() {
      if (refreshingState.value || loggedIn.value != true) return
      viewModelScope.launch {
        refreshingState.value = true
        runCatching { repo.me() }.onSuccess { userState.value = it }.onFailure { messages.error("Couldn't refresh profile", it) }
        refreshingState.value = false
      }
    }

    fun beginLogin() = auth.beginLogin()

    fun logout() =
      viewModelScope.launch {
        auth.logout()
        messages.show("Signed out")
      }
  }

@Composable
fun ProfileScreen(vm: ProfileViewModel = hiltViewModel()) {
  val loggedIn by vm.loggedIn.collectAsStateWithLifecycle()
  val user by vm.user.collectAsStateWithLifecycle()
  val refreshing by vm.refreshing.collectAsStateWithLifecycle()
  val stats by vm.stats.collectAsStateWithLifecycle()

  Scaffold(topBar = { TopAppBar(title = { Text("Profile") }) }) { padding ->
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = vm::refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
      Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        when (loggedIn) {
          null -> Unit
          false -> SignInEntry(vm::beginLogin) { signIn -> SignInCard(signIn) }
          true -> {
            val u = user
            if (u == null) {
              CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(32.dp))
            } else {
              ProfileContent(u)
            }
            stats?.let {
              ScoreChart(it)
              GenreChart(it)
            }
          }
        }
        if (loggedIn == true) {
          OutlinedButton(onClick = vm::logout, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.AutoMirrored.Rounded.Logout, null)
            Spacer(Modifier.width(8.dp))
            Text("Sign out")
          }
        }
      }
    }
  }
}

@Composable
private fun SignInCard(onSignIn: () -> Unit) {
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AccountCircle, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text("Not signed in", style = MaterialTheme.typography.titleMedium)
      }
      Text(
        "Browsing works without an account. Sign in to manage your list.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Button(onClick = onSignIn) { Text("Sign in with MyAnimeList") }
    }
  }
}

@Composable
private fun ProfileContent(user: UserDto) {
  val s = user.stats
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (user.picture.isNullOrBlank()) {
        Icon(Icons.Rounded.AccountCircle, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
      } else {
        AsyncImage(user.picture, null, Modifier.size(72.dp).clip(CircleShape))
      }
      Spacer(Modifier.width(16.dp))
      Column {
        Text(user.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        user.joinedAt?.take(10)?.let {
          Text(
            "Member since $it",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    if (s != null) {
      Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
          Big("Days", String.format(Locale.ROOT, "%.1f", s.days))
          Big("Mean score", String.format(Locale.ROOT, "%.2f", s.meanScore))
          Big("Episodes", s.episodes.toString())
        }
      }
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("${s.total} entries", style = MaterialTheme.typography.titleMedium)
          val rows =
            listOf(
              "Watching" to s.watching,
              "Completed" to s.completed,
              "On hold" to s.onHold,
              "Dropped" to s.dropped,
              "Plan to watch" to s.planToWatch,
            )
          rows.forEach { (label, n) ->
            Column {
              Row {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(n.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              }
              LinearProgressIndicator(
                progress = { if (s.total > 0) n.toFloat() / s.total else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp),
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun Big(
  label: String,
  value: String,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
