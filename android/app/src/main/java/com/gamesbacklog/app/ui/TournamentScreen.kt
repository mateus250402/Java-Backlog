package com.gamesbacklog.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.random.Random
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.Mood
import com.gamesbacklog.core.TournamentState

@Composable
fun TournamentScreen(onOpenGame: (Long) -> Unit, onAdd: () -> Unit) {
    val repo = LocalRepository.current
    val vm: TournamentViewModel = viewModel { TournamentViewModel(repo) }
    val queue by vm.queue.collectAsState()
    val mood by vm.mood.collectAsState()
    val candidates by vm.candidates.collectAsState()
    val selected by vm.selected.collectAsState()
    val state by vm.state.collectAsState()

    BackHandler(enabled = state != null) { vm.reset() }

    when (val s = state) {
        null -> Selection(queue, mood, vm::selectMood, candidates, selected, vm::toggle, vm::selectAll, vm::start, vm::draw, onAdd)
        is TournamentState.Battle -> Battle(s, vm::vote, vm::reset)
        is TournamentState.Winner -> {
            var revealed by remember(s.drawId, s.game.id) { mutableStateOf(!s.drawn) }
            if (revealed) {
                Winner(s.game, s.drawn, { onOpenGame(s.game.id) }, vm::reset, vm::draw)
            } else {
                DrawSpin(remember(s.drawId) { vm.drawPool() }, s.game) { revealed = true }
            }
        }
    }
}

