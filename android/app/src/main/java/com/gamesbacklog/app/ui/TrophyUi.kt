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
internal fun trophyStore(): TrophyStore = (LocalContext.current.applicationContext as BacklogApp).trophies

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

/** Looks for the game's list by itself the first time it is shown; the picker stays as a fallback. */
@Composable
private fun rememberAutoFind(game: Game, missing: Boolean): Pair<Boolean, () -> Unit> {
    val store = trophyStore()
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var searching by remember(game.id) { mutableStateOf(false) }
    val run: (Boolean) -> Unit = { force ->
        if (!searching) {
            searching = true
            scope.launch {
                store.autoFind(game, repo, force)
                searching = false
            }
        }
    }
    LaunchedEffect(game.id, missing) { if (missing) run(false) }
    return searching to { run(true) }
}

/** "Troféus" card on the game screen. */
@Composable
fun GameTrophyCard(game: Game, onOpen: () -> Unit) {
    val store = trophyStore()
    val data by remember(game.id) { store.forGame(game.id) }.collectAsState(initial = null)
    var loaded by remember(game.id) { mutableStateOf(false) }
    LaunchedEffect(game.id) { store.forGame(game.id).collect { loaded = true } }
    var choosing by remember { mutableStateOf(false) }
    val (searching, retry) = rememberAutoFind(game, missing = loaded && data == null)

    SectionCard("Troféus") {
        val d = data
        if (d == null) {
            if (searching || !loaded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("  Procurando a lista de troféus…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(
                    "Não achei a lista deste jogo sozinho. Tente de novo mais tarde ou escolha a lista.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = retry, modifier = Modifier.weight(1f)) { Text("Tentar de novo") }
                    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                        Text("  Escolher")
                    }
                }
            }
        } else {
            TrophyProgress(d)
            Spacer(Modifier.height(10.dp))
            TrophyCounts(d)
            PlatinumDifficultyLine(d)
            val recent = d.trophies.filter { it.earned }.maxByOrNull { it.earnedAt ?: 0 }
            recent?.let {
                Text(
                    "Último: ${it.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(18.dp))
                Text("  Marcar troféus")
            }
        }
    }

    if (choosing) TrophyListPicker(game, onDismiss = { choosing = false }, onChosen = { choosing = false; onOpen() })
}

/** One line for a game card: "🏆 12/45" with a thin bar; nothing while the game has no list. */
@Composable
fun TrophyLine(gameId: Long, modifier: Modifier = Modifier) {
    val store = trophyStore()
    val data by remember(gameId) { store.forGame(gameId) }.collectAsState(initial = null)
    val d = data ?: return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.EmojiEvents, null, tint = trophyColor(TrophyType.GOLD), modifier = Modifier.size(16.dp))
        Text(" ${d.earned}/${d.total}", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.size(8.dp))
        LinearProgressIndicator(progress = { d.percent / 100f }, modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape))
    }
}

/**
 * After a session: what you got and where you stopped, in one optional sheet. Missing trophies come
 * easiest first, with a search; nothing is required.
 */
