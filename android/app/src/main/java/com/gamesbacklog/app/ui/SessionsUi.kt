@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.PlaySession
import com.gamesbacklog.core.Sessions
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private val ptBr = Locale.forLanguageTag("pt-BR")
private val shortDate = DateTimeFormatter.ofPattern("dd/MM")

fun formatDay(day: Long, today: Long = LocalDate.now().toEpochDay()): String = when (day) {
    today -> "Hoje"
    today - 1 -> "Ontem"
    else -> {
        val d = LocalDate.ofEpochDay(day)
        d.dayOfWeek.getDisplayName(TextStyle.SHORT, ptBr).trimEnd('.').replaceFirstChar { it.uppercase() } + ", " + d.format(shortDate)
    }
}

/** "Day" passed by the sheet for "Últimos 7 dias": the time is spread over the week. */
const val SPREAD_WEEK = Long.MIN_VALUE

/** Logs a session and offers "Desfazer"; runs in the caller's scope, so it outlives the sheet. */
@Composable
fun rememberSessionLogger(): (Game, Int, Long) -> Unit {
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    return remember(repo, snackbar, scope) {
        { game, minutes, day ->
            scope.launch {
                if (day == SPREAD_WEEK) {
                    val saved = repo.logSessions(game.id, Sessions.spread(minutes, LocalDate.now().toEpochDay()))
                    if (saved.isEmpty()) return@launch
                    val r = snackbar.showSnackbar("${Sessions.formatMinutes(minutes)} em ${game.title} nos últimos 7 dias", "Desfazer")
                    if (r == SnackbarResult.ActionPerformed) saved.forEach { repo.deleteSession(it) }
                    return@launch
                }
                val session = repo.logSession(game.id, minutes, day) ?: return@launch
                val when_ = if (day == LocalDate.now().toEpochDay()) "hoje" else formatDay(day).lowercase()
                val r = snackbar.showSnackbar("${Sessions.formatMinutes(minutes)} em ${game.title} ($when_)", "Desfazer")
                if (r == SnackbarResult.ActionPerformed) repo.deleteSession(session)
            }
        }
    }
}

/**
 * "Joguei hoje": game (games in progress first), how long and which day.
 * [gameId] preselects a game (widget, notification or game details); null picks the first in progress.
 */
