@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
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
) {
    val repo = LocalRepository.current
    val vm: AddGameViewModel = viewModel(key = "add-$initialName") { AddGameViewModel(repo) }
    val state by vm.state.collectAsState()
    val owned by vm.ownedTitles.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var confirming by remember { mutableStateOf<Game?>(null) }

    LaunchedEffect(initialName) {
        if (initialName.isNotBlank() && state.results == null) vm.search(initialName)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Adicionar Jogo", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Bs.Dark)
                Text("Busque pelo nome e toque no jogo certo.", color = Bs.Secondary)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = SpacedRow) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = vm::onQueryChange,
                        placeholder = { Text("Ex: Hollow Knight") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.search() }),
                        modifier = Modifier.weight(1f),
                    )
                    BsButton("🔍", Bs.Primary, { focus.clearFocus(); vm.search() }, enabled = state.query.isNotBlank() && !state.loading)
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                state.error?.let { error ->
                    ErrorBox(error, Modifier.fillMaxWidth().padding(top = 8.dp))
                    FlowRow(horizontalArrangement = SpacedRow) {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.search() }) { Text("Tentar novamente") }
                    }
                }
                val results = state.results
                if (results != null && !state.loading) {
                    Text(
                        if (results.isEmpty()) "Nenhum resultado para \"${state.query}\"." else "${results.size} resultado(s)",
                        color = Bs.Secondary, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.query.isNotBlank() && (results?.isEmpty() == true || state.error != null)) {
                    TextButton(onClick = { confirming = Game(title = state.query.trim()) }) {
                        Text("Adicionar \"${state.query.trim()}\" sem capa")
                    }
                }
            }
        }
        items(state.results.orEmpty(), key = { it.name + it.year }) { result ->
            val alreadyOwned = result.name.lowercase() in owned
            ResultCard(result, alreadyOwned) {
                confirming = Game(title = result.name, coverUrl = result.coverUrl, platform = guessPlatform(result))
            }
        }
    }

    confirming?.let { game ->
        ConfirmDialog(
            initial = game,
            onDismiss = { confirming = null },
            onConfirm = { final ->
                confirming = null
                vm.add(final) {
                    if (fromRecommendation) onBack()
                    scope.launch {
                        val r = snackbar.showSnackbar("\"${final.title}\" adicionado ao backlog", "Ver backlog")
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
        border = BorderStroke(1.dp, Bs.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().alpha(if (alreadyOwned) 0.6f else 1f).clickable(onClick = onClick),
    ) {
        Box {
            Cover(result.coverUrl, Modifier.fillMaxWidth().height(190.dp))
            if (alreadyOwned) {
                Pill("✓ No backlog", Bs.Success, androidx.compose.ui.graphics.Color.White)
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(result.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            result.year?.let { Text(it.toString(), fontSize = 12.sp, color = Bs.Secondary) }
            if (result.platforms.isNotEmpty()) {
                Text(result.platforms.joinToString(", "), fontSize = 11.sp, color = Bs.Secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ConfirmDialog(initial: Game, onDismiss: () -> Unit, onConfirm: (Game) -> Unit) {
    var game by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(initial.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!initial.coverUrl.isNullOrBlank()) Cover(initial.coverUrl, Modifier.fillMaxWidth().height(160.dp))
                GameStatusFields(game) { game = it }
            }
        },
        confirmButton = { BsButton("Adicionar ao Backlog", Bs.Success, { onConfirm(game) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Bs.Secondary) } },
    )
}

private fun guessPlatform(result: GameResult): String {
    val names = result.platforms.joinToString(" ").lowercase()
    return when {
        "pc" in names || "windows" in names -> "PC"
        "playstation" in names -> "PlayStation"
        "switch" in names || "nintendo" in names || "wii" in names -> "Nintendo"
        "xbox" in names -> "Xbox"
        else -> "PC"
    }
}
