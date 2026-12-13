@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.PLATFORMS
import com.gamesbacklog.core.SortOrder
import kotlinx.coroutines.launch

@Composable
fun BacklogScreen(onAdd: () -> Unit, onTournament: () -> Unit, onImport: () -> Unit) {
    val repo = LocalRepository.current
    val vm: BacklogViewModel = viewModel { BacklogViewModel(repo) }
    val games by vm.games.collectAsState()
    val all by vm.allGames.collectAsState()
    val filter by vm.filter.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Game?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Meu Backlog", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Bs.Dark)
                all?.let { list ->
                    Text(
                        "${list.size} jogos · ${list.count { it.played }} jogados · ${list.count { it.platinumed }} platinados",
                        color = Bs.Secondary, fontSize = 13.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = filter.search,
                    onValueChange = { v -> vm.updateFilter { it.copy(search = v) } },
                    placeholder = { Text("Pesquisar jogos...") },
                    singleLine = true,
                    trailingIcon = if (filter.search.isNotEmpty()) {
                        { TextButton(onClick = { vm.updateFilter { it.copy(search = "") } }) { Text("✕") } }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = SpacedRow, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SelectField(
                        selected = filter.platform,
                        options = listOf("") + PLATFORMS,
                        label = { it.ifEmpty { "Todas as plataformas" } },
                        onSelect = { p -> vm.updateFilter { it.copy(platform = p) } },
                    )
                    SelectField(
                        selected = filter.sort,
                        options = SortOrder.entries,
                        label = { it.label },
                        onSelect = { s -> vm.updateFilter { it.copy(sort = s) } },
                    )
                }
                FlowRow(horizontalArrangement = SpacedRow) {
                    FilterChip(
                        selected = filter.wantToPlay,
                        onClick = { vm.updateFilter { it.copy(wantToPlay = !it.wantToPlay, played = false, platinumed = false) } },
                        label = { Text("Quero Jogar") },
                    )
                    FilterChip(
                        selected = filter.played,
                        onClick = { vm.updateFilter { it.copy(played = !it.played, wantToPlay = false) } },
                        label = { Text("Jogado") },
                    )
                    FilterChip(
                        selected = filter.platinumed,
                        onClick = { vm.updateFilter { it.copy(platinumed = !it.platinumed, wantToPlay = false) } },
                        label = { Text("🏆 Platinado") },
                    )
                }
            }
        }

        val list = games.orEmpty()
        when {
            games == null -> item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.height(200.dp)) { Loading() } }
            all.isNullOrEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(
                        "Nenhum jogo salvo ainda.",
                        "Busque um jogo ou traga seu backlog da versão de PC.",
                        "Adicionar Jogo", onAdd,
                    )
                    BsOutlineButton("📥 Importar do PC", Bs.Primary, onImport)
                }
            }
            list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    "Nenhum jogo encontrado com esses filtros.", null,
                    "Limpar filtros", { vm.updateFilter { com.gamesbacklog.core.BacklogFilter() } },
                )
            }
            else -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Jogos Salvos (${list.size})", fontSize = 20.sp, color = Bs.Secondary, modifier = Modifier.weight(1f))
                        if (list.count { !it.played } >= 2) {
                            TextButton(onClick = onTournament) { Text("🏆 O que jogar?") }
                        }
                    }
                }
                items(list, key = { it.id }) { game -> GameCard(game) { editing = game } }
            }
        }
    }

    editing?.let { game ->
        EditGameDialog(
            game = game,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null; scope.launch { snackbar.showSnackbar("Alterações salvas") } },
            onDelete = {
                vm.delete(game)
                editing = null
                scope.launch {
                    val result = snackbar.showSnackbar("\"${game.title}\" removido", "Desfazer", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) vm.restore(game)
                }
            },
        )
    }
}

@Composable
fun EmptyState(title: String, subtitle: String?, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 20.sp, color = Bs.Secondary, textAlign = TextAlign.Center)
        subtitle?.let { Text(it, color = Bs.Secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(16.dp))
        BsButton(action, Bs.Success, onAction)
    }
}

@Composable
fun GameCard(game: Game, onClick: () -> Unit) {
    val colors = platformColors(game.platform, game.played, game.platinumed)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.background),
        border = BorderStroke(1.dp, Bs.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp)
            .alpha(if (game.played) 1f else 0.75f)
            .clickable(onClickLabel = "Editar ${game.title}", onClick = onClick),
    ) {
        Box {
            Cover(game.coverUrl, Modifier.fillMaxWidth().height(190.dp), grayscale = !game.played)
            if (game.platinumed) {
                Text(
                    "🏆", fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .background(Color(0x4D000000), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Text(
                if (game.played) "Jogado" else "Quero jogar",
                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(if (game.played) Bs.Success else Bs.Secondary, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Column(Modifier.weight(1f).padding(10.dp)) {
            Text(game.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color(0xFF222222))
            Text(game.platform, fontSize = 12.sp, color = Bs.Secondary)
            if (game.score > 0) Text("⭐ Nota: ${formatScore(game.score)}", fontSize = 13.sp, color = Color(0xFF222222))
        }
        Box(Modifier.fillMaxWidth().height(8.dp).background(colors.border))
    }
}

fun formatScore(score: Double): String = if (score % 1.0 == 0.0) score.toInt().toString() else score.toString()

@Composable
fun EditGameDialog(game: Game, onDismiss: () -> Unit, onSave: (Game) -> Unit, onDelete: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(game.title) }
    var draft by remember { mutableStateOf(game) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Jogo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Cover(game.coverUrl, Modifier.fillMaxWidth().height(160.dp).padding(bottom = 12.dp))
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = title.isBlank(),
                    supportingText = if (title.isBlank()) { { Text("Informe o nome do jogo") } } else null,
                )
                GameStatusFields(draft) { draft = it }
                if (confirmDelete) {
                    ErrorBox("Remover \"${game.title}\" do backlog?", Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            BsButton("Salvar", Bs.Primary, { onSave(draft.copy(title = title.trim())) }, enabled = title.isNotBlank())
        },
        dismissButton = {
            Row {
                TextButton(onClick = { if (confirmDelete) onDelete() else confirmDelete = true }) {
                    Text(if (confirmDelete) "Confirmar exclusão" else "Excluir", color = Bs.Danger)
                }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Bs.Secondary) }
            }
        },
    )
}

@Composable
fun GameStatusFields(game: Game, onChange: (Game) -> Unit) {
    Text("Plataforma", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = SpacedRow) {
        PLATFORMS.forEach { p ->
            FilterChip(selected = game.platform == p, onClick = { onChange(game.copy(platform = p)) }, label = { Text(p) })
        }
    }
    LabeledCheckbox("Já joguei", game.played, { played ->
        onChange(game.copy(played = played, platinumed = game.platinumed && played, score = if (played) game.score else 0.0))
    })
    if (game.played) {
        Text("Nota: ${if (game.score > 0) formatScore(game.score) else "sem nota"}", fontSize = 13.sp)
        androidx.compose.material3.Slider(
            value = game.score.toFloat(),
            onValueChange = { onChange(game.copy(score = (Math.round(it * 2) / 2.0))) },
            valueRange = 0f..10f,
            steps = 19,
        )
        LabeledCheckbox("🏆 Platinado (100%)", game.platinumed, { onChange(game.copy(platinumed = it)) })
    } else {
        Text("Marque \"Já joguei\" para dar nota ou marcar platina.", fontSize = 12.sp, color = Bs.Secondary)
    }
}
