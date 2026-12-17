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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import com.gamesbacklog.app.data.TROPHY_PLATFORMS
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.PlatinumDifficulty
import com.gamesbacklog.core.Sessions
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune

@Composable
fun GameDetailScreen(id: Long, onBack: () -> Unit, onDelete: (Game) -> Unit, onSaved: () -> Unit, onOpenDiary: () -> Unit = {}, onOpenTrophies: () -> Unit = {}, onChangedChange: (Boolean) -> Unit = {}) {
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
    LaunchedEffect(changed) { onChangedChange(changed) }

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
                // Only the score is open up front; everything else sits in groups that start closed,
                // each with a one-line summary. Each status puts first what is used most in it.
                val trophies = game.platform in TROPHY_PLATFORMS
                val trophySection: @Composable () -> Unit = {
                    if (trophies) {
                        CollapsibleSection("trophies", "Troféus", Icons.Rounded.EmojiEvents, rememberTrophySummary(game.id)) {
                            GameTrophyCard(game, onOpenTrophies)
                        }
                    }
                }
                val diarySection: @Composable () -> Unit = {
                    CollapsibleSection("diary", "Diário", Icons.Rounded.PhotoLibrary, rememberDiarySummary(game.id)) {
                        GameDiaryCard(game.id, onOpenDiary)
                    }
                }
                // Hours, finish date and sessions together: one group for everything about time played.
                val timeSection: @Composable (String) -> Unit = { title ->
                    val sessions = rememberSessionsSummary(game.id)
                    CollapsibleSection("time", title, Icons.Rounded.Schedule, listOfNotNull(timeSummary(game), sessions).joinToString(" · ")) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            ProgressFields(game, update)
                            SectionTitle("Sessões")
                            GameSessionsCard(game) { showSessionSheet = true }
                        }
                    }
                }
                val aboutSection: @Composable () -> Unit = {
                    if (info != null || (game.timeToBeat ?: 0.0) > 0.0) {
                        CollapsibleSection("about", "Sobre o jogo", Icons.Rounded.Info, aboutSummary(info, game)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                GameRatingsCard(info, game.timeToBeat)
                                info?.let { GameAboutCard(it) }
                            }
                        }
                    }
                }
                val extrasSection: @Composable (Boolean, Boolean) -> Unit = { price, trailer ->
                    CollapsibleSection("extras", "Trilha, guias e vídeos", Icons.Rounded.LibraryMusic, "Trilha sonora no Spotify, detonado, guia de troféus") {
                        GameExtras(game, showPrice = price, showTrailer = trailer)
                    }
                }
                when {
                    game.playing -> {
                        WhereILeftCard(game.id)
                        timeSection("Tempo de jogo")
                        trophySection()
                        diarySection()
                        aboutSection()
                        extrasSection(false, false)
                    }
                    game.played -> {
                        ScoreCard(game, update)
                        trophySection()
                        diarySection()
                        timeSection("Campanha")
                        aboutSection()
                        extrasSection(false, false)
                    }
                    awaited -> {
                        ReleaseBanner(igdbId)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReviewButton(game.title, Modifier.weight(1f), trailer = true)
                            ReviewButton(game.title, Modifier.weight(1f))
                        }
                        aboutSection()
                    }
                    else -> {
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
                        aboutSection()
                        if (trophies) {
                            CollapsibleSection("platinum", "Platina", Icons.Rounded.EmojiEvents, rememberTrophySummary(game.id) ?: "Dificuldade e lista de troféus") {
                                GameTrophyCard(game, onOpenTrophies)
                            }
                        }
                        extrasSection(true, false)
                    }
                }
                CollapsibleSection(
                    "organize", "Status, plataforma e coleções", Icons.Rounded.Tune,
                    listOfNotNull(
                        game.status().label,
                        game.platform,
                        collections.count { game.id in it.gameIds }.takeIf { it > 0 }?.let { if (it == 1) "1 coleção" else "$it coleções" },
                    ).joinToString(" · "),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SectionTitle("Status")
                        StatusCard(game, update)
                        SectionTitle("Plataforma")
                        PlatformCard(game, update)
                        SectionTitle("Coleções")
                        GameCollectionsSection(
                            gameId = game.id,
                            collections = collections,
                            onToggle = { cid, inside -> vm.setInCollection(cid, game.id, inside) },
                            onCreate = { vm.createCollection(it, game.id) },
                        )
                    }
                }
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
        SessionSheet(gameId = id, onDismiss = { showSessionSheet = false }, onConfirm = logSession, lockGame = true)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text("Excluir jogo?") },
            text = { Text("\"${stored?.title ?: game.title}\" sai dos seus jogos. Você pode desfazer logo em seguida.") },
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

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

/** "12/45 · 26% · Platina difícil"; null while the game has no list. */
@Composable
private fun rememberTrophySummary(gameId: Long): String? {
    val store = trophyStore()
    val data by remember(gameId) { store.forGame(gameId) }.collectAsState(initial = null)
    val d = data ?: return null
    val difficulty = if (d.complete) null else PlatinumDifficulty.of(d.platinumRarity())
    return listOfNotNull(
        "${d.earned}/${d.total}",
        "${d.percent}%",
        if (d.complete) "completo 🏆" else difficulty?.let { "platina ${it.label.lowercase()}" },
    ).joinToString(" · ")
}

@Composable
private fun rememberDiarySummary(gameId: Long): String {
    val store = diaryStore()
    val photos by remember(gameId) { store.photos(gameId) }.collectAsState(initial = emptyList())
    return when (photos.size) {
        0 -> "Nenhuma foto ainda"
        1 -> "1 foto"
        else -> "${photos.size} fotos"
    }
}

@Composable
private fun rememberSessionsSummary(gameId: Long): String? {
    val repo = LocalRepository.current
    val sessions by remember(gameId) { repo.sessionsFor(gameId) }.collectAsState(initial = emptyList())
    if (sessions.isEmpty()) return null
    val n = sessions.size
    return "$n ${if (n == 1) "sessão" else "sessões"} · ${Sessions.formatMinutes(sessions.sumOf { it.minutes })}"
}

private fun timeSummary(game: Game): String {
    val hours = game.hours?.takeIf { it > 0 }?.let { formatHours(it) + " jogadas" }
    val ttb = game.timeToBeat?.takeIf { it > 0 }?.let { "~" + formatHours(Math.round(it).toDouble().coerceAtLeast(1.0)) + " para zerar" }
    val finished = game.finishedAt?.takeIf { game.played }?.let { "terminado em " + formatDate(it) }
    return listOfNotNull(hours, finished ?: ttb).joinToString(" · ").ifEmpty { "Horas, data de término e sessões" }
}

private fun aboutSummary(info: GameResult?, game: Game): String =
    listOfNotNull(
        info?.genres?.take(2)?.joinToString(", ")?.takeIf { it.isNotEmpty() },
        info?.year?.toString(),
        info?.criticRating?.let { "crítica ${Math.round(it)}" },
    ).joinToString(" · ").ifEmpty { game.timeToBeat?.takeIf { it > 0 }?.let { "~" + formatHours(Math.round(it).toDouble()) + " para zerar" } ?: "Notas, gêneros e resumo" }
