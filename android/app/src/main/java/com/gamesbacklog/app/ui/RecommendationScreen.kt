@file:OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.PopularReleases
import com.gamesbacklog.core.Releases
import com.gamesbacklog.core.UpcomingGame
import kotlinx.coroutines.launch

@Composable
fun RecommendationScreen(onAdd: (String) -> Unit, onOpenConfig: () -> Unit) {
    val repo = LocalRepository.current
    val vm: RecommendationViewModel = viewModel { RecommendationViewModel(repo) }
    val state by vm.state.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var minYear by rememberSaveable { mutableStateOf("") }
    var maxYear by rememberSaveable { mutableStateOf("") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var quickAdd by androidx.compose.runtime.remember { mutableStateOf<com.gamesbacklog.core.Game?>(null) }
    var quickInfo by androidx.compose.runtime.remember { mutableStateOf<GameResult?>(null) }

    val min = minYear.toIntOrNull()
    val max = maxYear.toIntOrNull()
    val yearError = when {
        minYear.isNotEmpty() && (min == null || min !in 1950..2100) -> "Ano mínimo inválido"
        maxYear.isNotEmpty() && (max == null || max !in 1950..2100) -> "Ano máximo inválido"
        min != null && max != null && min > max -> "O ano mínimo deve ser menor que o máximo"
        else -> null
    }

    LaunchedEffect(Unit) {
        if (state.result == null && !state.loading) vm.load(null, null)
    }

    fun ignore(game: GameResult) {
        vm.ignore(game)
        scope.launch {
            val r = snackbar.showSnackbar("\"${game.name}\" não será mais recomendado", "Desfazer", duration = androidx.compose.material3.SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) vm.unignore(game)
        }
    }

    // "+ Quero jogar": adds right away with the guessed platform; the snackbar offers undo.
    fun quickAddNow(game: GameResult) {
        val platform = guessPlatform(game)
        vm.quickAdd(com.gamesbacklog.core.Game(title = game.name, coverUrl = game.coverUrl, platform = platform, igdbId = game.id)) { id ->
            scope.launch {
                if (id == null) {
                    vm.undoQuickAdd(null)
                    snackbar.showSnackbar("Não foi possível adicionar \"${game.name}\"")
                    return@launch
                }
                val r = snackbar.showSnackbar("\"${game.name}\" em Quero jogar · $platform", "Desfazer", duration = androidx.compose.material3.SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) vm.undoQuickAdd(id)
            }
        }
    }

    val result = state.result
    val tabs = listOf(
        Triple(Icons.Rounded.LocalFireDepartment, "Em alta", result?.trending.orEmpty()),
        Triple(Icons.Rounded.AutoAwesome, "Para você", result?.recommended.orEmpty()),
        Triple(Icons.Rounded.WorkspacePremium, "Aclamados", result?.acclaimed.orEmpty()),
        Triple(Icons.Rounded.VideogameAsset, "Retro", result?.retro.orEmpty()),
        Triple(Icons.Rounded.Event, "Em breve", emptyList()),
    )
    val subtitles = listOf("Populares dos últimos anos", "Escolhidos pelo seu gosto", "Os mais bem avaliados de todos os tempos", "Clássicos dos consoles antigos (até PS2, GameCube, Dreamcast, Xbox, GBA e DS) que combinam com seu gosto", "")
    var tab by rememberSaveable { mutableIntStateOf(1) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Each tab starts at the top instead of keeping the previous tab's scroll.
    LaunchedEffect(tab) { listState.scrollToItem(0) }
    val upcomingTab = tab == UpcomingTab
    LaunchedEffect(upcomingTab) { if (upcomingTab && state.upcoming == null) vm.loadUpcoming() }
    // Games already in the backlog show "Acompanhando" in the "Em breve" tab.
    val owned by repo.games.collectAsState(initial = emptyList())
    val ownedIds = androidx.compose.runtime.remember(owned) { owned.mapNotNull { it.igdbId }.toSet() }
    val ownedTitles = androidx.compose.runtime.remember(owned) { owned.map { it.title.lowercase() }.toSet() }

    // "Acompanhar": adds to the backlog, so the game joins the awaited list; the snackbar offers undo.
    fun track(item: UpcomingGame) {
        val game = item.game
        vm.track(com.gamesbacklog.core.Game(title = game.name, coverUrl = game.coverUrl, platform = guessPlatform(game), igdbId = game.id)) { id ->
            scope.launch {
                if (id == null) {
                    snackbar.showSnackbar("Não foi possível acompanhar \"${game.name}\"")
                    return@launch
                }
                val r = snackbar.showSnackbar("Acompanhando \"${game.name}\": aparece em Aguardados", "Desfazer", duration = androidx.compose.material3.SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) vm.untrack(id)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
    PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 0.dp) {
        tabs.forEachIndexed { index, (icon, label, games) ->
            Tab(
                selected = tab == index,
                onClick = { tab = index },
                icon = { Icon(icon, null) },
                text = { Text(label, maxLines = 1, softWrap = false) },
            )
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f),
    ) {
        if (upcomingTab) {
            item {
                Column {
                    Text(
                        "Os jogos que ainda vão sair e que a galera mais aguarda, pelo número de pessoas que seguem cada um no IGDB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "\"Acompanhar\" coloca o jogo em Aguardados, com contagem regressiva e aviso no dia.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (state.upcomingLoading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
                    state.upcomingError?.let { error ->
                        MessageCard(error, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                            TextButton(onClick = { vm.loadUpcoming() }) { Text("Tentar novamente") }
                        }
                    }
                }
            }
            val upcoming = state.upcoming
            if (upcoming != null && upcoming.isEmpty() && !state.upcomingLoading) {
                item { EmptyState(Icons.Rounded.Event, "Nenhum lançamento encontrado", "Tente de novo mais tarde.") }
            }
            items(upcoming.orEmpty(), key = { "up-${it.game.id}" }) { u ->
                val tracked = u.game.id?.let { it in ownedIds } == true || u.game.name.lowercase() in ownedTitles
                PopularReleaseCard(
                    u,
                    tracked = tracked,
                    onOpenSheet = {
                        quickInfo = u.game
                        quickAdd = com.gamesbacklog.core.Game(title = u.game.name, coverUrl = u.game.coverUrl, platform = guessPlatform(u.game), igdbId = u.game.id)
                    },
                    onTrack = { track(u) },
                )
            }
        } else {
        item {
            Column {
                Text(
                    subtitles[tab] + if (tab == 1) ": parecidos com seus favoritos, continuações, joias escondidas e algo diferente para variar." else ".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Dica: \"Quero jogar\" adiciona na hora; toque no card para escolher plataforma e status.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(horizontalArrangement = SpacedRow, modifier = Modifier.padding(top = 8.dp)) {
                    FilledTonalButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                        Text(if (min != null || max != null) "  Período: ${min ?: "…"}–${max ?: "…"}" else "  Período", maxLines = 1)
                    }
                    OutlinedButton(onClick = { vm.refresh(min, max) }, enabled = !state.loading) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Text("  Novas sugestões")
                    }
                }
                if (showFilters) {
                    SectionCard(null, Modifier.padding(top = 8.dp)) {
                        Row(horizontalArrangement = SpacedRow) {
                            YearField("Ano mínimo", minYear, "2010", { minYear = it }, Modifier.weight(1f))
                            YearField("Ano máximo", maxYear, "2024", { maxYear = it }, Modifier.weight(1f))
                        }
                        yearError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium) }
                        Button(
                            onClick = { showFilters = false; vm.load(min, max) },
                            enabled = yearError == null && !state.loading,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) { Text("Gerar recomendações") }
                    }
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
                state.info?.let { Text(it, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp)) }
                state.error?.let { error ->
                    MessageCard(error, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.load(min, max) }) { Text("Tentar novamente") }
                    }
                }
            }
        }

        if (result != null && result.isEmpty && !state.loading) {
            item {
                EmptyState(
                    Icons.Rounded.AutoAwesome,
                    "Ainda não conseguimos entender seu gosto",
                    "Avalie alguns jogos e toque em \"Novas sugestões\".",
                )
            }
        }
        if (result != null && !result.isEmpty && tabs[tab].third.isEmpty() && !state.loading) {
            item { EmptyState(tabs[tab].first, "Nada nesta aba agora", "Toque em \"Novas sugestões\" ou ajuste o período.") }
        }
        itemsIndexed(tabs[tab].third, key = { index, g -> "$tab-$index-${g.name}" }) { _, game ->
            RecommendationCard(
                game,
                onAdd = { onAdd(game.name) },
                onOpenSheet = { quickInfo = game; quickAdd = com.gamesbacklog.core.Game(title = game.name, coverUrl = game.coverUrl, platform = guessPlatform(game), igdbId = game.id) },
                onQuickAdd = { quickAddNow(game) },
                onIgnore = { ignore(game) },
            )
        }
        }
    }
    }

    quickAdd?.let { initial ->
        AddSheet(
            initial = initial,
            info = quickInfo,
            onDismiss = { quickAdd = null },
            onConfirm = { final ->
                quickAdd = null
                vm.add(final) { scope.launch { snackbar.showSnackbar("\"${final.title}\" adicionado aos seus jogos") } }
            },
        )
    }
}

