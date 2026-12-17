package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.data.GamePhoto
import com.gamesbacklog.app.data.TROPHY_PLATFORMS
import com.gamesbacklog.core.Chronicle
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.PlatinumCandidate
import com.gamesbacklog.core.PlatinumHunt
import com.gamesbacklog.core.PlatinumSort
import com.gamesbacklog.core.PlaySession
import com.gamesbacklog.core.Sessions
import com.gamesbacklog.core.TimelineEntry
import com.gamesbacklog.core.TrophyEvent
import com.gamesbacklog.core.TrophyType
import com.gamesbacklog.core.Wrapped
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private val ptBr = Locale.forLanguageTag("pt-BR")
private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", ptBr)
private val dayMonth = DateTimeFormatter.ofPattern("d MMM", ptBr)

/** Everything the history screens are built from; null while loading. */
private data class HistoryData(
    val games: List<Game>,
    val trophies: List<TrophyEvent>,
    val sessions: List<PlaySession>,
    val photos: List<GamePhoto>,
) {
    val photoDates: List<Pair<Long, Long>> get() = photos.map { it.gameId to it.takenAt }
}

@Composable
private fun rememberHistory(): HistoryData? {
    val repo = LocalRepository.current
    val app = LocalContext.current.applicationContext as BacklogApp
    val games by repo.games.collectAsState(initial = null)
    val earned by app.trophies.earned.collectAsState(initial = null)
    val sessions by repo.sessions.collectAsState(initial = null)
    val photos by app.diary.allPhotos.collectAsState(initial = null)
    val g = games ?: return null
    val e = earned ?: return null
    val s = sessions ?: return null
    val p = photos ?: return null
    return remember(g, e, s, p) {
        HistoryData(
            g,
            e.mapNotNull { t -> t.earnedAt?.let { TrophyEvent(t.gameId, it, t.type, t.name, t.rarity, t.iconUrl) } },
            s,
            p,
        )
    }
}

private fun period(entry: TimelineEntry): String {
    val start = entry.start ?: return ""
    val end = entry.end ?: start
    return when {
        start == end -> start.format(DateTimeFormatter.ofPattern("d MMM yyyy", ptBr))
        start.year == end.year && start.month == end.month -> "${start.dayOfMonth}–${end.format(DateTimeFormatter.ofPattern("d MMM yyyy", ptBr))}"
        start.year == end.year -> "${start.format(DateTimeFormatter.ofPattern("MMM", ptBr))} – ${end.format(monthYear)}"
        else -> "${start.format(monthYear)} – ${end.format(monthYear)}"
    }
}

/* ---------------------------------------------------------------- Linha do tempo */

