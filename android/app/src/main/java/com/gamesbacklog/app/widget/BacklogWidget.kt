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

/** "Jogando agora": one line by default; grows into a cover poster when the widget is made taller. */
class BacklogWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(TINY, LINE, POSTER))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            GlanceTheme { NowPlaying(games) }
        }
    }

    companion object {
        val TINY = DpSize(50.dp, 40.dp)
        val LINE = DpSize(120.dp, 40.dp)
        val POSTER = DpSize(110.dp, 150.dp)
    }
}

class BacklogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BacklogWidget()
}

@Composable
private fun NowPlaying(games: List<Game>?) {
    val playing = games.orEmpty().nowPlaying()
    val game = playing.firstOrNull()
    val size = LocalSize.current
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, game?.coverUrl) { value = loadCover(context, game?.coverUrl) }
    val open = WidgetLinks.openGame(game?.id)
    val extra = if (playing.size > 1) " +${playing.size - 1}" else ""
    val title = game?.title ?: if (games == null) "Carregando..." else "Nenhum jogo em andamento"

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
                Text("▶ Jogando agora$extra", style = TextStyle(color = ColorProvider(Color(0xFFDDE3EE)), fontSize = 11.sp))
                Text(title, maxLines = 2, style = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold))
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
                    if (game != null) "Jogando agora$extra · ${game.platform}" else "Toque para abrir o backlog",
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
        }
    }
}
