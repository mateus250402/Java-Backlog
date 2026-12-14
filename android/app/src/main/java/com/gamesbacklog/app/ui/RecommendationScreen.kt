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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.PrimaryTabRow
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

    val result = state.result
    val tabs = listOf(
        Triple(Icons.Rounded.LocalFireDepartment, "Em alta", result?.trending.orEmpty()),
        Triple(Icons.Rounded.AutoAwesome, "Para você", result?.recommended.orEmpty()),
        Triple(Icons.Rounded.WorkspacePremium, "Aclamados", result?.acclaimed.orEmpty()),
        Triple(Icons.Rounded.VideogameAsset, "Retro", result?.retro.orEmpty()),
    )
    val subtitles = listOf("Populares dos últimos anos", "Escolhidos pelo seu gosto", "Os mais bem avaliados de todos os tempos", "Clássicos dos consoles antigos (até PS2, GameCube, Dreamcast, Xbox, GBA e DS) que combinam com seu gosto")
    var tab by rememberSaveable { mutableIntStateOf(1) }

    Column(Modifier.fillMaxSize()) {
    PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f),
    ) {
        item {
            Column {
                Text(
                    subtitles[tab] + if (tab == 1) ": parecidos com seus favoritos, continuações, joias escondidas e algo diferente para variar." else ".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Dica: toque num card para adicionar sem sair daqui; segure para abrir a tela completa.",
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
                onQuickAdd = { quickInfo = game; quickAdd = com.gamesbacklog.core.Game(title = game.name, coverUrl = game.coverUrl, platform = guessPlatform(game)) },
                onIgnore = { ignore(game) },
            )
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
                vm.add(final) { scope.launch { snackbar.showSnackbar("\"${final.title}\" adicionado ao backlog") } }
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

@Composable
private fun RecommendationCard(game: GameResult, onAdd: () -> Unit, onQuickAdd: () -> Unit, onIgnore: () -> Unit) {
    val uri = LocalUriHandler.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClickLabel = "Adicionar ${game.name} direto",
            onLongClickLabel = "Abrir tela de adicionar",
            onLongClick = onAdd,
            onClick = onQuickAdd,
        ),
    ) {
        Row {
            Cover(game.coverUrl, Modifier.width(104.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(game.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        game.year?.let { Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        RatingPills(game, Modifier.padding(top = 4.dp))
                        game.reason?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    Column {
                        IconButton(onClick = onIgnore) { Icon(Icons.Rounded.Close, "Não recomendar", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        ShareIconButton(game.name, game.id, game.coverUrl)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    game.genres.take(2).forEach { Pill(it, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                    game.themes.take(1).forEach { Pill(it, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onAdd) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Text(" Adicionar")
                    }
                    TextButton(onClick = {
                        uri.openUri(youtubeReviewUrl(game.name))
                    }) {
                        Icon(Icons.Rounded.PlayCircleOutline, null, Modifier.size(18.dp))
                        Text(" Review")
                    }
                }
            }
        }
    }
}
