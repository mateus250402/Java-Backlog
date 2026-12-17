@file:OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.gamesbacklog.core.GameCollection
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
) {
    val repo = LocalRepository.current
    val vm: BacklogViewModel = viewModel { BacklogViewModel(repo) }
    val games by vm.games.collectAsState()
    val all by vm.allGames.collectAsState()
    val filter by vm.filter.collectAsState()
    val collections by vm.collections.collectAsState()
    val playing by vm.playing.collectAsState()
    val franchises by vm.franchises.collectAsState()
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!all.isNullOrEmpty()) {
            if (playing.isNotEmpty() && filter.isDefault) {
                item(key = "playing", span = { GridItemSpan(maxLineSpan) }) {
                    NowPlayingSection(
                        playing,
                        onOpen = { id -> GameBrowse.set(playing.map { it.id }); onOpenGame(id) },
                        onReorder = vm::setPlayingOrder,
                    )
                }
            }
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                Filters(filter, collections, franchises, vm::updateFilter, onNewCollection = { creatingCollection = true })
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
                EmptyState(Icons.Rounded.SportsEsports, "Você ainda não tem jogos", "Busque um jogo ou traga sua lista da versão de PC.") {
                    Button(onClick = { onAdd("") }) { Text("Adicionar jogo") }
                    OutlinedButton(onClick = onImport) {
                        Icon(Icons.Rounded.Download, null, Modifier.padding(end = 6.dp))
                        Text("Importar")
                    }
                }
            }
            list.isEmpty() && selectedCollection != null && selectedCollection.gameIds.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(Icons.Rounded.SportsEsports, "Coleção vazia", "Escolha entre os seus jogos para \"${selectedCollection.name}\".") {
                    Button(onClick = { pickingFor = selectedCollection }) { Text("Escolher jogos") }
                }
            }
            list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    Icons.Rounded.SearchOff,
                    if (filter.search.isNotBlank()) "\"${filter.search.trim()}\" não está nos seus jogos" else "Nenhum jogo com esses filtros",
                    if (filter.length != null && all.orEmpty().none { (it.timeToBeat ?: 0.0) > 0.0 }) {
                        "O tempo para zerar ainda não foi carregado. Veja em Ajustes > API IGDB e dados dos jogos."
                    } else null,
                ) {
                    TextButton(onClick = { vm.updateFilter { BacklogFilter() } }) { Text("Limpar filtros") }
                    if (filter.search.isNotBlank()) Button(onClick = { onAdd(filter.search.trim()) }) { Text("Adicionar") }
                }
            }
            else -> items(list, key = { it.id }) { game -> GameCard(game) { GameBrowse.set(list.map { it.id }); onOpenGame(game.id) } }
        }
        if (filter.search.isNotBlank() && list.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedButton(onClick = { onAdd(filter.search.trim()) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Icon(Icons.Rounded.Add, null, Modifier.padding(end = 6.dp))
                    Text("Adicionar \"${filter.search.trim()}\" aos meus jogos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun BacklogFilter.status(): PlayStatus? = when {
    wantToPlay -> PlayStatus.WANT
    playing -> PlayStatus.PLAYING
    platinumed -> PlayStatus.PLATINUM
    dropped -> PlayStatus.DROPPED
    played -> PlayStatus.PLAYED
    else -> null
}

private fun BacklogFilter.withStatus(s: PlayStatus?) = copy(
    wantToPlay = s == PlayStatus.WANT,
    playing = s == PlayStatus.PLAYING,
    played = s == PlayStatus.PLAYED,
    platinumed = s == PlayStatus.PLATINUM,
    dropped = s == PlayStatus.DROPPED,
)

/** Search with sort and filter buttons; the filters live in a bottom sheet and show up as removable chips. */
@Composable
private fun Filters(
    filter: BacklogFilter,
    collections: List<GameCollection>,
    franchises: List<com.gamesbacklog.core.Franchise>,
    update: ((BacklogFilter) -> BacklogFilter) -> Unit,
    onNewCollection: () -> Unit,
) {
    var sheet by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val status = filter.status()
    val collection = collections.firstOrNull { it.id == filter.collection }
    val active = listOfNotNull(filter.platform.ifEmpty { null }, status, filter.length, collection, filter.franchise).size

    Column {
        TextField(
            value = filter.search,
            onValueChange = { v -> update { it.copy(search = v) } },
            placeholder = { Text("Pesquisar nos meus jogos", maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (filter.search.isNotEmpty()) {
                        IconButton(onClick = { update { it.copy(search = "") } }) { Icon(Icons.Rounded.Clear, "Limpar busca") }
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Ordenar: ${filter.sort.label}") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortOrder.entries.forEach { o ->
                                DropdownMenuItem(
                                    text = { Text(o.label) },
                                    onClick = { sortMenu = false; update { it.copy(sort = o) } },
                                    trailingIcon = if (o == filter.sort) { { Icon(Icons.Rounded.Check, null) } } else null,
                                )
                            }
                        }
                    }
                    IconButton(onClick = { sheet = true }, modifier = Modifier.padding(end = 4.dp)) {
                        BadgedBox(badge = { if (active > 0) Badge { Text("$active") } }) {
                            Icon(Icons.Rounded.FilterList, if (active > 0) "Filtros, $active ativo(s)" else "Filtros")
                        }
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).tutorialTarget(TutorialTargets.FILTERS),
        )
        if (active > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                status?.let { ActiveFilter(it.label) { update { f -> f.withStatus(null) } } }
                if (filter.platform.isNotEmpty()) ActiveFilter(filter.platform) { update { it.copy(platform = "") } }
                filter.length?.let { ActiveFilter(it.chip) { update { f -> f.copy(length = null) } } }
                collection?.let { ActiveFilter(it.name) { update { f -> f.copy(collection = null) } } }
                filter.franchise?.let { ActiveFilter(it) { update { f -> f.copy(franchise = null) } } }
            }
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Filtros", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (active > 0) {
                        TextButton(onClick = { update { BacklogFilter(search = it.search, sort = it.sort) } }) { Text("Limpar") }
                    }
                }
                FilterGroup("Status") {
                    PlayStatus.entries.forEach { s ->
                        ToggleChip(s.label, status == s) { update { it.withStatus(if (status == s) null else s) } }
                    }
                }
                FilterGroup("Plataforma") {
                    PLATFORMS.forEach { p ->
                        ToggleChip(p, filter.platform == p) { update { it.copy(platform = if (it.platform == p) "" else p) } }
                    }
                }
                FilterGroup("Duração") {
                    GameLength.entries.forEach { l ->
                        ToggleChip(l.label, filter.length == l) { update { it.copy(length = if (it.length == l) null else l) } }
                    }
                }
                FilterGroup("Coleção") {
                    ShortList(collections, isSelected = { it.id == filter.collection }) { c ->
                        ToggleChip(c.name, filter.collection == c.id) { update { it.copy(collection = if (it.collection == c.id) null else c.id) } }
                    }
                    AssistChip(
                        onClick = { sheet = false; onNewCollection() },
                        label = { Text("Nova coleção") },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(FilterChipDefaults.IconSize)) },
                    )
                }
                if (franchises.isNotEmpty()) {
                    FilterGroup("Franquia") {
                        ShortList(franchises, isSelected = { it.name == filter.franchise }) { fr ->
                            ToggleChip("${fr.name} · ${fr.gameIds.size}", filter.franchise == fr.name) {
                                update { it.copy(franchise = if (it.franchise == fr.name) null else fr.name) }
                            }
                        }
                    }
                }
                Button(onClick = { sheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Ver jogos") }
            }
        }
    }
}