@Composable
fun SessionSheet(gameId: Long?, onDismiss: () -> Unit, onConfirm: (Game, Int, Long) -> Unit, lockGame: Boolean = false) {
    val repo = LocalRepository.current
    val games by repo.games.collectAsState(initial = null)
    val all = games ?: return
    val today = remember { LocalDate.now().toEpochDay() }
    val active = all.filter { !it.wishlist }
    val playing = active.filter { it.playing }
    var selectedId by remember { mutableStateOf(gameId ?: playing.firstOrNull()?.id) }
    var minutes by remember { mutableIntStateOf(60) }
    var day by remember { mutableStateOf(today) }
    var pickingDate by remember { mutableStateOf(false) }
    val selected = active.firstOrNull { it.id == selectedId }
    val quick = (playing + listOfNotNull(selected)).distinctBy { it.id }
    val others = active.filter { g -> quick.none { it.id == g.id } }.sortedBy { it.title.lowercase() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text("Registrar sessão", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                // Opened from a game's details: the game is already known, no need to pick it.
                if (lockGame && selected != null) {
                    Text(selected.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (!lockGame || selected == null) {
                SheetLabel("Jogo")
                if (quick.isEmpty()) {
                    Text(
                        "Nenhum jogo em andamento. Escolha um abaixo, ou marque um jogo como \"Jogando\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    quick.forEach { g -> ToggleChip(g.title, g.id == selectedId) { selectedId = g.id } }
                    if (others.isNotEmpty()) {
                        DropdownChip(
                            selected = null as Game?,
                            options = others,
                            label = { it?.title.orEmpty() },
                            onSelect = { selectedId = it?.id },
                            chipLabel = { "Outro jogo" },
                        )
                    }
                }
            }

            val week = day == SPREAD_WEEK
            val step = if (week) 30 else 15
            SheetLabel(if (week) "Tempo total na semana" else "Tempo")
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { minutes = (minutes - step).coerceAtLeast(step) }) { Icon(Icons.Rounded.Remove, "Menos $step minutos") }
                Text(
                    Sessions.formatMinutes(minutes),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                FilledTonalIconButton(onClick = { minutes = (minutes + step).coerceAtMost(if (week) 7 * 24 * 60 else 24 * 60) }) {
                    Icon(Icons.Rounded.Add, "Mais $step minutos")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (week) Sessions.QUICK_WEEK_MINUTES else Sessions.QUICK_MINUTES).forEach { m ->
                    ToggleChip(Sessions.formatMinutes(m), minutes == m) { minutes = m }
                }
            }

            SheetLabel("Quando")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleChip("Hoje", day == today) { day = today; minutes = minutes.coerceAtMost(24 * 60) }
                ToggleChip("Ontem", day == today - 1) { day = today - 1; minutes = minutes.coerceAtMost(24 * 60) }
                ToggleChip(if (!week && day < today - 1) formatDay(day, today) else "Outro dia", !week && day < today - 1) { pickingDate = true }
                ToggleChip("Últimos 7 dias", week) {
                    day = SPREAD_WEEK
                    if (minutes < 120) minutes = 300
                }
            }
            if (week) {
                Text(
                    "Para quando você esquece de registrar: o tempo é dividido entre os últimos 7 dias.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Button(
                onClick = { selected?.let { onConfirm(it, minutes, day); onDismiss() } },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(selected?.let { "Registrar ${Sessions.formatMinutes(minutes)}" } ?: "Escolha um jogo", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(if (day == SPREAD_WEEK) today else day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / 86_400_000L <= today
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickingDate = false
                    state.selectedDateMillis?.let {
                        day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        minutes = minutes.coerceAtMost(24 * 60)
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** Sessions of one game, in its details screen. */
@Composable
fun GameSessionsCard(game: Game, onLog: () -> Unit) {
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val sessions by remember(game.id) { repo.sessionsFor(game.id) }.collectAsState(initial = emptyList())
    var showAll by remember { mutableStateOf(false) }

    SectionCard("Sessões") {
        if (sessions.isEmpty()) {
            Text(
                "Registre quando jogar: o tempo soma sozinho nas horas jogadas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val total = sessions.sumOf { it.minutes }
            Text(
                "${sessions.size} ${if (sessions.size == 1) "sessão" else "sessões"} · ${Sessions.formatMinutes(total)} registradas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            val shown = if (showAll) sessions else sessions.take(5)
            shown.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDay(s.day), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(Sessions.formatMinutes(s.minutes), fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        scope.launch {
                            repo.deleteSession(s)
                            val r = snackbar.showSnackbar("Sessão removida", "Desfazer")
                            if (r == SnackbarResult.ActionPerformed) repo.restoreSession(s)
                        }
                    }) { Icon(Icons.Rounded.DeleteOutline, "Remover sessão", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (sessions.size > 5) {
                TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Mostrar menos" else "Ver todas (${sessions.size})") }
            }
        }
        Spacer(Modifier.height(8.dp))
        TimerControls(game)
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.OutlinedButton(onClick = onLog, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Text("  Registrar tempo jogado")
        }
    }
}

/** Stopwatch: "Começar a jogar agora", live time while running, "Parar e registrar". */
@Composable
private fun TimerControls(game: Game) {
    val repo = LocalRepository.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val timer by repo.timer.collectAsState(initial = null)
    val start: () -> Unit = { scope.launch { com.gamesbacklog.app.notify.PlayTimer.start(context, game.id) } }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { start() }
    val t = timer
    if (t != null && t.gameId == game.id) {
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        androidx.compose.runtime.LaunchedEffect(t.startedAt) {
            while (true) {
                now = System.currentTimeMillis()
                kotlinx.coroutines.delay(1_000)
            }
        }
        val elapsed = ((now - t.startedAt) / 1000).coerceAtLeast(0)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Jogando há", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "%d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = { scope.launch { com.gamesbacklog.app.notify.PlayTimer.stop(context, save = false) } }) { Text("Descartar") }
        }
        Button(
            onClick = {
                scope.launch {
                    val minutes = com.gamesbacklog.app.notify.PlayTimer.stop(context, save = true)
                    snackbar.showSnackbar(if (minutes > 0) "Registrado: ${Sessions.formatMinutes(minutes)}" else "Menos de 1 minuto: nada registrado")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp))
            Text("  Parar e registrar")
        }
    } else {
        if (t != null) {
            val other by remember(t.gameId) { repo.game(t.gameId) }.collectAsState(initial = null)
            Text(
                "O cronômetro está ligado em ${other?.title ?: "outro jogo"}. Começar aqui para e registra aquele.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        FilledTonalButton(
            onClick = {
                if (com.gamesbacklog.app.notify.SessionReminder.canNotify(context)) start()
                else permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp))
            Text("  Começar a jogar agora")
        }
    }
}

/** Activity calendar (one square per day, darker = more time) for the stats screen. */
@Composable
fun ActivityCard(onLog: () -> Unit) {
    val repo = LocalRepository.current
    val sessions by repo.sessions.collectAsState(initial = null)
    val games by repo.games.collectAsState(initial = emptyList())
    val list = sessions ?: return
    val today = remember { LocalDate.now().toEpochDay() }
    val summary = remember(list) { Sessions.summary(list, today) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }

    SectionCard("Atividade") {
        if (list.isEmpty()) {
            Text(
                "Registre suas sessões (\"Joguei hoje\") nos detalhes do jogo, no widget Jogando agora ou no lembrete diário para ver seu calendário aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = onLog, modifier = Modifier.fillMaxWidth()) { Text("Registrar sessão") }
            return@SectionCard
        }
        Row(Modifier.fillMaxWidth()) {
            ActivityNumber(Sessions.formatMinutes(summary.last30Minutes), "nos últimos 30 dias", Modifier.weight(1f))
            ActivityNumber("${summary.currentStreak}", if (summary.currentStreak == 1) "dia seguido" else "dias seguidos", Modifier.weight(1f))
            ActivityNumber("${summary.daysPlayed}", "dias jogados", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Heatmap(summary.minutesByDay, today, selectedDay) { selectedDay = if (selectedDay == it) null else it }

        val day = selectedDay
        val titles = games.associate { it.id to it.title }
        Spacer(Modifier.height(12.dp))
        if (day != null) {
            val ofDay = list.filter { it.day == day }
            Text(formatDay(day, today), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (ofDay.isEmpty()) {
                Text("Nenhuma sessão.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                GameMinutes(ofDay, titles)
            }
        } else {
            val recent = list.filter { it.day > today - 30 }
            if (recent.isNotEmpty()) {
                Text("Mais jogados nos últimos 30 dias", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                GameMinutes(recent, titles, limit = 3)
            }
            Text(
                "Toque em um dia para ver o que jogou. Recorde: ${summary.longestStreak} ${if (summary.longestStreak == 1) "dia" else "dias"} seguidos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun GameMinutes(sessions: List<PlaySession>, titles: Map<Long, String>, limit: Int = Int.MAX_VALUE) {
    sessions.groupBy { it.gameId }
        .map { (id, s) -> (titles[id] ?: "?") to s.sumOf { it.minutes } }
        .sortedByDescending { it.second }
        .take(limit)
        .forEach { (title, minutes) ->
            Row(Modifier.padding(vertical = 2.dp)) {
                Text(title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Sessions.formatMinutes(minutes), fontWeight = FontWeight.Bold)
            }
        }
}

@Composable
private fun ActivityNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Weeks as columns (Monday on top), as many as fit the width: no horizontal scroll. */
@Composable
private fun Heatmap(minutesByDay: Map<Long, Int>, today: Long, selected: Long?, onSelect: (Long) -> Unit) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary
    val levels = listOf(empty, primary.copy(alpha = 0.3f), primary.copy(alpha = 0.5f), primary.copy(alpha = 0.75f), primary)
    val dayLabelWidth = 20.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 3.dp
        val cell = 14.dp
        val weeks = ((maxWidth - dayLabelWidth + gap) / (cell + gap)).toInt().coerceIn(4, 53)
        // Cells stretch a little so the grid fills the card exactly.
        val cellSize = (maxWidth - dayLabelWidth - gap * (weeks - 1)) / weeks
        val todayDate = LocalDate.ofEpochDay(today)
        val lastMonday = todayDate.with(DayOfWeek.MONDAY).toEpochDay()
        val firstMonday = lastMonday - (weeks - 1) * 7L
        val visible = minutesByDay.filterKeys { it >= firstMonday }
        val max = visible.values.maxOrNull() ?: 0

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            // Month initials over the first week of each month.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Spacer(Modifier.width(dayLabelWidth - gap))
                for (w in 0 until weeks) {
                    val monday = LocalDate.ofEpochDay(firstMonday + w * 7L)
                    val label = if (monday.dayOfMonth <= 7) monday.month.getDisplayName(TextStyle.SHORT, ptBr).take(3).trimEnd('.') else ""
                    Box(Modifier.width(cellSize)) {
                        if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            for (row in 0 until 7) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(dayLabelWidth - gap)) {
                        val label = when (row) { 0 -> "S"; 2 -> "Q"; 4 -> "S"; else -> "" }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    for (w in 0 until weeks) {
                        val day = firstMonday + w * 7L + row
                        if (day > today) {
                            Spacer(Modifier.size(cellSize))
                        } else {
                            val minutes = minutesByDay[day] ?: 0
                            val shape = RoundedCornerShape(3.dp)
                            Box(
                                Modifier.size(cellSize).clip(shape)
                                    .background(levels[Sessions.level(minutes, max)])
                                    .then(
                                        if (day == selected) Modifier.background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.9f)) else Modifier,
                                    )
                                    .clickable(onClickLabel = formatDay(day, today)) { onSelect(day) },
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("menos ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                levels.forEach { Box(Modifier.padding(horizontal = 1.dp).size(10.dp).clip(RoundedCornerShape(2.dp)).background(it)) }
                Text(" mais", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Ajustes: daily "Jogou hoje?" notification (off by default). */
@Composable
fun SessionReminderSection() {
    val repo = LocalRepository.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val hour by repo.sessionReminder.collectAsState(initial = null)
    var denied by remember { mutableStateOf(false) }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        denied = !granted
        if (granted) scope.launch { repo.setSessionReminder(DEFAULT_REMINDER_HOUR) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lembrete diário", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Pergunta se você jogou o jogo em andamento, com botões de 30 min, 1 h e 2 h. Não avisa se já registrou no dia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.material3.Switch(
                checked = hour != null,
                onCheckedChange = { on ->
                    when {
                        !on -> scope.launch { repo.setSessionReminder(null) }
                        com.gamesbacklog.app.notify.SessionReminder.canNotify(context) ->
                            scope.launch { repo.setSessionReminder(DEFAULT_REMINDER_HOUR) }
                        else -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
        hour?.let { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Horário", Modifier.weight(1f))
                DropdownChip(
                    selected = h,
                    options = (0..23).toList(),
                    label = { "%02d:00".format(it) },
                    onSelect = { scope.launch { repo.setSessionReminder(it) } },
                )
            }
        }
        if (denied) {
            Text(
                "Sem permissão de notificação. Ative em Configurações do Android > Apps > Games Backlog > Notificações.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(
            "Para não precisar lembrar das horas, use o cronômetro: \"Começar a jogar agora\" nos detalhes do jogo, o botão ▶ do widget Jogando agora, o botão \"Começar a jogar\" no painel rápido do Android (puxe a barra de cima e edite os botões) ou segure o ícone do app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val DEFAULT_REMINDER_HOUR = 22
