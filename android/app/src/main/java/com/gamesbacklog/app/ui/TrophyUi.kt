@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.data.GameTrophies
import com.gamesbacklog.app.data.Trophy
import com.gamesbacklog.app.data.TrophyStore
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.TrophyList
import com.gamesbacklog.core.TrophyType
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun trophyStore(): TrophyStore = (LocalContext.current.applicationContext as BacklogApp).trophies

fun trophyColor(type: TrophyType?): Color = when (type) {
    TrophyType.PLATINUM -> Color(0xFFB9D7EA)
    TrophyType.GOLD -> Color(0xFFE5B73B)
    TrophyType.SILVER -> Color(0xFFC0C4CC)
    TrophyType.BRONZE -> Color(0xFFCD7F4E)
    null -> Color(0xFF8E9099)
}

/** Marks the game as Platinado when the last missing trophy gets marked here, and says so. */
@Composable
private fun rememberCompletionWatcher(gameId: Long): (GameTrophies?) -> Unit {
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var previous by remember { mutableStateOf<Int?>(null) }
    return { data ->
        val before = previous
        previous = data?.earned
        if (data != null && data.complete && before != null && before < data.earned) scope.launch {
            val game = repo.allGames().firstOrNull { it.id == gameId } ?: return@launch
            if (!game.platinumed) {
                repo.update(game.withStatus(PlayStatus.PLATINUM))
                snackbar.showSnackbar("Todos os troféus! \"${game.title}\" agora está como Platinado 🏆")
            }
        }
    }
}

@Composable
fun TrophyCounts(data: GameTrophies, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TrophyType.entries.forEach { t ->
            val total = data.count(t)
            if (total > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, t.label, tint = trophyColor(t), modifier = Modifier.size(18.dp))
                    Text(" ${data.earned(t)}/$total", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun TrophyProgress(data: GameTrophies) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${data.percent}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${data.earned} de ${data.total} conquistados", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { data.percent / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape))
        }
    }
}

/** "Troféus" card on the game screen. */
@Composable
fun GameTrophyCard(game: Game, onOpen: () -> Unit) {
    val store = trophyStore()
    val data by remember(game.id) { store.forGame(game.id) }.collectAsState(initial = null)
    var choosing by remember { mutableStateOf(false) }

    SectionCard("Troféus") {
        val d = data
        if (d == null) {
            Text(
                "Puxe a lista de troféus do jogo e marque os que você pegou, mesmo jogando offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                Text("  Buscar lista de troféus")
            }
        } else {
            TrophyProgress(d)
            Spacer(Modifier.height(10.dp))
            TrophyCounts(d)
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(18.dp))
                Text("  Marcar troféus")
            }
        }
    }

    if (choosing) TrophyListPicker(game, onDismiss = { choosing = false }, onChosen = { choosing = false; onOpen() })
}