@Composable
fun SessionEndSheet(game: Game, onDismiss: () -> Unit) {
    val store = trophyStore()
    val scope = rememberCoroutineScope()
    val data by remember(game.id) { store.forGame(game.id) }.collectAsState(initial = null)
    val diary = (LocalContext.current.applicationContext as BacklogApp).diary
    val note by remember(game.id) { diary.note(game.id) }.collectAsState(initial = null)
    var text by remember(note) { mutableStateOf(note?.text.orEmpty()) }
    var query by remember { mutableStateOf("") }
    val sessionStart = remember { System.currentTimeMillis() - 1 }

    ModalBottomSheet(onDismissRequest = {
        if (text.trim() != note?.text.orEmpty()) scope.launch { diary.setNote(game.id, text) }
        onDismiss()
    }) {
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("Fim da sessão", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(game.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Onde parei? (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val d = data
            if (d != null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("Pegou algum troféu?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar troféu") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
                val q = query.trim().lowercase()
                // Marked during this sheet stay visible, so a wrong tap can be undone.
                val shown = d.trophies
                    .filter { !it.earned || (it.earnedAt ?: 0) >= sessionStart }
                    .filter { q.isEmpty() || q in it.name.lowercase() || q in it.description.lowercase() }
                    .sortedByDescending { it.rarity ?: -1.0 }
                    .take(if (q.isEmpty()) 25 else 60)
                items(shown, key = { it.id }) { t ->
                    TrophyRow(t, game.title, game.platform) { earned -> scope.launch { store.setEarned(t, earned, game.id) } }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = {
                        scope.launch { diary.setNote(game.id, text) }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Pronto") }
            }
        }
    }
}

/** Searches Exophase for the game's lists (PS4, PS5, regions, Steam...) and lets the user pick one. */
@Composable
fun TrophyListPicker(game: Game, onDismiss: () -> Unit, onChosen: () -> Unit) {
    val store = trophyStore()
    val repo = LocalRepository.current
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
            runCatching { store.search(q, game, repo) }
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
                    "Nenhuma lista encontrada para \"$searched\" em ${game.platform}. Tente outro nome, como o título em inglês, " +
                        "ou adicione um perfil extra em Ajustes → APIs e contas → PlayStation Network.",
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
            if (results?.isNotEmpty() == true && !loading) {
                Text(
                    "Não achou a versão certa (PS4, PS5)? A PSN só mostra jogos que você ou um amigo jogou online. " +
                        "Adicione um perfil extra em Ajustes → APIs e contas → PlayStation Network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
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
                game?.let { GameTrophyCard(it) {} }
            }
        } else {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        TrophyProgress(d)
                        Spacer(Modifier.height(10.dp))
                        TrophyCounts(d)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { choosing = true }, modifier = Modifier.weight(1f)) { Text("Trocar lista") }
                            OutlinedButton(onClick = { confirmRemove = true }, modifier = Modifier.weight(1f)) { Text("Remover lista") }
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                scope.launch {
                                    val r = runCatching { store.syncEarned(gameId) }
                                    snackbar.showSnackbar(
                                        r.fold(
                                            { if (it == 0) "Nada novo para marcar (PSN ou perfil da Steam em Ajustes)" else "$it marcados pelo que você ganhou online" },
                                            { it.message ?: "Não foi possível sincronizar" },
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Puxar troféus ganhos online") }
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
                TrophyRow(t, game?.title.orEmpty(), game?.platform.orEmpty()) { earned ->
                    scope.launch { store.setEarned(t, earned, gameId) }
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
private fun TrophyRow(trophy: Trophy, gameTitle: String, platform: String, onToggle: (Boolean) -> Unit) {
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
            if (!trophy.earned && gameTitle.isNotBlank()) TrophyGuideButton(gameTitle, platform, trophy.name)
            Checkbox(checked = trophy.earned, onCheckedChange = onToggle)
        }
    }
}

/** Stats: trophies marked overall and this month, and the rarest one. Hidden until there is one. */
@Composable
fun TrophyStatsCard() {
    val store = trophyStore()
    val repo = LocalRepository.current
    val earned by store.earned.collectAsState(initial = emptyList())
    val games by repo.games.collectAsState(initial = emptyList())
    if (earned.isEmpty()) return
    val monthStart = remember { java.time.LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val thisMonth = earned.count { (it.earnedAt ?: 0) >= monthStart }
    val rarest = earned.filter { it.rarity != null && it.type != TrophyType.PLATINUM }.minByOrNull { it.rarity!! }
    SectionCard("Troféus") {
        Row(Modifier.fillMaxWidth()) {
            TrophyNumber("${earned.size}", "marcados", Modifier.weight(1f))
            TrophyNumber("$thisMonth", "este mês", Modifier.weight(1f))
            TrophyNumber("${earned.count { it.type == TrophyType.PLATINUM }}", "platinas", Modifier.weight(1f))
        }
        rarest?.let { t ->
            val title = games.firstOrNull { it.id == t.gameId }?.title.orEmpty()
            Spacer(Modifier.height(12.dp))
            Text("O mais raro", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                AsyncImage(t.iconUrl, null, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentScale = ContentScale.Crop)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(t.name, fontWeight = FontWeight.Bold)
                    Text(
                        "$title · ${"%.1f".format(Locale.forLanguageTag("pt-BR"), t.rarity)}% dos jogadores",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrophyNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Share of players with the platinum (or the rarest trophy when the list has none). */
fun GameTrophies.platinumRarity(): Double? =
    trophies.firstOrNull { it.type == TrophyType.PLATINUM }?.rarity ?: trophies.mapNotNull { it.rarity }.minOrNull()

/** "Platina: 4,2% dos jogadores · 🟠 Difícil" under the trophy counts, while it isn't earned. */
@Composable
private fun PlatinumDifficultyLine(d: GameTrophies) {
    if (d.complete) return
    val rarity = d.platinumRarity() ?: return
    val difficulty = com.gamesbacklog.core.PlatinumDifficulty.of(rarity) ?: return
    val hasPlatinum = d.trophies.any { it.type == TrophyType.PLATINUM }
    Text(
        (if (hasPlatinum) "Platina: " else "100%: ") + "%.1f".format(Locale.forLanguageTag("pt-BR"), rarity) +
            "% dos jogadores · ${difficulty.emoji} ${difficulty.label}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}
