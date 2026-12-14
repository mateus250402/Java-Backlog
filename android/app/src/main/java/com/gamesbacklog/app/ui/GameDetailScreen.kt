@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game

@Composable
fun GameDetailScreen(id: Long, onBack: () -> Unit, onDelete: (Game) -> Unit, onSaved: () -> Unit) {
    val repo = LocalRepository.current
    val vm: GameDetailViewModel = viewModel(key = "game-$id") { GameDetailViewModel(repo, id) }
    val stored by vm.game.collectAsState()
    val info by vm.info.collectAsState()
    val collections by vm.collections.collectAsState()
    var draft by remember { mutableStateOf<Game?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showCover by remember { mutableStateOf(false) }

    val scroll = rememberScrollState()
    // A barra superior ganha fundo e título quando a capa sai de vista, para não cobrir o conteúdo.
    val barSolid by remember { derivedStateOf { scroll.value > 700 } }
    var showSessionSheet by remember { mutableStateOf(false) }
    val logSession = rememberSessionLogger()
    var lastStored by remember { mutableStateOf<Game?>(null) }
    LaunchedEffect(stored) {
        val s = stored ?: return@LaunchedEffect
        val d = draft
        val prev = lastStored
        draft = when {
            d == null || d == prev -> s
            // A session changed hours/progress in the database: keep the user's other unsaved edits.
            prev != null && (prev.hours != s.hours || prev.playing != s.playing) -> d.copy(hours = s.hours, playing = s.playing)
            else -> d
        }
        lastStored = s
    }
    val game = draft ?: return Loading()
    val changed = stored != null && game != stored

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Box(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().height(400.dp)) {
                Cover(game.coverUrl, Modifier.fillMaxSize().blur(28.dp).alpha(0.55f))
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background)),
                    ),
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(210.dp)
                        .aspectRatio(3f / 4f)
                        .clickable(onClickLabel = "Ver capa em tela cheia") { showCover = true },
                ) {
                    Box {
                        Cover(game.coverUrl, Modifier.fillMaxSize(), hiRes = true)
                        if (game.platinumed) PlatinumBadge(Modifier.align(Alignment.TopEnd).padding(8.dp), size = 36.dp)
                    }
                }
            }

            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    game.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                val update: (Game) -> Unit = { draft = it }
                val igdbId = game.igdbId ?: info?.id
                val awaited = !game.played && rememberIsAwaited(igdbId)
                // Each status puts first what is used most in it; platform and status always go last.
                when {
                    game.playing -> {
                        SectionCard("Progresso") { PlayingProgress(game, update) }
                        GameSessionsCard(game) { showSessionSheet = true }
                        info?.let { GameAboutCard(it) }
                        info?.let { GameRatingsCard(it) }
                    }
                    game.played -> {
                        ScoreCard(game, update)
                        SectionCard("Campanha") {
                            TimeToBeatLine(game)
                            Spacer(Modifier.height(8.dp))
                            ProgressFields(game, update)
                        }
                        GameSessionsCard(game) { showSessionSheet = true }
                        info?.let { GameRatingsCard(it) }
                        info?.let { GameAboutCard(it) }
                    }
                    awaited -> {
                        ReleaseBanner(igdbId)
                        GameAboutCard(info) {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReviewButton(game.title, Modifier.weight(1f), trailer = true)
                                ReviewButton(game.title, Modifier.weight(1f))
                            }
                        }
                    }
                    else -> {
                        TimeToBeatLine(game)
                        info?.let { GameRatingsCard(it) }
                        GameAboutCard(info) {
                            ReviewButton(game.title, Modifier.fillMaxWidth().padding(top = 8.dp))
                        }
                        Button(
                            onClick = {
                                val started = game.withStatus(PlayStatus.PLAYING)
                                draft = started
                                vm.save(started) {}
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp))
                            Text("  Começar a jogar")
                        }
                        PriceButton(game.title, game.platform, Modifier.fillMaxWidth())
                    }
                }
                GameCollectionsSection(
                    gameId = game.id,
                    collections = collections,
                    onToggle = { cid, inside -> vm.setInCollection(cid, game.id, inside) },
                    onCreate = { vm.createCollection(it, game.id) },
                )
                PlatformCard(game, update)
                StatusCard(game, update)
                Spacer(Modifier.navigationBarsPadding().height(8.dp))
            }
        }

        val barColor by animateColorAsState(
            if (barSolid) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent, label = "detailBar",
        )
        Row(
            Modifier.fillMaxWidth().background(barColor).statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                androidx.compose.animation.AnimatedVisibility(visible = barSolid, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        game.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ShareIconButton(game.title, info?.id, game.coverUrl, filled = true)
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = { confirmDelete = true },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) { Icon(Icons.Rounded.DeleteOutline, "Excluir jogo") }
        }

    }
    androidx.compose.animation.AnimatedVisibility(visible = changed) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 12.dp) {
            Button(
                onClick = { vm.save(game, onSaved) },
                                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .height(52.dp),
            ) { Text("Salvar alterações") }
        }
    }
    }

    if (showSessionSheet) {
        SessionSheet(gameId = id, onDismiss = { showSessionSheet = false }, onConfirm = logSession)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text("Excluir jogo?") },
            text = { Text("\"${stored?.title ?: game.title}\" sai do seu backlog. Você pode desfazer logo em seguida.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; stored?.let(onDelete) }) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    if (showCover && !game.coverUrl.isNullOrBlank()) {
        Dialog(onDismissRequest = { showCover = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).clickable { showCover = false },
                contentAlignment = Alignment.Center,
            ) {
                Cover(game.coverUrl, Modifier.fillMaxWidth().padding(16.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Fit, hiRes = true)
                IconButton(onClick = { showCover = false }, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                    Icon(Icons.Rounded.Close, "Fechar", tint = Color.White)
                }
            }
        }
    }
}

/** Hours played against the IGDB time to beat, with a bar, then the editable hours. */
@Composable
private fun PlayingProgress(game: Game, onChange: (Game) -> Unit) {
    val ttb = game.timeToBeat?.takeIf { it > 0.0 }
    val played = game.hours ?: 0.0
    if (ttb != null) {
        val fraction = (played / ttb).toFloat().coerceIn(0f, 1f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${Math.round(fraction * 100)}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(12.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.weight(1f).height(8.dp).clip(MaterialTheme.shapes.small),
            )
        }
        Spacer(Modifier.height(8.dp))
        TimeToBeatLine(game)
        Spacer(Modifier.height(8.dp))
    }
    ProgressFields(game, onChange)
}

/** IGDB average time to beat, compared with the hours the user logged. */
@Composable
private fun TimeToBeatLine(game: Game) {
    val ttb = game.timeToBeat?.takeIf { it > 0.0 } ?: return
    fun h(v: Double) = formatHours(Math.round(v).toDouble().coerceAtLeast(1.0))
    val played = game.hours?.takeIf { it > 0.0 }
    val text = when {
        game.played && played != null -> "Você levou ${formatHours(played)}. Média para zerar: ${h(ttb)}"
        played != null && played < ttb -> "Média para zerar: ${h(ttb)}. Faltam cerca de ${h(ttb - played)}"
        else -> "Média para zerar: ${h(ttb)} (história principal)"
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Schedule, null, Modifier.padding(end = 6.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
