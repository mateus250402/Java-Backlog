@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.core.Duplicates
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameResult
import kotlinx.coroutines.launch

@Composable
fun AddGameScreen(
    initialName: String,
    fromRecommendation: Boolean,
    onBack: () -> Unit,
    onOpenBacklog: () -> Unit,
    onOpenConfig: () -> Unit,
    onOpenGame: (Long) -> Unit,
) {
    val repo = LocalRepository.current
    val vm: AddGameViewModel = viewModel(key = "add-$initialName") { AddGameViewModel(repo) }
    val state by vm.state.collectAsState()
    val owned by vm.owned.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var confirming by remember { mutableStateOf<Game?>(null) }
    var confirmingInfo by remember { mutableStateOf<GameResult?>(null) }
    // Game about to be added that is already in the backlog: asks before adding it again.
    var duplicate by remember { mutableStateOf<Pair<Game, Game>?>(null) }
    fun startAdding(game: Game, info: GameResult?) {
        val existing = Duplicates.find(owned, game.title, game.coverUrl, info?.id, year = info?.year)
        confirmingInfo = info
        if (existing != null) duplicate = game to existing else confirming = game
    }

    LaunchedEffect(initialName) {
        if (initialName.isNotBlank() && state.results == null) vm.search(initialName)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 4.dp)) {
                TextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    placeholder = { Text("Buscar na IGDB, ex: Hollow Knight") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        { IconButton(onClick = { vm.onQueryChange("") }) { Icon(Icons.Rounded.Clear, "Limpar") } }
                    } else null,
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.search() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
                state.error?.let { error ->
                    MessageCard(error, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.search() }) { Text("Tentar novamente") }
                    }
                }
                val results = state.results
                if (results != null && !state.loading) {
                    Text(
                        if (results.isEmpty()) "Nenhum resultado para \"${state.query}\"." else "${results.size} resultado(s). Toque para adicionar.",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                if (state.query.isNotBlank() && (results?.isEmpty() == true || state.error != null)) {
                    TextButton(onClick = { startAdding(Game(title = state.query.trim()), null) }) {
                        Text("Adicionar \"${state.query.trim()}\" sem capa")
                    }
                }
                if (results == null && !state.loading && state.error == null) {
                    EmptyState(Icons.Rounded.TravelExplore, "Encontre seu próximo jogo", "Digite o nome: a busca começa sozinha a partir de 3 letras.")
                }
            }
        }
        itemsIndexed(state.results.orEmpty(), key = { index, r -> "$index-${r.name}" }) { _, result ->
            val alreadyOwned = remember(result, owned) { Duplicates.find(owned, result.name, result.coverUrl, result.id, year = result.year) != null }
            ResultCard(result, alreadyOwned) {
                startAdding(Game(title = result.name, coverUrl = result.coverUrl, platform = guessPlatform(result), igdbId = result.id), result)
            }
        }
    }

    duplicate?.let { (game, existing) ->
        DuplicateDialog(
            existing = existing,
            onOpen = { duplicate = null; onOpenGame(existing.id) },
            onAddAnyway = { duplicate = null; confirming = game },
            onDismiss = { duplicate = null },
        )
    }

    confirming?.let { game ->
        AddSheet(
            initial = game,
            info = confirmingInfo,
            onDismiss = { confirming = null },
            onConfirm = { final ->
                confirming = null
                vm.add(final) {
                    if (fromRecommendation) onBack()
                    scope.launch {
                        val r = snackbar.showSnackbar("\"${final.title}\" adicionado aos seus jogos", "Ver meus jogos", duration = androidx.compose.material3.SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed) onOpenBacklog()
                    }
                }
            },
        )
    }
}

@Composable
private fun ResultCard(result: GameResult, alreadyOwned: Boolean, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth().alpha(if (alreadyOwned) 0.55f else 1f).clickable(onClick = onClick),
    ) {
        Box {
            Cover(result.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            if (alreadyOwned) {
                Pill("Já adicionado", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.padding(8.dp))
            }
        }
        Column(Modifier.padding(12.dp)) {
            Text(result.name, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(result.year?.toString() ?: "Ano desconhecido", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RatingPills(result, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun AddSheet(initial: Game, onDismiss: () -> Unit, onConfirm: (Game) -> Unit, info: GameResult? = null) {
    var game by remember { mutableStateOf(initial) }
    val repo = LocalRepository.current
    // Time to beat is looked up when the sheet opens (IGDB, else HowLongToBeat).
    var timeToBeat by remember(info) { mutableStateOf<Double?>(null) }
    LaunchedEffect(info) {
        if (info != null) timeToBeat = runCatching { repo.timeToBeatOf(info) }.getOrNull()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(initial.coverUrl, Modifier.width(72.dp).aspectRatio(3f / 4f).clip(MaterialTheme.shapes.small))
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Adicionar aos meus jogos", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(initial.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReviewButton(initial.title, Modifier.weight(1f))
                if (game.status() == PlayStatus.WANT) PriceButton(initial.title, game.platform, Modifier.weight(1f))
            }
            GameRatingsCard(info, timeToBeat)
            info?.let { GameAboutCard(it) }
            GameEditor(game) { game = it }
            Button(onClick = { onConfirm(game) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Adicionar") }
        }
    }
}

/** Consoles up to the 6th generation (and old computers/arcade), matched by IGDB platform name. */
private val RETRO_PLATFORM_HINTS = listOf(
    "nintendo entertainment system", "famicom", "super nintendo", "nintendo 64", "gamecube", "game boy", "virtual boy",
    "sega", "mega drive", "genesis", "master system", "game gear", "dreamcast", "saturn", "atari", "neo geo",
    "turbografx", "pc engine", "3do", "colecovision", "intellivision", "msx", "commodore", "amiga", "zx spectrum",
    "amstrad", "arcade", "dos", "playstation 2", "wonderswan", "odyssey",
)

private fun isRetroPlatform(name: String): Boolean {
    val n = name.lowercase().trim()
    // DS counts as retro, 3DS does not.
    return n == "playstation" || n == "xbox" || n == "nintendo ds" || n == "nintendo dsi" || RETRO_PLATFORM_HINTS.any { it in n }
}

fun guessPlatform(result: GameResult): String {
    // Only old hardware (no modern re-release) -> Retro.
    if (result.platforms.isNotEmpty() && result.platforms.all(::isRetroPlatform)) return com.gamesbacklog.core.RETRO
    val names = result.platforms.filterNot(::isRetroPlatform).joinToString(" ").lowercase()
    return when {
        "pc" in names || "windows" in names -> "PC"
        "playstation" in names -> "PlayStation"
        "switch" in names || "nintendo" in names || "wii" in names -> "Nintendo"
        "xbox" in names -> "Xbox"
        else -> "PC"
    }
}

/** Warns that the game is already in the backlog, with the existing entry's platform and status. */
@Composable
fun DuplicateDialog(existing: Game, onOpen: () -> Unit, onAddAnyway: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.ContentCopy, null) },
        title = { Text("Já está nos seus jogos") },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(existing.coverUrl, Modifier.width(56.dp).aspectRatio(3f / 4f).clip(MaterialTheme.shapes.small))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(existing.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        existing.platform + " · " + com.gamesbacklog.core.GameFilter.statusLabel(existing),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("Ver jogo") } },
        dismissButton = { TextButton(onClick = onAddAnyway) { Text("Adicionar mesmo assim") } },
    )
}
