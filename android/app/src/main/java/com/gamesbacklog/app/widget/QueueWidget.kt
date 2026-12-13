package com.gamesbacklog.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.core.Game

private const val MAX_ROWS = 15

/** "Quero jogar": the queue as a scrollable list, newest first; each row opens the game. */
class QueueWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            GlanceTheme { QueueContent(games) }
        }
    }
}

class QueueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QueueWidget()
}

@Composable
private fun QueueContent(games: List<Game>?) {
    val all = games.orEmpty()
    val playing = all.nowPlaying()
    val queue = all.wantToPlay().sortedByDescending { it.addedAt ?: it.id }
    val shown = (playing + queue).take(MAX_ROWS)
    val context = LocalContext.current
    val covers by produceState(emptyMap<Long, Bitmap>(), shown.map { it.coverUrl }) { value = loadCovers(context, shown) }

    Column(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(GlanceTheme.colors.widgetBackground).padding(10.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().clickable(WidgetLinks.openApp())) {
                Text("Quero jogar", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                Text("${queue.size} na fila", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
            }
            Box(
                GlanceModifier.size(34.dp).cornerRadius(17.dp).background(GlanceTheme.colors.primaryContainer).clickable(WidgetLinks.openDraw()),
                contentAlignment = Alignment.Center,
            ) { Text("🎲", style = TextStyle(fontSize = 16.sp)) }
        }
        when {
            games == null -> Text("Carregando...", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
            shown.isEmpty() -> Text("Sua fila está vazia. Adicione jogos no app.", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp))
            else -> LazyColumn {
                items(shown, itemId = { it.id }) { game -> QueueRow(game, covers[game.id]) }
            }
        }
    }
}

@Composable
private fun QueueRow(game: Game, cover: Bitmap?) {
    Column {
        Row(
            GlanceModifier.fillMaxWidth().height(52.dp).cornerRadius(12.dp).background(GlanceTheme.colors.surfaceVariant)
                .clickable(WidgetLinks.openGame(game.id)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(GlanceModifier.width(4.dp).fillMaxHeight().background(platformAccent(game.platform))) {}
            Spacer(GlanceModifier.width(8.dp))
            CoverThumb(cover, game.platform, 30.dp, 40.dp, 6.dp)
            Column(GlanceModifier.defaultWeight().padding(horizontal = 10.dp)) {
                Text(game.title, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                Text(
                    if (game.playing) "▶ Jogando · ${game.platform}" else game.platform,
                    maxLines = 1,
                    style = TextStyle(color = if (game.playing) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}