/** Every game played, year by year, with its period, trophies, platinum and diary photos. */
@Composable
fun TimelineScreen(onOpenGame: (Long) -> Unit) {
    val data = rememberHistory() ?: return Loading(Modifier.fillMaxSize())
    val timeline = remember(data) { Chronicle.timeline(data.games, data.trophies, data.sessions, data.photoDates) }
    val photosBy = remember(data) { data.photos.groupBy { it.gameId } }
    val open = remember { mutableStateMapOf<Int, Boolean>() }
    var showUndated by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Pair<List<GamePhoto>, Int>?>(null) }

    if (timeline.years.isEmpty() && timeline.undated.isEmpty()) {
        EmptyState(
            Icons.Rounded.AutoStories,
            "Sua linha do tempo está vazia",
            "Ela se monta com as datas dos troféus, das sessões, das fotos do diário e do dia em que você terminou cada jogo.",
        ) {}
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(
                "Montada com as datas dos troféus, sessões, fotos do diário e do término de cada jogo. Toque num ano para abrir ou fechar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        timeline.years.forEachIndexed { index, year ->
            val isOpen = open[year.year] ?: (index == 0)
            item(key = "y${year.year}") {
                val trophies = year.entries.sumOf { e -> data.trophies.count { it.gameId == e.game.id && it.atYear() == year.year } }
                YearHeader(
                    year.year,
                    listOfNotNull(
                        "${year.entries.size} ${if (year.entries.size == 1) "jogo" else "jogos"}",
                        trophies.takeIf { it > 0 }?.let { "$it troféus" },
                        year.entries.count { it.platinumAt?.year == year.year }.takeIf { it > 0 }?.let { "$it ${if (it == 1) "platina" else "platinas"}" },
                    ).joinToString(" · "),
                    isOpen,
                ) { open[year.year] = !isOpen }
            }
            if (isOpen) {
                items(year.entries, key = { "g${year.year}-${it.game.id}" }) { entry ->
                    val photos = photosBy[entry.game.id].orEmpty()
                    TimelineCard(entry, photos, onClick = { onOpenGame(entry.game.id) }) { i -> viewing = photos to i }
                }
            }
        }
        if (timeline.undated.isNotEmpty()) {
            item(key = "undated") {
                YearHeader(null, "${timeline.undated.size} jogos sem nenhuma data", showUndated) { showUndated = !showUndated }
            }
            if (showUndated) {
                item {
                    Text(
                        "Para entrarem na linha do tempo: marque troféus, registre uma sessão, adicione uma foto ou escolha a data em que terminou.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(timeline.undated, key = { "u${it.id}" }) { g ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onOpenGame(g.id) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(g.coverUrl, Modifier.width(36.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(6.dp)))
                        Text(g.title, Modifier.padding(start = 12.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.platform, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    viewing?.let { (photos, start) -> PhotoViewer(photos, start) { viewing = null } }
}

private fun TrophyEvent.atYear(): Int = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).year

@Composable
private fun YearHeader(year: Int?, summary: String, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onToggle).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            year?.toString() ?: "Sem data",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Rounded.ExpandMore, if (open) "Fechar" else "Abrir", Modifier.rotate(if (open) 180f else 0f))
    }
}

@Composable
private fun TimelineCard(entry: TimelineEntry, photos: List<GamePhoto>, onClick: () -> Unit, onPhoto: (Int) -> Unit) {
    val game = entry.game
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(game.coverUrl, Modifier.width(52.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(game.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${game.platform} · ${period(entry)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val extra = listOfNotNull(
                            entry.trophies.takeIf { it > 0 }?.let { "🏆 $it" },
                            entry.platinumAt?.let { "platina em ${it.format(dayMonth)}" },
                            game.hours?.takeIf { it > 0 }?.let { formatHours(it) },
                            if (game.playing) "jogando" else if (game.dropped) "abandonado" else null,
                        )
                        if (extra.isNotEmpty()) {
                            Text(extra.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (game.score > 0) {
                        Text(formatScore(game.score), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Palette.scoreColor(game.score))
                    }
                }
                if (photos.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        photos.take(4).forEachIndexed { i, p ->
                            AsyncImage(
                                model = p.file,
                                contentDescription = p.caption ?: "Foto do diário",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable { onPhoto(i) },
                            )
                        }
                        repeat(4 - photos.take(4).size) { Spacer(Modifier.weight(1f)) }
                    }
                }
        }
    }
}

/* ---------------------------------------------------------------- Retrospectiva */

/** The year in games, Wrapped style: big cards one after the other, in a vertical scroll. */
@Composable
fun WrappedScreen(onOpenGame: (Long) -> Unit) {
    val data = rememberHistory() ?: return Loading(Modifier.fillMaxSize())
    val years = remember(data) { Chronicle.years(data.games, data.trophies, data.sessions, data.photoDates) }
    if (years.isEmpty()) {
        EmptyState(
            Icons.Rounded.AutoStories,
            "Nada para contar ainda",
            "A retrospectiva usa as datas dos troféus, sessões, fotos e término dos jogos. Sincronize os troféus da PSN ou da Steam para começar.",
        ) {}
        return
    }
    var year by remember(years) { mutableStateOf(years.first()) }
    val w = remember(data, year) { Chronicle.wrapped(year, data.games, data.trophies, data.sessions, data.photoDates) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ano", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                DropdownChip(year, years, { it.toString() }, { year = it }, active = true)
            }
        }
        item { WrappedIntro(w) }
        w.topGame?.let { top -> item { WrappedGameOfYear(w, top) { onOpenGame(top.id) } } }
        if (w.platinums.isNotEmpty()) item { WrappedPlatinums(w, onOpenGame) }
        w.rarest?.let { item { WrappedRarest(w) } }
        if (w.busiestMonth != null) item { WrappedMonths(w) }
        w.bestRated?.let { best -> item { WrappedBest(best) { onOpenGame(best.id) } } }
        if (w.topGenre != null || w.topPlatform != null) item { WrappedTaste(w) }
        if (w.first != null && w.last != null && w.first!!.first.id != w.last!!.first.id) item { WrappedFirstLast(w, onOpenGame) }
        item { WrappedGames(w, onOpenGame) }
    }
}

@Composable
private fun WrappedCard(colors: List<Color>, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(colors)).padding(20.dp),
    ) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } }
}

@Composable
private fun Kicker(text: String) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.8f), letterSpacing = 1.5.sp)

@Composable
private fun Huge(text: String) = Text(text, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black, color = Color.White)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.92f))

private val Violet = listOf(Color(0xFF5B2A86), Color(0xFF9D4EDD))
private val Sunset = listOf(Color(0xFFB5179E), Color(0xFFF77F00))
private val Ocean = listOf(Color(0xFF023E8A), Color(0xFF0096C7))
private val Forest = listOf(Color(0xFF1B4332), Color(0xFF40916C))
private val Gold = listOf(Color(0xFF7F5539), Color(0xFFDDA15E))
private val Night = listOf(Color(0xFF14213D), Color(0xFF3A506B))