@Composable
private fun Selection(
    queue: List<Game>?,
    mood: Mood?,
    onMood: (Mood?) -> Unit,
    candidates: List<Game>?,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onStart: () -> Unit,
    onDraw: () -> Unit,
    onAdd: () -> Unit,
) {
    if (queue == null || candidates == null) return Loading()
    if (queue.size < 2) {
        EmptyState(
            Icons.Rounded.EmojiEvents,
            "Precisa de pelo menos 2 jogos na fila",
            "O torneio usa os jogos marcados como \"Quero jogar\".",
        ) { Button(onClick = onAdd) { Text("Adicionar jogo") } }
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    "Escolha os candidatos para um mata-mata em chaves, ou sorteie um jogo direto. Sem seleção, o sorteio usa toda a lista abaixo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoodPicker(queue, mood, onMood)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${selected.size} de ${candidates.size} selecionados", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    val allSelected = selected.size == candidates.size
                    TextButton(onClick = { onSelectAll(!allSelected) }) { Text(if (allSelected) "Limpar" else "Selecionar todos") }
                }
            }
            if (candidates.isEmpty()) item {
                Text(
                    "Nenhum jogo da fila combina com esse humor.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            items(candidates, key = { it.id }) { game ->
                val checked = game.id in selected
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = if (checked) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth().clickable { onToggle(game.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Cover(game.coverUrl, Modifier.width(54.dp).aspectRatio(3f / 4f))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(game.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.platform, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Checkbox(checked = checked, onCheckedChange = { onToggle(game.id) })
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onDraw, enabled = candidates.isNotEmpty(), modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Rounded.Casino, null, Modifier.size(18.dp))
                    Text("  Sortear", maxLines = 1)
                }
                Button(
                    onClick = onStart,
                    enabled = selected.size >= 2,
                    modifier = Modifier.weight(1.6f).height(52.dp),
                ) { Text(if (selected.size < 2) "Selecione 2+ para duelar" else "Duelar (${selected.size})", maxLines = 1) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodPicker(queue: List<Game>, mood: Mood?, onMood: (Mood?) -> Unit) {
    val counts = remember(queue) { Mood.entries.associateWith { m -> Mood.filter(queue, m) { it.timeToBeat }.size } }
    Text(
        "Com qual humor?",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = mood == null, onClick = { onMood(null) }, label = { Text("Qualquer") })
        Mood.entries.forEach { m ->
            val count = counts[m] ?: 0
            FilterChip(
                selected = mood == m,
                onClick = { onMood(if (mood == m) null else m) },
                enabled = count > 0 || mood == m,
                label = { Text("${m.label} · $count") },
            )
        }
    }
    mood?.let {
        Text(
            it.hint + if (it == Mood.SHORT) " (até 12 h pelo IGDB, ou pelo gênero)" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Battle(battle: TournamentState.Battle, onVote: (Game) -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Qual você prefere jogar?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { battle.progress },
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
        )
        Text(
            "${battle.roundName} · duelo ${battle.matchInRound} de ${battle.matchesInRound} · ${battle.decided} de ${battle.totalMatches} no total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        AnimatedContent(battle, label = "battle", modifier = Modifier.fillMaxWidth()) { b ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BattleCard(b.left, Modifier.weight(1f)) { onVote(b.left) }
                    BattleCard(b.right, Modifier.weight(1f)) { onVote(b.right) }
                }
                Box(
                    Modifier.size(48.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("VS", color = MaterialTheme.colorScheme.onTertiary, fontWeight = FontWeight.Black) }
            }
        }
        Text("Toque no jogo que você prefere.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
        TextButton(onClick = onCancel) { Text("Cancelar torneio") }
    }
}

@Composable
private fun BattleCard(game: Game, modifier: Modifier, onClick: () -> Unit) {
    val colors = platformColors(game.platform, played = true, platinumed = false)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier.clickable(onClickLabel = "Escolher ${game.title}", onClick = onClick),
    ) {
        Cover(game.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(game.title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Pill(game.platform, colors.border, androidx.compose.ui.graphics.Color.White, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun DrawSpin(pool: List<Game>, winner: Game, onDone: () -> Unit) {
    var shown by remember(winner) { mutableStateOf(pool.randomOrNull() ?: winner) }
    LaunchedEffect(winner) {
        val steps = 26
        for (i in 0 until steps) {
            val t = i / steps.toFloat()
            delay((45 + 420 * t * t * t).toLong())
            val options = pool.filter { it.id != shown.id }
            shown = if (i == steps - 1 || options.isEmpty()) winner else options.random()
        }
        delay(450)
        onDone()
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🎲 Sorteando...", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.tertiary),
            modifier = Modifier.fillMaxWidth(0.62f),
        ) {
            AnimatedContent(
                targetState = shown,
                transitionSpec = {
                    (slideInVertically { -it / 2 } + fadeIn(tween(90))) togetherWith (slideOutVertically { it / 2 } + fadeOut(tween(90)))
                },
                label = "spin",
            ) { game ->
                Column {
                    Cover(game.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                    Text(
                        game.title,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Confetti(modifier: Modifier = Modifier) {
    val colors = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary, Palette.PlatinumGradient[1], androidx.compose.ui.graphics.Color(0xFFF28B82),
    )
    val particles = remember {
        List(70) {
            val angle = Random.nextDouble(-Math.PI * 0.95, -Math.PI * 0.05)
            val speed = Random.nextDouble(0.55, 1.25)
            floatArrayOf(
                (kotlin.math.cos(angle) * speed).toFloat(),
                (kotlin.math.sin(angle) * speed).toFloat(),
                Random.nextFloat() * 360f,
                Random.nextInt(5).toFloat(),
                Random.nextFloat() * 0.5f + 0.5f,
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2200, easing = LinearEasing)) }
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val origin = Offset(size.width / 2, size.height * 0.35f)
        val scale = size.minDimension * 0.9f
        particles.forEach { p ->
            val x = origin.x + p[0] * scale * t
            val y = origin.y + p[1] * scale * t + 1.4f * scale * t * t
            rotate(p[2] + 720f * t * p[4], Offset(x, y)) {
                drawRect(
                    colors[p[3].toInt()].copy(alpha = 1f - t),
                    topLeft = Offset(x - 6f, y - 3f),
                    size = Size(12f * p[4] + 6f, 6f),
                )
            }
        }
    }
}

@Composable
private fun Winner(game: Game, drawn: Boolean, onOpenGame: () -> Unit, onNew: () -> Unit, onDrawAgain: () -> Unit) {
    val pop = remember(game.id) { Animatable(0.6f) }
    LaunchedEffect(game.id) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (drawn) "🎲 O sorteado foi..." else "🎉 Temos um vencedor!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Card(
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.tertiary),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clickable(onClickLabel = "Ver ${game.title}", onClick = onOpenGame),
        ) {
            Cover(game.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(game.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("Comece a jogar este hoje!", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth(0.75f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenGame, modifier = Modifier.fillMaxWidth()) { Text("Ver jogo") }
            OutlinedButton(onClick = if (drawn) onDrawAgain else onNew, modifier = Modifier.fillMaxWidth()) {
                Text(if (drawn) "Sortear de novo" else "Novo torneio")
            }
            if (drawn) TextButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("Voltar à seleção") }
        }
    }
    key(game.id) { Confetti(Modifier.fillMaxSize()) }
    }
}
