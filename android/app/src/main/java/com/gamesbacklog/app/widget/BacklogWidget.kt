package com.gamesbacklog.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.Sessions
import com.gamesbacklog.app.data.RunningTimer
import com.gamesbacklog.app.notify.PlayTimer
import androidx.glance.appwidget.action.actionSendBroadcast

/** "Jogando agora": one line by default; grows into a cover poster when the widget is made taller. */
class BacklogWidget : GlanceAppWidget() {

    // LocalSize is the matching bucket below, not the real width: each layout step needs its own size here.
    override val sizeMode = SizeMode.Responsive(setOf(TINY, LINE, WIDE, FULL, POSTER))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            val sessions by repo.sessions.collectAsState(initial = emptyList())
            val today = java.time.LocalDate.now().toEpochDay()
            val todayByGame = sessions.filter { it.day == today }.groupBy { it.gameId }.mapValues { (_, s) -> s.sumOf { it.minutes } }
            val timer by repo.timer.collectAsState(initial = null)
            GlanceTheme { NowPlaying(games, todayByGame, timer) }
        }
    }

    companion object {
        val TINY = DpSize(50.dp, 40.dp)
        val LINE = DpSize(120.dp, 40.dp)
        /** One row with the stopwatch button. */
        val WIDE = DpSize(170.dp, 40.dp)
        /** One row with stopwatch and "+" buttons. */
        val FULL = DpSize(240.dp, 40.dp)
        val POSTER = DpSize(110.dp, 150.dp)
    }
}

class BacklogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BacklogWidget()
}

@Composable
private fun NowPlaying(games: List<Game>?, todayByGame: Map<Long, Int>, timer: RunningTimer?) {
    val playing = games.orEmpty().nowPlaying()
    // While the stopwatch runs, show its game even if it is not marked "Jogando".
    val timed = timer?.let { t -> games.orEmpty().firstOrNull { it.id == t.gameId } }
    val game = timed ?: playing.firstOrNull()
    val size = LocalSize.current
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, game?.coverUrl) { value = loadCover(context, game?.coverUrl) }
    val open = WidgetLinks.openGame(game?.id)
    val extra = if (playing.size > 1) " +${playing.size - 1}" else ""
    val title = game?.title ?: if (games == null) "Carregando..." else "Nenhum jogo em andamento"
    val log = WidgetLinks.logSession(game?.id)
    val todayMinutes = game?.let { todayByGame[it.id] }
    val running = timed != null
    val since = timer?.let { "desde " + java.time.Instant.ofEpochMilli(it.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(HOUR) }
    val timerAction = actionSendBroadcast(PlayTimer.widgetIntent(context, game?.id, stop = running))

    when {
        size.height >= BacklogWidget.POSTER.height -> Box(
            GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(GlanceTheme.colors.widgetBackground).clickable(open),
            contentAlignment = Alignment.BottomStart,
        ) {
            cover?.let {
                Image(ImageProvider(it), null, contentScale = ContentScale.Crop, modifier = GlanceModifier.fillMaxSize())
            }
            Column(
                GlanceModifier.fillMaxWidth().background(ColorProvider(Color(0xCC000000))).padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    if (running) "Cronômetro $since" else "▶ Jogando agora$extra" + (todayMinutes?.let { " · hoje " + Sessions.formatMinutes(it) } ?: ""),
                    style = TextStyle(color = ColorProvider(Color(0xFFDDE3EE)), fontSize = 11.sp),
                )
                Text(title, maxLines = 2, style = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold))
            }
            if (game != null) {
                Box(GlanceModifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.TopEnd) {
                    Row {
                        RoundButton(timerAction, 36.dp, if (running) "■" else "▶", highlight = running)
                        Spacer(GlanceModifier.width(6.dp))
                        RoundButton(log, 36.dp, "+")
                    }
                }
            }
        }

        size.width < BacklogWidget.LINE.width -> Box(
            GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground).clickable(open),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(ImageProvider(cover!!), title, contentScale = ContentScale.Crop, modifier = GlanceModifier.fillMaxSize())
            } else {
                Text("▶", style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 20.sp))
            }
        }

        else -> Row(
            GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground).clickable(open),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(GlanceModifier.width(5.dp).fillMaxHeight().background(game?.let { platformAccent(it.platform) } ?: GlanceTheme.colors.outline)) {}
            Spacer(GlanceModifier.width(8.dp))
            CoverThumb(cover, game?.platform ?: "", 30.dp, 40.dp, 6.dp)
            Column(GlanceModifier.defaultWeight().padding(horizontal = 10.dp)) {
                Text(title, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                Text(
                    when {
                        game == null -> "Toque para abrir o backlog"
                        running -> "Cronômetro $since"
                        todayMinutes != null -> "Hoje: ${Sessions.formatMinutes(todayMinutes)}$extra"
                        else -> "Jogando agora$extra · ${game.platform}"
                    },
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
            if (game != null && size.width >= BacklogWidget.WIDE.width) {
                RoundButton(timerAction, 32.dp, if (running) "■" else "▶", highlight = running)
                Spacer(GlanceModifier.width(6.dp))
            }
            if (game != null && size.width >= BacklogWidget.FULL.width) {
                RoundButton(log, 32.dp, "+")
                Spacer(GlanceModifier.width(6.dp))
            }
        }
    }
}

private val HOUR = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

/** "▶"/"■" starts or stops the stopwatch; "+" opens "Registrar sessão" for the game shown. */
@Composable
private fun RoundButton(action: androidx.glance.action.Action, size: androidx.compose.ui.unit.Dp, label: String, highlight: Boolean = false) {
    Box(
        GlanceModifier.width(size).height(size).cornerRadius(size / 2)
            .background(if (highlight) GlanceTheme.colors.primary else GlanceTheme.colors.primaryContainer)
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                color = if (highlight) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onPrimaryContainer,
                fontSize = if (label == "+") 20.sp else 14.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
