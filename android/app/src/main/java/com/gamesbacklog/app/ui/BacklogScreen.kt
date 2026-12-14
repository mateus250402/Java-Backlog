@file:OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.BacklogFilter
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameLength
import com.gamesbacklog.core.PLATFORMS
import com.gamesbacklog.core.SortOrder

@Composable
fun BacklogScreen(
    onAdd: (String) -> Unit,
    onImport: () -> Unit,
    onOpenGame: (Long) -> Unit,
    onOpenStats: () -> Unit,
) {
    val repo = LocalRepository.current
    val vm: BacklogViewModel = viewModel { BacklogViewModel(repo) }
    val games by vm.games.collectAsState()
    val all by vm.allGames.collectAsState()
    val filter by vm.filter.collectAsState()
    val collections by vm.collections.collectAsState()
    var pickingFor by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.gamesbacklog.core.GameCollection?>(null) }
    var creatingCollection by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val selectedCollection = collections.firstOrNull { it.id == filter.collection }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Download every cover once so the backlog works offline.
    androidx.compose.runtime.LaunchedEffect(all?.size) {
        val loader = coil3.SingletonImageLoader.get(context)
        all.orEmpty().mapNotNull { coverUrl(it.coverUrl, hiRes = false) }.forEach { url ->
            loader.enqueue(coil3.request.ImageRequest.Builder(context).data(url).build())
        }
    }

    pickingFor?.let { c ->
        CollectionGamesDialog(c, all.orEmpty(), onDismiss = { pickingFor = null }) { ids ->
            pickingFor = null
            vm.setCollectionGames(c.id, ids)
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!all.isNullOrEmpty()) {
            item(key = "stats", span = { GridItemSpan(maxLineSpan) }) { StatsHeader(all.orEmpty(), onOpenStats) }
            val playing = all.orEmpty().filter { it.playing }
            if (playing.isNotEmpty() && filter.isDefault) {
                item(key = "playing-header", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Jogando agora", playing.size) }
                items(playing, key = { "playing-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { game ->
                    PlayingCard(game) { onOpenGame(game.id) }
                }
            }
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                Filters(filter, vm::updateFilter) {
                    CollectionFilterChip(
                        collections = collections,
                        selected = filter.collection,
                        onSelect = { id -> vm.updateFilter { it.copy(collection = id) } },
                        onNew = { creatingCollection = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (selectedCollection != null || creatingCollection) item(key = "collections", span = { GridItemSpan(maxLineSpan) }) {
                CollectionBar(
                    collections = collections,
                    allGames = all.orEmpty(),
                    selected = filter.collection,
                    creating = creatingCollection,
                    onCreatingChange = { creatingCollection = it },
                    onCreate = vm::createCollection,
                    onRename = vm::renameCollection,
                    onDelete = vm::deleteCollection,
                    onSetGames = vm::setCollectionGames,
                )
            }
        }

        val list = games.orEmpty()
        when {
            games == null -> item(span = { GridItemSpan(maxLineSpan) }) { Loading(Modifier.fillMaxWidth().height(240.dp)) }
            all.isNullOrEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(Icons.Rounded.SportsEsports, "Seu backlog está vazio", "Busque um jogo ou traga sua lista da versão de PC.") {
                    Button(onClick = { onAdd("") }) { Text("Adicionar jogo") }
                    OutlinedButton(onClick = onImport) {
                        Icon(Icons.Rounded.Download, null, Modifier.padding(end = 6.dp))
                        Text("Importar")
                    }
                }
            }
            list.isEmpty() && selectedCollection != null && selectedCollection.gameIds.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(Icons.Rounded.SportsEsports, "Coleção vazia", "Escolha jogos do seu backlog para \"${selectedCollection.name}\".") {
                    Button(onClick = { pickingFor = selectedCollection }) { Text("Escolher jogos") }
                }
            }
            list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    Icons.Rounded.SearchOff,
                    if (filter.search.isNotBlank()) "\"${filter.search.trim()}\" não está no seu backlog" else "Nenhum jogo com esses filtros",
                    if (filter.length != null && all.orEmpty().none { (it.timeToBeat ?: 0.0) > 0.0 }) {
                        "O tempo para zerar ainda não foi carregado. Veja em Ajustes > API IGDB e dados dos jogos."
                    } else null,
                ) {
                    TextButton(onClick = { vm.updateFilter { BacklogFilter() } }) { Text("Limpar filtros") }
                    if (filter.search.isNotBlank()) Button(onClick = { onAdd(filter.search.trim()) }) { Text("Adicionar") }
                }
            }
            else -> items(list, key = { it.id }) { game -> GameCard(game) { onOpenGame(game.id) } }
        }
        if (filter.search.isNotBlank() && list.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedButton(onClick = { onAdd(filter.search.trim()) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Icon(Icons.Rounded.Add, null, Modifier.padding(end = 6.dp))
                    Text("Adicionar \"${filter.search.trim()}\" ao backlog", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Pill("$count", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun PlayingCard(game: Game, onClick: () -> Unit) {
    val colors = platformColors(game.platform, played = true, platinumed = false)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game.coverUrl, Modifier.width(84.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Pill("▶ Jogando agora", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
                Text(
                    game.title, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    fontFamily = MaterialTheme.typography.titleMedium.fontFamily, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    game.platform + (game.hours?.let { " · " + formatHours(it) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PlatformBorder(game.platform, colors, colored = true)
    }
}

@Composable
private fun StatsHeader(games: List<Game>, onOpenStats: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        shadowElevation = 2.dp,
        color = Color.Transparent,
        onClick = onOpenStats,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Column(Modifier.background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.secondaryContainer)))) {
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp)) {
                Stat("${games.size}", "jogos", Modifier.weight(1f))
                Stat("${games.count { it.inQueue && !it.playing }}", "na fila", Modifier.weight(1f))
                Stat("${games.count { it.played }}", "finalizados", Modifier.weight(1f))
                Stat("${games.count { it.platinumed }}", "platinas", Modifier.weight(1f))
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp, top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.BarChart, null, Modifier.size(16.dp), tint = scheme.onPrimaryContainer.copy(alpha = 0.75f))
                Text(" Ver estatísticas", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = MaterialTheme.typography.titleLarge.fontFamily, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
    }
}

@Composable
private fun Filters(
    filter: BacklogFilter,
    update: ((BacklogFilter) -> BacklogFilter) -> Unit,
    collectionChip: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Column {
        TextField(
            value = filter.search,
            onValueChange = { v -> update { it.copy(search = v) } },
            placeholder = { Text("Pesquisar no backlog") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = if (filter.search.isNotEmpty()) {
                { IconButton(onClick = { update { it.copy(search = "") } }) { Icon(Icons.Rounded.Clear, "Limpar busca") } }
            } else null,
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                DropdownChip(
                    selected = filter.platform,
                    options = listOf("") + PLATFORMS,
                    label = { it.ifEmpty { "Plataforma" } },
                    onSelect = { p -> update { it.copy(platform = p) } },
                    active = filter.platform.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                DropdownChip(
                    selected = filter.sort,
                    options = SortOrder.entries,
                    label = { it.label },
                    chipLabel = { when (it) { SortOrder.RECENT -> "Recentes"; SortOrder.ALPHA -> "A–Z"; SortOrder.SCORE -> "Nota" } },
                    onSelect = { s -> update { it.copy(sort = s) } },
                    modifier = Modifier.weight(1f),
                )
                val current = when {
                    filter.wantToPlay -> PlayStatus.WANT
                    filter.playing -> PlayStatus.PLAYING
                    filter.platinumed -> PlayStatus.PLATINUM
                    filter.played -> PlayStatus.PLAYED
                    else -> null
                }
                DropdownChip(
                    selected = current,
                    options = listOf(null) + PlayStatus.entries,
                    label = { it?.label ?: "Status" },
                    onSelect = { s ->
                        update {
                            it.copy(
                                wantToPlay = s == PlayStatus.WANT,
                                playing = s == PlayStatus.PLAYING,
                                played = s == PlayStatus.PLAYED,
                                platinumed = s == PlayStatus.PLATINUM,
                            )
                        }
                    },
                    active = current != null,
                    modifier = Modifier.weight(1f),
                )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
            DropdownChip(
                selected = filter.length,
                options = listOf(null) + GameLength.entries,
                label = { it?.label ?: "Qualquer duração" },
                chipLabel = { it?.chip ?: "Duração" },
                onSelect = { l -> update { it.copy(length = l) } },
                active = filter.length != null,
                modifier = Modifier.weight(1f),
            )
            collectionChip()
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun GameCard(game: Game, onClick: () -> Unit) {
    val colored = game.played || game.playing
    val colors = platformColors(game.platform, colored, game.platinumed)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.background),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (colored) 1f else 0.8f)
            .clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Box {
            Cover(game.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f), grayscale = !colored)
            if (game.platinumed) PlatinumBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
            when {
                game.playing -> Pill("▶ Jogando", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.padding(8.dp))
            }
        }
        Column(Modifier.themeMotif(LocalCardTheme.current.takeIf { colored }, game.id).cassetteMotif(usesRetroLook(game.platform), colors.border, game.id).heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                game.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp,
                fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp).height(20.dp)) {
                Text(game.platform, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
                if (game.score > 0) {
                    Text(
                        formatScore(game.score),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = Palette.scoreColor(game.score), maxLines = 1,
                    )
                } else if (game.playing) {
                    // Playing: a play icon with the hours played so far.
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.PlayCircle,
                        contentDescription = "Horas jogadas",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        " " + formatHours(game.hours ?: 0.0),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary, maxLines = 1,
                    )
                } else if (!game.played && (game.timeToBeat ?: 0.0) > 0.0) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.Schedule,
                        contentDescription = "Tempo para zerar",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        " " + formatHours(Math.round(game.timeToBeat ?: 0.0).toDouble().coerceAtLeast(1.0)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
        }
        PlatformBorder(game.platform, colors, colored)
    }
}
