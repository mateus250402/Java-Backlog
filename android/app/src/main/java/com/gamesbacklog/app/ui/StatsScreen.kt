package com.gamesbacklog.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Bar

@Composable
fun StatsScreen(onOpen: (String) -> Unit = {}) {
    var logging by remember { mutableStateOf(false) }
    val logSession = rememberSessionLogger()
    if (logging) SessionSheet(gameId = null, onDismiss = { logging = false }, onConfirm = logSession)
    val repo = LocalRepository.current
    val vm: StatsViewModel = viewModel { StatsViewModel(repo) }
    val stats by vm.stats.collectAsState()
    val s = stats ?: return Loading()
    if (s.total == 0) {
        EmptyState(Icons.Rounded.BarChart, "Sem dados ainda", "Adicione e avalie jogos para ver suas estatísticas.")
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HistoryLinks(onOpen)
        SectionCard("Resumo") {
            Row(Modifier.fillMaxWidth()) {
                BigNumber("${s.completionRate}%", "concluído", Modifier.weight(1f))
                BigNumber(s.averageScore?.let { formatScore(Math.round(it * 10) / 10.0) } ?: "–", "nota média", Modifier.weight(1f))
                BigNumber(formatScore(Math.round(s.totalHours * 10) / 10.0), "horas", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                BigNumber("${s.playing}", "jogando", Modifier.weight(1f), small = true)
                BigNumber("${s.queue}", "na fila", Modifier.weight(1f), small = true)
                BigNumber("${s.platinumed}", "platinas", Modifier.weight(1f), small = true)
            }
        }
        ActivityCard(onLog = { logging = true })
        TrophyStatsCard()
        if (s.queueTime.total > 0) {
            SectionCard("Tempo para zerar a fila") {
                val q = s.queueTime
                if (q.withData == 0) {
                    Hint("Ainda sem estimativas. Com a API do IGDB configurada, o app busca o tempo médio de cada jogo sozinho.")
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        BigNumber(formatScore(Math.round(q.hours).toDouble()), "horas", Modifier.weight(1f))
                        BigNumber(formatScore(Math.round(q.hours / 2).toDouble()), "dias a 2 h/dia", Modifier.weight(1f))
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                    Hint(
                        "Soma do tempo médio da história principal (IGDB) de ${q.withData} de ${q.total} jogo(s) da fila, " +
                            "descontando as horas que você já jogou.",
                    )
                }
            }
        }
        if (s.byPlatform.isNotEmpty()) {
            SectionCard("Jogos por plataforma") {
                val colors = s.byPlatform.associate { it.label to platformColors(it.label, played = true, platinumed = false).border }
                HorizontalBars(s.byPlatform) { colors.getValue(it) }
            }
        }
        if (s.topGenres.isNotEmpty()) {
            SectionCard("Gêneros que você mais terminou") {
                val color = MaterialTheme.colorScheme.primary
                HorizontalBars(s.topGenres) { color }
            }
        }
        SectionCard("Distribuição das suas notas") {
            if (s.scoreDistribution.all { it.value == 0.0 }) {
                Hint("Dê nota aos jogos jogados para ver este gráfico.")
            } else {
                ColumnBars(s.scoreDistribution, null)
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BigNumber(value: String, label: String, modifier: Modifier, small: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = if (small) 18.sp else 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HorizontalBars(bars: List<Bar>, color: (String) -> Color) {
    val max = bars.maxOf { it.value }.coerceAtLeast(1.0)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        bars.forEach { bar ->
            val fraction by animateFloatAsState((bar.value / max).toFloat(), label = "bar")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    bar.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(104.dp),
                )
                Box(
                    Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceAtLeast(0.02f)).clip(RoundedCornerShape(9.dp)).background(color(bar.label)))
                }
                Text(bar.caption, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
            }
        }
    }
}

/** Vertical columns that always fit the width (no horizontal scroll). Null color = colored by score. */
@Composable
private fun ColumnBars(bars: List<Bar>, color: Color?) {
    val max = bars.maxOf { it.value }.coerceAtLeast(1.0)
    Row(
        Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            val fraction by animateFloatAsState((bar.value / max).toFloat(), label = "column")
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                androidx.compose.foundation.layout.Spacer(Modifier.weight((1f - fraction).coerceAtLeast(0.001f)))
                if (bar.value > 0) Text(bar.caption, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Box(
                    Modifier.fillMaxWidth().weight(fraction.coerceAtLeast(0.001f), fill = true)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(color ?: Palette.scoreColor(bar.label.toDoubleOrNull() ?: 0.0)),
                )
                Text(bar.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Entry points to the timeline, the year's retrospective, the platinum hunter and the score duel. */
@Composable
private fun HistoryLinks(onOpen: (String) -> Unit) {
    val year = java.time.LocalDate.now().year
    SectionCard("Sua história") {
        listOf(
            Triple(androidx.compose.material.icons.Icons.Rounded.Timeline, "Linha do tempo", "Todos os seus jogos, ano a ano, com troféus e fotos") to com.gamesbacklog.app.Routes.TIMELINE,
            Triple(androidx.compose.material.icons.Icons.Rounded.AutoAwesome, "Retrospectiva", "Seu $year em jogos, no estilo Wrapped") to com.gamesbacklog.app.Routes.WRAPPED,
            Triple(androidx.compose.material.icons.Icons.Rounded.EmojiEvents, "Caçador de platina", "As platinas mais fáceis e rápidas que faltam") to com.gamesbacklog.app.Routes.PLATINUM,
            Triple(androidx.compose.material.icons.Icons.Rounded.CompareArrows, "Duelo de notas", "Escolha o melhor de dois jogos e deixe suas notas mais críticas") to com.gamesbacklog.app.Routes.DUEL,
        ).forEach { (item, route) ->
            androidx.compose.material3.ListItem(
                headlineContent = { Text(item.second, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(item.third) },
                leadingContent = { androidx.compose.material3.Icon(item.first, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
                colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpen(route) },
            )
        }
    }
}
