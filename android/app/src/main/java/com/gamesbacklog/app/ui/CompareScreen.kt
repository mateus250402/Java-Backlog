@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Recommend
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.core.ComparedGame
import com.gamesbacklog.core.Comparison
import com.gamesbacklog.core.FriendBacklog
import com.gamesbacklog.core.FriendLink
import com.gamesbacklog.core.FriendPick
import com.gamesbacklog.core.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Friend backlog that arrived by link, waiting for the compare screen to pick it up. */
object FriendInbox {
    val pending = MutableStateFlow<FriendBacklog?>(null)
}

sealed interface CompareUiState {
    data object Idle : CompareUiState
    data object Loading : CompareUiState
    data class Ready(val comparison: Comparison, val from: String, val shown: Int, val total: Int) : CompareUiState
    data class Error(val message: String) : CompareUiState
}

class CompareViewModel(
    private val repo: BacklogRepository,
    private val context: Context,
) : ViewModel() {

    val state = MutableStateFlow<CompareUiState>(CompareUiState.Idle)
    val added = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            FriendInbox.pending.collect { friend ->
                if (friend != null) {
                    FriendInbox.pending.value = null
                    openLink(friend)
                }
            }
        }
    }

    private fun openLink(friend: FriendBacklog) {
        state.value = CompareUiState.Loading
        added.value = emptySet()
        viewModelScope.launch {
            val c = repo.compareWith(friend.games)
            state.value = CompareUiState.Ready(c, friend.from, friend.games.size, friend.total)
        }
    }

    fun open(uri: android.net.Uri) {
        state.value = CompareUiState.Loading
        added.value = emptySet()
        viewModelScope.launch(Dispatchers.IO) {
            state.value = runCatching { repo.compareWith(readText(context, uri)) }.fold(
                onSuccess = { CompareUiState.Ready(it, "", -1, -1) },
                onFailure = { CompareUiState.Error(it.message ?: "Não foi possível ler o arquivo.") },
            )
        }
    }

    fun add(game: Game, from: String) {
        added.update { it + game.title }
        viewModelScope.launch {
            repo.add(Game(title = game.title, coverUrl = game.coverUrl, platform = game.platform, genres = game.genres, themes = game.themes))
            repo.addFriendPick(FriendPick(game.title, from, game.coverUrl))
        }
    }
}

/** Opens the share sheet with a link to a summary of this backlog. */
suspend fun shareBacklog(context: Context, repo: BacklogRepository) {
    val url = repo.friendLink(FriendLink.LINK_MAX)
    val text = FriendLink.message(repo.currentProfileName(), url)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Compartilhar meus jogos"))
}

private fun qrBitmap(text: String): android.graphics.Bitmap {
    val hints = mapOf(
        com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L,
        com.google.zxing.EncodeHintType.MARGIN to 2,
    )
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, hints)
    val pixels = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return android.graphics.Bitmap.createBitmap(pixels, m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888)
}

