@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    fun ignore(game: GameResult, trending: Boolean) {
        vm.ignore(game)
        scope.launch {
            val r = snackbar.showSnackbar("\"${game.name}\" não será mais recomendado", "Desfazer")
            if (r == SnackbarResult.ActionPerformed) vm.unignore(game, trending)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Recomendações Personalizadas", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Bs.Dark, textAlign = TextAlign.Center)
                Text(
                    "Baseado nos gêneros e temas que você mais gosta e bem avalia no seu backlog.",
                    color = Bs.Secondary, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(horizontalArrangement = SpacedRow) {
                            YearField("Ano Mínimo", minYear, "Ex: 2010", { minYear = it }, Modifier.weight(1f))
                            YearField("Ano Máximo", maxYear, "Ex: 2024", { maxYear = it }, Modifier.weight(1f))
                        }
                        yearError?.let { Text(it, color = Bs.Danger, fontSize = 12.sp) }
                        FlowRow(horizontalArrangement = SpacedRow, modifier = Modifier.padding(top = 8.dp)) {
                            BsButton("🔍 Filtrar e Gerar", Bs.Primary, { vm.load(min, max) }, enabled = yearError == null && !state.loading)
                            BsOutlineButton("Atualizar gêneros", Color(0xFFB8860B), { vm.refreshMetadata(min, max) })
                        }
                    }
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                state.info?.let { Text(it, color = Bs.Success, modifier = Modifier.padding(top = 8.dp)) }
                state.error?.let { error ->
                    ErrorBox(error, Modifier.fillMaxWidth().padding(top = 12.dp))
                    Row {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.load(min, max) }) { Text("Tentar novamente") }
                    }
                }
            }
        }

        val result = state.result
        if (result != null && result.trending.isEmpty() && result.recommended.isEmpty() && !state.loading) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    Text("Ops! Não conseguimos gerar recomendações agora.", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        "Avalie alguns jogos no seu backlog ou toque em \"Atualizar gêneros\" para entendermos seu gosto.",
                        color = Bs.Secondary, textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (result != null && result.trending.isNotEmpty()) {
            item { SectionTitle("🔥 Em Alta (Populares)", Bs.Danger) }
            items(result.trending, key = { "t-" + it.name }) { game ->
                RecommendationCard(game, onAdd = { onAdd(game.name) }, onIgnore = { ignore(game, true) })
            }
        }
        if (result != null && result.recommended.isNotEmpty()) {
            item { SectionTitle("🎯 Recomendações para Você", Bs.Primary) }
            items(result.recommended, key = { "r-" + it.name }) { game ->
                RecommendationCard(game, onAdd = { onAdd(game.name) }, onIgnore = { ignore(game, false) })
            }
        }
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
private fun SectionTitle(text: String, color: Color) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun RecommendationCard(game: GameResult, onAdd: () -> Unit, onIgnore: () -> Unit) {
    val uri = LocalUriHandler.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Adicionar ${game.name}", onClick = onAdd),
    ) {
        Row {
            Cover(game.coverUrl, Modifier.width(110.dp).height(150.dp))
            Column(Modifier.weight(1f).padding(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(game.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        game.year?.let { Text(it.toString(), fontSize = 12.sp, color = Bs.Secondary) }
                    }
                    Box(
                        Modifier.size(32.dp).clickable(onClickLabel = "Não recomendar", onClick = onIgnore),
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", color = Bs.Secondary) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    game.genres.take(2).forEach { Pill(it, Bs.GenreBg, Bs.GenreFg) }
                    game.themes.take(1).forEach { Pill(it, Bs.ThemeBg, Bs.ThemeFg) }
                }
                Row(horizontalArrangement = SpacedRow) {
                    BsButton("➕ Adicionar", Bs.Success, onAdd)
                    BsOutlineButton("▶ Review", Bs.Danger, {
                        uri.openUri("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(game.name + " game review"))
                    })
                }
            }
        }
    }
}

