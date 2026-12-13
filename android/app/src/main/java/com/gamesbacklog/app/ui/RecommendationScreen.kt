@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
            val r = snackbar.showSnackbar("\"${game.name}\" não será mais recomendado", "Desfazer")
            if (r == SnackbarResult.ActionPerformed) vm.unignore(game)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text(
                    "Baseado nos gêneros e temas que você mais joga e melhor avalia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        val result = state.result
        if (result != null && result.isEmpty && !state.loading) {
            item {
                EmptyState(
                    Icons.Rounded.AutoAwesome,
                    "Ainda não conseguimos entender seu gosto",
                    "Avalie alguns jogos e toque em \"Novas sugestões\".",
                )
            }
        }
        if (result != null) {
            section(Icons.Rounded.LocalFireDepartment, "Em alta", "Populares dos últimos anos", "t", result.trending, onAdd, ::ignore)
            section(Icons.Rounded.AutoAwesome, "Para você", "Combinam com o que você mais curte", "r", result.recommended, onAdd, ::ignore)
            section(Icons.Rounded.WorkspacePremium, "Aclamados", "Os mais bem avaliados de todos os tempos", "a", result.acclaimed, onAdd, ::ignore)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    icon: ImageVector,
    title: String,
    subtitle: String,
    prefix: String,
    games: List<GameResult>,
    onAdd: (String) -> Unit,
    onIgnore: (GameResult) -> Unit,
) {
    if (games.isEmpty()) return
    item(key = "header-$prefix") { SectionTitle(icon, title, subtitle) }
    items(games, key = { "$prefix-" + it.name }) { game ->
        RecommendationCard(game, onAdd = { onAdd(game.name) }, onIgnore = { onIgnore(game) })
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
private fun SectionTitle(icon: ImageVector, text: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 4.dp)) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onTertiaryContainer) }
        Column(Modifier.padding(start = 12.dp)) {
            Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecommendationCard(game: GameResult, onAdd: () -> Unit, onIgnore: () -> Unit) {
    val uri = LocalUriHandler.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Adicionar ${game.name}", onClick = onAdd),
    ) {
        Row {
            Cover(game.coverUrl, Modifier.width(104.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(game.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        game.year?.let { Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton(onClick = onIgnore) { Icon(Icons.Rounded.Close, "Não recomendar", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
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
                        uri.openUri("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(game.name + " game review"))
                    }) {
                        Icon(Icons.Rounded.PlayCircleOutline, null, Modifier.size(18.dp))
                        Text(" Review")
                    }
                }
            }
        }
    }
}