@Composable
fun QrDialog(onDismiss: () -> Unit) {
    val repo = LocalRepository.current
    val qr by produceState<Pair<android.graphics.Bitmap, Int>?>(null) {
        value = withContext(Dispatchers.Default) {
            val url = repo.friendLink(FriendLink.QR_MAX)
            val count = runCatching { FriendLink.decode(url.substringAfter('#')) }.getOrNull()
            qrBitmap(url) to (count?.let { if (it.games.size < it.total) it.games.size else -1 } ?: -1)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        title = { Text("Meus jogos") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val q = qr
                if (q == null) {
                    Loading(Modifier.fillMaxWidth().aspectRatio(1f))
                } else {
                    Image(
                        q.first.asImageBitmap(),
                        "QR code dos meus jogos",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White, RoundedCornerShape(12.dp)).padding(8.dp),
                    )
                }
                Text(
                    "Peça para o amigo apontar a câmera do celular. O link abre a comparação no app dele.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
                q?.second?.takeIf { it > 0 }?.let {
                    Text(
                        "O QR leva os $it jogos principais (jogando e finalizados primeiro). O link enviado leva mais.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
    )
}

/** Name the friend sees on links ("Compare com o backlog de ..."), saved as you type. */
@Composable
fun ProfileNameField(modifier: Modifier = Modifier) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { name = repo.profileName.first() }
    OutlinedTextField(
        value = name.orEmpty(),
        onValueChange = {
            name = it.take(40)
            scope.launch { repo.setProfileName(it) }
        },
        enabled = name != null,
        singleLine = true,
        label = { Text("Seu nome nos links") },
        placeholder = { Text("Ex.: Mateus") },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun ShareBacklogCard(modifier: Modifier = Modifier) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showQr by remember { mutableStateOf(false) }
    SectionCard("Enviar os meus jogos", modifier) {
        Text(
            "Seu amigo recebe um link com o resumo dos seus jogos e vê o que vocês têm em comum. Não precisa de conta nem de servidor.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        ProfileNameField()
        FlowRow(horizontalArrangement = SpacedRow, modifier = Modifier.padding(top = 12.dp)) {
            Button(onClick = { scope.launch { shareBacklog(context, repo) } }) {
                Icon(Icons.Rounded.Share, null)
                Text("  Enviar link")
            }
            OutlinedButton(onClick = { showQr = true }) {
                Icon(Icons.Rounded.QrCode2, null)
                Text("  Mostrar QR")
            }
        }
    }
    if (showQr) QrDialog { showQr = false }
}

@Composable
fun CompareScreen(onOpenPicks: () -> Unit) {
    val repo = LocalRepository.current
    val context = LocalContext.current.applicationContext
    val vm: CompareViewModel = viewModel { CompareViewModel(repo, context) }
    val state by vm.state.collectAsState()
    val added by vm.added.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.open(uri) }
    val pick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        when (val s = state) {
            CompareUiState.Idle -> {
                item { ShareBacklogCard() }
                item {
                    SectionCard("Comparar com o de um amigo") {
                        Text(
                            "Toque no link que o amigo mandou (ou leia o QR dele com a câmera) e a comparação abre aqui. " +
                                "Também dá para abrir um backup .json exportado em Ajustes > Backup.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = SpacedRow, modifier = Modifier.padding(top = 8.dp)) {
                            TextButton(onClick = pick) {
                                Icon(Icons.Rounded.FileOpen, null)
                                Text("  Abrir arquivo .json")
                            }
                            TextButton(onClick = onOpenPicks) {
                                Icon(Icons.Rounded.Recommend, null)
                                Text("  Indicados por amigos")
                            }
                        }
                    }
                }
            }
            CompareUiState.Loading -> item { Loading(Modifier.fillMaxWidth().padding(48.dp)) }
            is CompareUiState.Error -> item {
                MessageCard(s.message, Modifier.fillMaxWidth()) { TextButton(onClick = pick) { Text("Escolher outro arquivo") } }
            }
            is CompareUiState.Ready -> readyContent(s, added, onAdd = { vm.add(it, s.from) }, onOpenPicks = onOpenPicks)
        }
    }
}

private fun LazyListScope.readyContent(
    s: CompareUiState.Ready,
    added: Set<String>,
    onAdd: (Game) -> Unit,
    onOpenPicks: () -> Unit,
) {
    val c = s.comparison
    val friend = s.from.ifBlank { "Amigo" }
    item {
        SectionCard(if (s.from.isBlank()) "Resumo" else "Você e ${s.from}") {
            Row(Modifier.fillMaxWidth()) {
                Summary("${c.common.size}", "em comum", Modifier.weight(1f))
                Summary("${c.onlyFriend.size}", "só do amigo", Modifier.weight(1f))
                Summary("${c.onlyMine}", "só seus", Modifier.weight(1f))
                Summary(c.affinity?.let { "$it%" } ?: "–", "afinidade", Modifier.weight(1f))
            }
            Text(
                "Afinidade mede o quanto as notas de vocês batem nos jogos que os dois avaliaram.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (s.total > s.shown && s.shown >= 0) {
                Text(
                    "O link trouxe ${s.shown} de ${s.total} jogos (os principais).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    val finished = c.friendFinishedMyQueue
    if (finished.isNotEmpty()) {
        item { Header("$friend finalizou e você ainda quer jogar") }
        itemsIndexed(finished, key = { i, it -> "q-$i-${it.mine.id}" }) { _, pair ->
            GameRow(pair.mine, subtitle = "Na sua fila · ${pair.mine.platform}") {
                ScoreChip(friend, pair.friend.score)
            }
        }
    }

    val gaps = c.scoreGaps
    if (gaps.isNotEmpty()) {
        item { Header("Notas bem diferentes") }
        itemsIndexed(gaps, key = { i, it -> "d-$i-${it.mine.id}" }) { _, pair -> ComparedRow(pair, friend) }
    }

    if (c.onlyFriend.isNotEmpty()) {
        item { Header("Só $friend tem") }
        itemsIndexed(c.onlyFriend, key = { i, it -> "f-$i-${it.title}" }) { _, game ->
            GameRow(game, subtitle = statusLabel(game)) {
                ScoreChip(friend, game.score)
                if (game.title in added) {
                    Icon(Icons.Rounded.Check, "Adicionado", tint = MaterialTheme.colorScheme.secondary)
                } else {
                    FilledTonalButton(onClick = { onAdd(game) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Quero jogar") }
                }
            }
        }
        if (added.isNotEmpty()) item {
            TextButton(onClick = onOpenPicks) { Text("Ver em Indicados por amigos") }
        }
    }

    if (c.common.isNotEmpty()) {
        item { Header("Todos em comum") }
        itemsIndexed(c.common, key = { i, it -> "c-$i-${it.mine.id}" }) { _, pair -> ComparedRow(pair, friend) }
    }
}

private fun statusLabel(g: Game) = when {
    g.playing -> "Jogando"
    g.dropped -> "Abandonado"
    g.played -> "Finalizado" + if (g.platinumed) " · Platinado" else ""
    else -> "Na fila"
} + " · " + g.platform

@Composable
private fun ComparedRow(pair: ComparedGame, friend: String) {
    GameRow(pair.mine) {
        ScoreChip("Você", pair.mine.score)
        ScoreChip(friend, pair.friend.score)
    }
}

@Composable
private fun Summary(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Header(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ScoreChip(label: String, score: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp).padding(horizontal = 2.dp)) {
        Text(if (score > 0) formatScore(score) else "–", fontWeight = FontWeight.Bold, color = Palette.scoreColor(score))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GameRow(game: Game, subtitle: String? = null, trailing: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game.coverUrl, Modifier.width(52.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(game.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle ?: game.platform, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) { trailing() }
        }
    }
}
