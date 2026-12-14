package com.gamesbacklog.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.data.ReleaseTracker
import com.gamesbacklog.app.data.Upcoming
import com.gamesbacklog.core.Release
import com.gamesbacklog.core.Releases
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun releaseTracker(): ReleaseTracker = (LocalContext.current.applicationContext as BacklogApp).releases

/** Unfinished backlog games not released yet, nearest first; null while loading. */
@Composable
fun rememberUpcoming(): List<Upcoming>? {
    val tracker = releaseTracker()
    val games by LocalRepository.current.games.collectAsState(initial = null)
    val releases by tracker.releases.collectAsState()
    val list = games ?: return null
    return remember(list, releases) { tracker.upcoming(list, releases) }
}

/** Asks for the notification permission (Android 13+) once, the first time awaited games show up. */
@Composable
private fun AskNotificationsOnce() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val tracker = releaseTracker()
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !tracker.askedPermission) {
            scope.launch { tracker.markPermissionAsked() }
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** "Aguardados" block of the backlog: the nearest launches, with a link to the full list. */
@Composable
fun UpcomingSection(upcoming: List<Upcoming>, onOpenGame: (Long) -> Unit, onSeeAll: () -> Unit) {
    AskNotificationsOnce()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text("Aguardados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (upcoming.size > PREVIEW) {
                TextButton(onClick = onSeeAll) { Text("Ver todos (${upcoming.size})") }
            } else {
                Pill("${upcoming.size}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        upcoming.take(PREVIEW).forEach { u -> UpcomingCard(u) { onOpenGame(u.game.id) } }
    }
}

private const val PREVIEW = 3

@Composable
fun UpcomingScreen(onOpenGame: (Long) -> Unit) {
    val upcoming = rememberUpcoming()
    when {
        upcoming == null -> Loading(Modifier.fillMaxSize())
        upcoming.isEmpty() -> EmptyState(
            Icons.Rounded.Event,
            "Nenhum jogo aguardado",
            "Jogos do backlog que ainda não lançaram aparecem aqui, com a contagem regressiva e um aviso no dia. A data vem do IGDB: adicione um jogo anunciado (pela busca) para acompanhar.",
        ) {}
        else -> LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { NotificationsHint() }
            items(upcoming, key = { it.game.id }) { u -> UpcomingCard(u) { onOpenGame(u.game.id) } }
        }
    }
}

/** Shown when notifications are off: the launch-day notice needs them. */
@Composable
private fun NotificationsHint() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    if (granted) return
    OutlinedButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.NotificationsActive, null, Modifier.padding(end = 6.dp))
        Text("Avisar no dia do lançamento")
    }
}

@Composable
fun UpcomingCard(item: Upcoming, onClick: () -> Unit) {
    val game = item.game
    val colors = platformColors(game.platform, played = true, platinumed = false)
    val today = LocalDate.now()
    val days = Releases.daysUntil(item.release, today)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = if (days != null && days <= 7) BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game.coverUrl, Modifier.width(64.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    game.title, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    fontFamily = MaterialTheme.typography.titleMedium.fontFamily, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    game.platform + " · " + Releases.dateLabel(item.release),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Countdown(item.release, today, Modifier.padding(end = 14.dp).widthIn(min = 56.dp))
        }
        PlatformBorder(game.platform, colors, colored = true)
    }
}

/** Big day count ("23 dias"), or the period when the day is not known. */
@Composable
private fun Countdown(release: Release, today: LocalDate, modifier: Modifier = Modifier) {
    val days = Releases.daysUntil(release, today)
    val scheme = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            days == null -> {
                Icon(Icons.Rounded.Event, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
                Text(release.label ?: "Sem data", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            days <= 0L -> Text("Hoje", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = scheme.tertiary)
            else -> {
                Text("$days", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = if (days <= 7) scheme.tertiary else scheme.onSurface)
                Text(if (days == 1L) "dia" else "dias", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** True when the game (by IGDB id) has a tracked release still to come. */
@Composable
fun rememberIsAwaited(igdbId: Long?): Boolean {
    val releases by releaseTracker().releases.collectAsState()
    val release = igdbId?.let { releases[it] } ?: return false
    return Releases.isUpcoming(release, LocalDate.now())
}

/** On a game's detail page: when it launches and how long is left. */
@Composable
fun ReleaseBanner(igdbId: Long?) {
    val releases by releaseTracker().releases.collectAsState()
    val release = igdbId?.let { releases[it] } ?: return
    val today = LocalDate.now()
    if (!Releases.isUpcoming(release, today)) return
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Event, null, Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(Releases.countdown(release, today), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Lançamento: " + Releases.dateLabel(release) + if (release.exact) ". Você recebe um aviso no dia." else ".",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