@Composable
private fun YearField(label: String, value: String, placeholder: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter(Char::isDigit).take(4)) },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

/** Compact card with a fixed height: cover on the left, info on the right, actions pinned to the bottom. */
@Composable
private fun RecommendationCard(game: GameResult, onAdd: () -> Unit, onOpenSheet: () -> Unit, onQuickAdd: () -> Unit, onIgnore: () -> Unit) {
    val uri = LocalUriHandler.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClickLabel = "Escolher plataforma e status",
            onLongClickLabel = "Abrir tela de adicionar",
            onLongClick = onAdd,
            onClick = onOpenSheet,
        ),
    ) {
        Row(Modifier.height(CardHeight)) {
            Cover(game.coverUrl, Modifier.width(120.dp).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 6.dp, end = 4.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        game.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onIgnore, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Não recomendar", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    game.year?.let {
                        Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                    }
                    RatingPills(game)
                }
                val tags = (game.genres.take(2) + game.themes.take(1)).joinToString(" · ")
                (game.reason ?: tags.ifEmpty { null })?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (game.reason != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { uri.openUri(youtubeReviewUrl(game.name)) }) {
                        Icon(Icons.Rounded.PlayCircleOutline, "Ver review", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ShareIconButton(game.name, game.id, game.coverUrl)
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = onQuickAdd,
                        contentPadding = PaddingValues(start = 10.dp, end = 14.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Text(" Quero jogar", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

private val CardHeight = 164.dp

private const val UpcomingTab = 4

/** "Em breve" card: same layout as the recommendation card, with the release date and how awaited the game is. */
@Composable
private fun PopularReleaseCard(item: UpcomingGame, tracked: Boolean, onOpenSheet: () -> Unit, onTrack: () -> Unit) {
    val game = item.game
    val uri = LocalUriHandler.current
    val today = java.time.LocalDate.now()
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Escolher plataforma e status", onClick = onOpenSheet),
    ) {
        Row(Modifier.height(CardHeight)) {
            Cover(game.coverUrl, Modifier.width(120.dp).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 6.dp, end = 12.dp)) {
                Text(
                    game.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        item.release.exact -> Releases.dateLabel(item.release) + " · " + Releases.countdown(item.release, today)
                        item.release.date == null -> "Sem data anunciada"
                        else -> Releases.countdown(item.release, today)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (item.hypes > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                        Text(
                            " ${PopularReleases.hypesLabel(item.hypes)} aguardando",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { uri.openUri("https://www.youtube.com/results?search_query=" + android.net.Uri.encode("${game.name} trailer")) }) {
                        Icon(Icons.Rounded.PlayCircleOutline, "Ver trailer", tint = scheme.onSurfaceVariant)
                    }
                    ShareIconButton(game.name, game.id, game.coverUrl)
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = onTrack,
                        enabled = !tracked,
                        contentPadding = PaddingValues(start = 10.dp, end = 14.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(if (tracked) Icons.Rounded.Check else Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                        Text(if (tracked) " Acompanhando" else " Acompanhar", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}