@Composable
private fun WrappedIntro(w: Wrapped) = WrappedCard(Violet) {
    Kicker("Seu ${w.year} em jogos")
    Huge("${w.games.size} ${if (w.games.size == 1) "jogo" else "jogos"}")
    Row(Modifier.fillMaxWidth()) {
        WrappedNumber("${w.finished.size}", "finalizados", Modifier.weight(1f))
        WrappedNumber("${w.trophies}", "troféus", Modifier.weight(1f))
        WrappedNumber(if (w.minutes > 0) Sessions.formatMinutes(w.minutes) else "–", "em sessões", Modifier.weight(1f))
    }
    if (w.byType.isNotEmpty()) {
        Body(
            listOf(TrophyType.PLATINUM, TrophyType.GOLD, TrophyType.SILVER, TrophyType.BRONZE)
                .mapNotNull { t -> w.byType[t]?.let { "$it ${t.label.lowercase()}" } }
                .joinToString(" · "),
        )
    }
}

@Composable
private fun WrappedNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun WrappedGameOfYear(w: Wrapped, top: Game, onClick: () -> Unit) = WrappedCard(Sunset) {
    Kicker("O jogo do seu ano")
    Row(Modifier.clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Cover(top.coverUrl, Modifier.width(96.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(12.dp)), hiRes = true)
        Column(Modifier.padding(start = 16.dp)) {
            Text(top.title, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
            Body(if (w.topGameTrophies > 0) "${w.topGameTrophies} troféus só em ${w.year}" else "o que mais tempo levou de você")
            Body(top.platform)
        }
    }
}

@Composable
private fun WrappedPlatinums(w: Wrapped, onOpenGame: (Long) -> Unit) = WrappedCard(Gold) {
    Kicker("Platinas")
    Huge("${w.platinums.size}")
    w.platinums.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (g, day) ->
                Column(Modifier.weight(1f).clickable { onOpenGame(g.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Cover(g.coverUrl, Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(8.dp)))
                    Text(day.format(dayMonth), style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun WrappedRarest(w: Wrapped) = WrappedCard(Night) {
    val (t, g) = w.rarest ?: return@WrappedCard
    Kicker("Seu troféu mais raro")
    Row(verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(t.iconUrl, null, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f)), contentScale = ContentScale.Crop)
        Column(Modifier.padding(start = 16.dp)) {
            Text(t.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Body(g.title)
            Body("só ${"%.1f".format(ptBr, t.rarity ?: 0.0)}% dos jogadores têm")
        }
    }
}

@Composable
private fun WrappedMonths(w: Wrapped) = WrappedCard(Ocean) {
    val best = w.busiestMonth ?: return@WrappedCard
    Kicker("Seu mês mais gamer")
    Huge(java.time.Month.of(best).getDisplayName(TextStyle.FULL, ptBr).replaceFirstChar { it.uppercase() })
    val max = w.months.max().coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        w.months.forEachIndexed { i, v ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight((v.toFloat() / max).coerceAtLeast(0.03f) * 0.8f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (i + 1 == best) Color.White else Color.White.copy(alpha = 0.4f)),
                )
                Text(
                    java.time.Month.of(i + 1).getDisplayName(TextStyle.NARROW, ptBr).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun WrappedBest(best: Game, onClick: () -> Unit) = WrappedCard(Forest) {
    Kicker("Sua maior nota")
    Row(Modifier.clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Cover(best.coverUrl, Modifier.width(72.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(best.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Body(best.platform)
        }
        Text(formatScore(best.score), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White)
    }
}

@Composable
private fun WrappedTaste(w: Wrapped) = WrappedCard(Sunset.reversed()) {
    Kicker("Seu jeito de jogar")
    w.topGenre?.let { Text("Gênero do ano: $it", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White) }
    w.topPlatform?.let { Body("Plataforma que mais rodou: $it") }
}

@Composable
private fun WrappedFirstLast(w: Wrapped, onOpenGame: (Long) -> Unit) = WrappedCard(Violet.reversed()) {
    val first = w.first ?: return@WrappedCard
    val last = w.last ?: return@WrappedCard
    Kicker("Do começo ao fim")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Primeiro" to first, "Último" to last).forEach { (label, pair) ->
            Column(Modifier.weight(1f).clickable { onOpenGame(pair.first.id) }) {
                Cover(pair.first.coverUrl, Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(10.dp)))
                Text("$label · ${pair.second.format(dayMonth)}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
                Text(pair.first.title, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun WrappedGames(w: Wrapped, onOpenGame: (Long) -> Unit) = SectionCard("Todos os jogos de ${w.year}") {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        w.games.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { g ->
                    Cover(g.coverUrl, Modifier.weight(1f).aspectRatio(3f / 4f).clip(RoundedCornerShape(6.dp)).clickable { onOpenGame(g.id) })
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/* ---------------------------------------------------------------- Caçador de platina */

private enum class HuntScope(val label: String) { ALL("Todos"), QUEUE("Na fila"), STARTED("Já joguei") }

/**
 * Platinums still to get, ranked by how many players have them (PSN/Steam rarity) and by the IGDB
 * "100%" time minus what was already earned.
 */
@Composable
fun PlatinumHunterScreen(onOpenGame: (Long) -> Unit) {
    val repo = LocalRepository.current
    val app = LocalContext.current.applicationContext as BacklogApp
    val scope = rememberCoroutineScope()
    val games by repo.games.collectAsState(initial = null)
    val all by app.trophies.all.collectAsState(initial = null)
    var sort by remember { mutableStateOf(PlatinumSort.EASIEST) }
    var huntScope by remember { mutableStateOf(HuntScope.ALL) }
    var hours by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var searching by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val g = games ?: return Loading(Modifier.fillMaxSize())
    val t = all ?: return Loading(Modifier.fillMaxSize())
    val byGame = remember(t) { t.groupBy { it.gameId } }
    val candidates = remember(g, byGame, hours) {
        g.filter { !it.platinumed && it.id in byGame }.mapNotNull { game ->
            val list = byGame.getValue(game.id)
            if (list.isEmpty() || list.all { it.earned }) return@mapNotNull null
            val rarity = list.firstOrNull { it.type == TrophyType.PLATINUM }?.rarity ?: list.mapNotNull { it.rarity }.minOrNull()
            PlatinumCandidate(game, rarity, list.count { it.earned }, list.size, game.igdbId?.let { hours[it] })
        }
    }
    LaunchedEffect(candidates.size) {
        val missing = candidates.mapNotNull { it.game.igdbId?.takeIf { id -> id > 0 && id !in hours } }
        if (missing.isNotEmpty()) hours = hours + repo.completionHours(missing)
    }
    val queueWithoutList = g.filter { !it.played && !it.playing && !it.wishlist && it.platform in TROPHY_PLATFORMS && it.id !in byGame }
    val shown = PlatinumHunt.sort(
        candidates.filter {
            when (huntScope) {
                HuntScope.ALL -> true
                HuntScope.QUEUE -> !it.game.played && !it.game.playing
                HuntScope.STARTED -> it.game.played || it.game.playing
            }
        },
        sort,
    )

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(
                "Dificuldade pela porcentagem de jogadores com a platina (PSN ou Steam). Tempo pelo \"100%\" do IGDB, descontando o que você já pegou.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Segmented(PlatinumSort.entries, sort, { it.label }) { sort = it }
            Spacer(Modifier.height(8.dp))
            Segmented(HuntScope.entries, huntScope, { it.label }) { huntScope = it }
        }
        if (queueWithoutList.isNotEmpty()) {
            item {
                val progress = searching
                if (progress != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("  Buscando listas… ${progress.first}/${progress.second}", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                queueWithoutList.forEachIndexed { i, game ->
                                    searching = i + 1 to queueWithoutList.size
                                    runCatching { app.trophies.autoFind(game, repo) }
                                }
                                searching = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                        Text("  Buscar troféus de ${queueWithoutList.size} jogos da fila")
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.EmojiEvents,
                    "Nenhuma platina por aqui",
                    "Só entram jogos com lista de troféus. Use o botão acima para buscar as listas da sua fila.",
                ) {}
            }
        }
        items(shown, key = { it.game.id }) { c -> PlatinumCard(c) { onOpenGame(c.game.id) } }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
            ) { Text(label(o), maxLines = 1) }
        }
    }
}

@Composable
private fun PlatinumCard(c: PlatinumCandidate, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${c.game.title}", onClick = onClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(c.game.coverUrl, Modifier.width(56.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(c.game.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        c.rarity?.let { "${"%.1f".format(ptBr, it)}% têm" },
                        c.hoursLeft?.let { "~${formatHours(Math.round(it).toDouble().coerceAtLeast(1.0))} restantes" },
                    ).joinToString(" · ").ifEmpty { "Sem dados de raridade" },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(progress = { c.percent / 100f }, modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape))
                    Text("  ${c.earned}/${c.total}", style = MaterialTheme.typography.labelSmall)
                }
            }
            val d = c.difficulty
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                Text(d?.emoji ?: "❔", fontSize = 22.sp)
                Text(d?.label ?: "?", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}
