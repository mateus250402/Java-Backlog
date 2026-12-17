package com.gamesbacklog.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.DuelRating
import com.gamesbacklog.core.DuelSuggestion
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.ScoreDuel
import kotlinx.coroutines.launch

/**
 * "Duelo de notas": two played games side by side, the user taps the better one.
 * The current scores stay hidden so they don't anchor the choice.
 */
@Composable
fun DuelScreen(onOpenGame: (Long) -> Unit) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val games by repo.games.collectAsState(initial = null)
    val ratings by repo.duelRatings.collectAsState(initial = null)
    val originals by repo.duelOriginals.collectAsState(initial = emptyMap())
    val context = androidx.compose.ui.platform.LocalContext.current
    fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
    val backupPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                repo.restoreScoresFromBackup(text)
            }.onSuccess { toast(if (it == 0) "Nenhuma nota diferente no backup." else "$it notas voltaram às do backup.") }
                .onFailure { toast("Não deu para ler esse backup.") }
        }
    }
    var showSuggestions by remember { mutableStateOf(false) }

    val g = games ?: return Loading()
    val r = ratings ?: return Loading()
    val pool = remember(g) { ScoreDuel.eligible(g) }
    if (pool.size < 2) {
        EmptyState(Icons.Rounded.SportsEsports, "Poucos jogos com nota", "O duelo compara jogos que você já jogou e avaliou. Dê nota a pelo menos dois.")
        return
    }
    val suggestions = remember(g, r, originals) { ScoreDuel.suggestions(g, r, originals) }

    BackHandler(showSuggestions) { showSuggestions = false }
    AnimatedContent(showSuggestions, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "duel") { list ->
        if (list) {
            SuggestionList(
                suggestions = suggestions,
                onOpenGame = onOpenGame,
                onAccept = { items -> scope.launch { repo.acceptDuelScores(items.map { it.game to it.suggested }) } },
                onReset = { scope.launch { repo.setDuelRatings(emptyMap()) } },
                acceptedCount = originals.size,
                onUndo = { scope.launch { toast("${repo.undoDuelScores()} notas voltaram ao que eram antes do Duelo.") } },
                onRestoreBackup = { backupPicker.launch(arrayOf("*/*")) },
            )
        } else {
            DuelArena(
                games = g,
                pool = pool,
                ratings = r,
                ready = suggestions.count { it.suggested != it.current },
                onSave = { scope.launch { repo.setDuelRatings(it) } },
                onShowSuggestions = { showSuggestions = true },
            )
        }
    }
}

