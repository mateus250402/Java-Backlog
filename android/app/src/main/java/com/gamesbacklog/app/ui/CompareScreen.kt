package com.gamesbacklog.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game

@Composable
fun CompareScreen() {
    val repo = LocalRepository.current
    val context = LocalContext.current.applicationContext
    val vm: CompareViewModel = viewModel { CompareViewModel(repo, context) }
    val state by vm.state.collectAsState()
    val added by vm.added.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.open(uri) }
    val pick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }

    when (val s = state) {
        CompareUiState.Idle -> EmptyState(
            Icons.Rounded.CompareArrows,
            "Compare com um amigo",
            "Peça para ele exportar o backlog em Ajustes > Backup e te mandar o arquivo .json. Nada do seu backlog muda.",
        ) {
            Button(onClick = pick) {
                Icon(Icons.Rounded.FileOpen, null)
                Text("  Abrir backlog do amigo")
            }
        }
        CompareUiState.Loading -> Loading()
        is CompareUiState.Error -> Column(Modifier.padding(16.dp)) {
            MessageCard(s.message, Modifier.fillMaxWidth()) { TextButton(onClick = pick) { Text("Escolher outro arquivo") } }
        }
        is CompareUiState.Ready -> {
            val c = s.comparison
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    SectionCard("Resumo") {
                        Row(Modifier.fillMaxWidth()) {
                            Summary("${c.common.size}", "em comum", Modifier.weight(1f))
                            Summary("${c.onlyFriend.size}", "só ele tem", Modifier.weight(1f))
                            Summary("${c.onlyMine}", "só você tem", Modifier.weight(1f))
                            Summary(c.affinity?.let { "$it%" } ?: "–", "afinidade", Modifier.weight(1f))
                        }
                        Text(
                            "Afinidade mede o quanto as notas de vocês batem nos jogos que os dois avaliaram.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        TextButton(onClick = pick) { Text("Abrir outro arquivo") }
                    }
                }
                if (c.common.isNotEmpty()) {
                    item { Header("Em comum") }
                    itemsIndexed(c.common, key = { i, it -> "c-$i-${it.mine.id}" }) { _, pair ->
                        GameRow(pair.mine) {
                            ScoreChip("Você", pair.mine.score)
                            ScoreChip("Amigo", pair.friend.score)
                        }
                    }
                }
                if (c.onlyFriend.isNotEmpty()) {
                    item { Header("Só ele tem") }
                    itemsIndexed(c.onlyFriend, key = { i, it -> "f-$i-${it.title}" }) { _, game ->
                        GameRow(game) {
                            ScoreChip("Amigo", game.score)
                            if (game.title in added) {
                                Icon(Icons.Rounded.Check, "Adicionado", tint = MaterialTheme.colorScheme.secondary)
                            } else {
                                FilledTonalButton(onClick = { vm.add(game) }) { Text("Quero jogar") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Summary(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Header(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ScoreChip(label: String, score: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
        Text(if (score > 0) formatScore(score) else "–", fontWeight = FontWeight.Bold, color = Palette.scoreColor(score))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GameRow(game: Game, trailing: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game.coverUrl, Modifier.width(52.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(game.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(game.platform, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) { trailing() }
        }
    }
}