/** Searches Exophase for the game's lists (PS4, PS5, regions, Steam...) and lets the user pick one. */
@Composable
fun TrophyListPicker(game: Game, onDismiss: () -> Unit, onChosen: () -> Unit) {
    val store = trophyStore()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(game.title) }
    var results by remember { mutableStateOf<List<TrophyList>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf("") }

    fun search() {
        val q = query.trim().ifBlank { return }
        searched = q
        loading = true
        error = null
        scope.launch {
            runCatching { store.search(q, game.platform) }
                .onSuccess { results = it }
                .onFailure { error = it.message ?: "Não foi possível buscar." }
            loading = false
        }
    }
    LaunchedEffect(Unit) { search() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("Escolha a lista de troféus", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Cada versão (PS4, PS5, região, Steam) tem a sua. Os que você já marcou continuam marcados se trocar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, label = { Text("Nome do jogo") })
                IconButton(onClick = ::search) { Icon(Icons.Rounded.Search, "Buscar") }
            }
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 12.dp))
                results?.isEmpty() == true -> Text(
                    "Nenhuma lista encontrada para \"$searched\" em ${game.platform}. Tente outro nome, como o título em inglês.",
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                else -> LazyColumn(Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results.orEmpty(), key = { it.url }) { list ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !loading) {
                                loading = true
                                scope.launch {
                                    runCatching { store.choose(game.id, list) }
                                        .onSuccess { onChosen() }
                                        .onFailure { error = it.message ?: "Não foi possível baixar a lista." }
                                    loading = false
                                }
                            },
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = list.iconUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(list.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${list.platforms.joinToString(" / ").ifBlank { list.environment }} · ${list.total} ${if (list.environment == "psn") "troféus" else "conquistas"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private enum class TrophyFilter(val label: String) { MISSING("Faltam"), EARNED("Pegos"), ALL("Todos") }

private val earnedDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

/** Full list of a game's trophies, to mark by hand. Missing ones come easiest (most common) first. */
@Composable
fun TrophyScreen(gameId: Long) {
    val store = trophyStore()
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val data by remember(gameId) { store.forGame(gameId) }.collectAsState(initial = null)
    val game by remember(gameId) { repo.game(gameId) }.collectAsState(initial = null)
    var filter by remember { mutableStateOf(TrophyFilter.MISSING) }
    var menu by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val watchCompletion = rememberCompletionWatcher(gameId)
    LaunchedEffect(data?.earned, data?.total) { watchCompletion(data) }

    val d = data
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(game?.title.orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    d?.let {
                        Text(
                            "${it.list.title} · ${it.list.platform}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Trocar lista") }, onClick = { menu = false; choosing = true })
                        if (d != null) {
                            DropdownMenuItem(text = { Text("Atualizar lista") }, onClick = {
                                menu = false
                                scope.launch {
                                    val r = runCatching { store.refresh(d.list) }
                                    snackbar.showSnackbar(if (r.isSuccess) "Lista atualizada" else r.exceptionOrNull()?.message ?: "Falhou")
                                }
                            })
                            DropdownMenuItem(text = { Text("Marcar todos") }, onClick = { menu = false; confirmAll = true })
                            DropdownMenuItem(text = { Text("Remover lista") }, onClick = { menu = false; confirmRemove = true })
                        }
                    }
                }
            }
        }
        if (d == null) {
            item {
                Text("Este jogo ainda não tem lista de troféus.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { choosing = true }) { Text("Buscar lista de troféus") }
            }
        } else {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        TrophyProgress(d)
                        Spacer(Modifier.height(10.dp))
                        TrophyCounts(d)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrophyFilter.entries.forEach { f ->
                        val n = when (f) {
                            TrophyFilter.MISSING -> d.total - d.earned
                            TrophyFilter.EARNED -> d.earned
                            TrophyFilter.ALL -> d.total
                        }
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text("${f.label} · $n") })
                    }
                }
            }
            val shown = when (filter) {
                TrophyFilter.MISSING -> d.trophies.filter { !it.earned }.sortedByDescending { it.rarity ?: -1.0 }
                TrophyFilter.EARNED -> d.trophies.filter { it.earned }.sortedByDescending { it.earnedAt }
                TrophyFilter.ALL -> d.trophies
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (filter == TrophyFilter.MISSING) "Nada faltando. Parabéns! 🏆" else "Nenhum troféu marcado ainda. Toque num troféu para marcar.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { t ->
                TrophyRow(t) { earned ->
                    scope.launch { store.setEarned(t, earned) }
                }
            }
        }
    }

    val g = game
    if (choosing && g != null) TrophyListPicker(g, onDismiss = { choosing = false }, onChosen = { choosing = false })
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Marcar todos?") },
            text = { Text("Todos os troféus que faltam ficam como conquistados hoje.") },
            confirmButton = { TextButton(onClick = { confirmAll = false; scope.launch { store.earnAll(gameId) } }) { Text("Marcar todos") } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancelar") } },
        )
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remover lista?") },
            text = { Text("A lista e as marcações deste jogo são apagadas.") },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; scope.launch { store.remove(gameId) } }) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TrophyRow(trophy: Trophy, onToggle: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (trophy.earned) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = if (trophy.earned) "Desmarcar" else "Marcar como conquistado") { onToggle(!trophy.earned) },
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                AsyncImage(
                    model = trophy.iconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (trophy.earned) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .alpha(if (trophy.earned) 1f else 0.6f),
                )
                if (trophy.type != null) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        trophy.type.label,
                        tint = trophyColor(trophy.type),
                        modifier = Modifier.align(Alignment.BottomEnd).size(20.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(2.dp),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(trophy.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                if (trophy.description.isNotBlank()) {
                    Text(trophy.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val details = listOfNotNull(
                    trophy.rarity?.let { "${"%.1f".format(Locale.forLanguageTag("pt-BR"), it)}% dos jogadores" },
                    trophy.earnedAt?.let { "pego em " + Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(earnedDate) },
                )
                if (details.isNotEmpty()) {
                    Text(details.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Checkbox(checked = trophy.earned, onCheckedChange = onToggle)
        }
    }
}