@Composable
private fun DuelArena(
    games: List<Game>,
    pool: List<Game>,
    ratings: Map<Long, DuelRating>,
    ready: Int,
    onSave: (Map<Long, DuelRating>) -> Unit,
    onShowSuggestions: () -> Unit,
) {
    val recent = remember { mutableStateListOf<String>() }
    val undo = remember { mutableStateListOf<Map<Long, DuelRating>>() }
    var skip by remember { mutableIntStateOf(0) }
    val pair = remember(ratings.values.sumOf { it.duels }, skip) {
        ScoreDuel.nextPair(games, ratings, recent.toSet())
    } ?: return
    val (left, right) = pair
    val totalDuels = ratings.values.sumOf { it.duels } / 2
    val rankedGames = pool.count { (ratings[it.id]?.duels ?: 0) >= ScoreDuel.MIN_DUELS }

    fun decide(winner: Game, loser: Game, draw: Boolean = false) {
        undo.add(ratings)
        if (undo.size > 20) undo.removeAt(0)
        recent.add(ScoreDuel.pairKey(winner, loser))
        if (recent.size > 30) recent.removeAt(0)
        onSave(ScoreDuel.record(ratings, winner, loser, draw))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Qual foi melhor pra você?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Não pense no que o jogo propôs, e sim em qual você recomendaria primeiro a um amigo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(progress = { rankedGames.toFloat() / pool.size }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Text(
                "$totalDuels duelos · $rankedGames de ${pool.size} jogos já têm nota sugerida",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DuelCard(left, Modifier.weight(1f)) { decide(left, right) }
            DuelCard(right, Modifier.weight(1f)) { decide(right, left) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { decide(left, right, draw = true) }, modifier = Modifier.weight(1f)) { Text("Empate") }
            OutlinedButton(onClick = { recent.add(ScoreDuel.pairKey(left, right)); skip++ }, modifier = Modifier.weight(1f)) { Text("Pular") }
            IconButton(onClick = { undo.removeLastOrNull()?.let(onSave) }, enabled = undo.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Rounded.Undo, "Desfazer")
            }
        }
        Button(onClick = onShowSuggestions, enabled = ready > 0, modifier = Modifier.fillMaxWidth()) {
            Text(if (ready > 0) "Ver notas sugeridas ($ready)" else "Faça mais duelos para ver sugestões")
            if (ready > 0) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DuelCard(game: Game, modifier: Modifier, onPick: () -> Unit) {
    Surface(
        onClick = onPick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(MaterialTheme.colorScheme.surfaceVariant)) {
                AsyncImage(game.coverUrl, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.padding(10.dp)) {
                Text(game.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(game.platform, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SuggestionList(
    suggestions: List<DuelSuggestion>,
    onOpenGame: (Long) -> Unit,
    onAccept: (List<DuelSuggestion>) -> Unit,
    onReset: () -> Unit,
    acceptedCount: Int,
    onUndo: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    var confirmUndo by remember { mutableStateOf(false) }
    val changes = suggestions.filter { it.suggested != it.current }
    var confirmAll by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            SectionCard("Notas sugeridas") {
                val now = suggestions.map { it.current }.average()
                val next = suggestions.map { it.suggested }.average()
                Text(
                    if (suggestions.isEmpty()) "Nenhum jogo duelou o bastante ainda."
                    else "Média destes ${suggestions.size} jogos: ${formatScore(round1(now))} hoje → ${formatScore(round1(next))} pelo seu ranking.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "A nota vem da posição no ranking (de 4 a 10), misturada com a sua nota atual: quanto mais duelos o jogo tiver, mais o ranking pesa. Toque em ✓ para aceitar só uma.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { confirmAll = true }, enabled = changes.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Text("Aceitar todas (${changes.size})")
                    }
                    TextButton(onClick = { confirmReset = true }) { Text("Recomeçar") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (acceptedCount > 0) {
                        TextButton(onClick = { confirmUndo = true }) { Text("Desfazer aceitas ($acceptedCount)") }
                    }
                    TextButton(onClick = onRestoreBackup) { Text("Restaurar de um backup") }
                }
            }
        }
        if (changes.isEmpty()) {
            item {
                Text(
                    "Tudo em dia: as notas já batem com o seu ranking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
            }
        }
        items(changes, key = { it.game.id }) { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpenGame(s.game.id) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    s.game.coverUrl, null,
                    Modifier.size(width = 42.dp, height = 56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(s.game.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatScore(s.current), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  →  ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatScore(s.suggested), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Palette.scoreColor(s.suggested))
                        Spacer(Modifier.width(8.dp))
                        Text("${s.duels} duelos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { onAccept(listOf(s)) }) { Icon(Icons.Rounded.Check, "Aceitar", tint = MaterialTheme.colorScheme.primary) }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Aceitar ${changes.size} notas?") },
            text = { Text("A nota de cada jogo passa a ser a sugerida. Você ainda pode mudar qualquer uma na tela do jogo.") },
            confirmButton = { TextButton(onClick = { confirmAll = false; onAccept(changes) }) { Text("Aceitar") } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancelar") } },
        )
    }
    if (confirmUndo) {
        AlertDialog(
            onDismissRequest = { confirmUndo = false },
            title = { Text("Desfazer notas aceitas?") },
            text = { Text("Os $acceptedCount jogos voltam à nota que tinham antes do Duelo. O ranking dos duelos continua.") },
            confirmButton = { TextButton(onClick = { confirmUndo = false; onUndo() }) { Text("Desfazer") } },
            dismissButton = { TextButton(onClick = { confirmUndo = false }) { Text("Cancelar") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Recomeçar os duelos?") },
            text = { Text("Apaga o ranking dos duelos. As notas dos jogos não mudam.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; onReset() }) { Text("Recomeçar") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
}

private fun round1(v: Double) = Math.round(v * 10) / 10.0
