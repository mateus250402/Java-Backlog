package com.gamesbacklog.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.core.Game
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** "Resumo": finished, queue, this year and hours at a glance. */
class StatsWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(LINE, BOX))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            GlanceTheme { StatsContent(games.orEmpty()) }
        }
    }

    companion object {
        val LINE = DpSize(120.dp, 40.dp)
        val BOX = DpSize(120.dp, 110.dp)
    }
}

class StatsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatsWidget()
}

private data class Stat(val value: String, val label: String)

@Composable
private fun StatsContent(games: List<Game>) {
    val zone = ZoneId.systemDefault()
    val year = LocalDate.now(zone).year
    val finished = games.filter { it.played }
    val thisYear = finished.count { g -> g.finishedAt?.let { Instant.ofEpochMilli(it).atZone(zone).year } == year }
    val hours = games.sumOf { it.hours ?: 0.0 }
    val stats = listOf(
        Stat("${finished.size}", "Finalizados"),
        Stat("${games.wantToPlay().size}", "Na fila"),
        Stat("$thisYear", "Em $year"),
        Stat(if (hours > 0) "${hours.toInt()}h" else "${finished.count { it.platinumed }}", if (hours > 0) "Jogadas" else "Platinados"),
    )
    val box = LocalSize.current.height >= StatsWidget.BOX.height

    Column(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(GlanceTheme.colors.widgetBackground).padding(8.dp)
            .clickable(WidgetLinks.openApp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (box) {
            Row(GlanceModifier.fillMaxWidth()) { StatCell(stats[0], true); StatCell(stats[1], true) }
            Spacer(GlanceModifier.height(6.dp))
            Row(GlanceModifier.fillMaxWidth()) { StatCell(stats[2], true); StatCell(stats[3], true) }
        } else {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                stats.take(if (LocalSize.current.width >= 220.dp) 4 else 3).forEach { StatCell(it, false) }
            }
        }
    }
}

@Composable
private fun androidx.glance.layout.RowScope.StatCell(stat: Stat, big: Boolean) {
    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stat.value,
            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = if (big) 22.sp else 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        )
        Text(stat.label, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center))
    }
}