/** First [SHORT_LIST] items (plus the selected one), then a "Ver mais" chip that shows the rest. */
@Composable
private fun <T> ShortList(items: List<T>, isSelected: (T) -> Boolean, chip: @Composable (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded || items.size <= SHORT_LIST) items
    else items.filterIndexed { i, item -> i < SHORT_LIST || isSelected(item) }
    shown.forEach { chip(it) }
    if (items.size > SHORT_LIST) {
        AssistChip(
            onClick = { expanded = !expanded },
            label = { Text(if (expanded) "Ver menos" else "Ver mais (${items.size - shown.size})") },
            leadingIcon = {
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null,
                    Modifier.size(FilterChipDefaults.IconSize),
                )
            },
        )
    }
}

private const val SHORT_LIST = 5

@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun ActiveFilter(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = { Icon(Icons.Rounded.Close, "Remover filtro $label", Modifier.size(InputChipDefaults.IconSize)) },
    )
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
        // Fixed height (two title lines + one info line, following the font scale) so every
        // card in the grid lines up, with or without a score.
        val infoHeight = with(androidx.compose.ui.platform.LocalDensity.current) { 18.sp.toDp() }
        val areaHeight = with(androidx.compose.ui.platform.LocalDensity.current) { 40.sp.toDp() } + infoHeight + 16.dp
        Row(
            Modifier.themeMotif(LocalCardTheme.current.takeIf { colored }, game.id).fillMaxWidth().height(areaHeight).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(
                game.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp,
                fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(infoHeight)) {
                if (game.playing) {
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
          if (game.score > 0) ScoreDial(game.score, Modifier.padding(start = 8.dp))
        }
        PlatformBorder(game.platform, colors, colored, height = 10.dp)
    }
}

/** Metacritic-style score: a ring that closes with the score, green / yellow / red. */
@Composable
private fun ScoreDial(score: Double, modifier: Modifier = Modifier) {
    val color = when {
        score >= 7.5 -> Color(0xFF66CC33)
        score >= 5.0 -> Color(0xFFFFCC33)
        else -> Color(0xFFFF4A3D)
    }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = 3.5.dp.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawCircle(color.copy(alpha = 0.14f), radius = size.minDimension / 2 - w)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            drawArc(
                color, -90f, 360f * (score / 10.0).toFloat().coerceIn(0f, 1f), false, topLeft, arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
        Text(
            formatScore(score),
            color = color, fontSize = if (score % 1.0 == 0.0) 16.sp else 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
        )
    }
}
