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
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.core.Game
import kotlinx.coroutines.flow.first

private val PICK = longPreferencesKey("picked_game")

/** "Sortear jogo": a dice that draws from "Quero jogar"; tapping the result opens the game. */
class DrawWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(TINY, LINE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            val prefs = currentState<Preferences>()
            GlanceTheme { DrawContent(games, prefs[PICK]) }
        }
    }

    companion object {
        val TINY = DpSize(50.dp, 40.dp)
        val LINE = DpSize(140.dp, 40.dp)
    }
}

class DrawWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DrawWidget()
}

class DrawGameAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = (context.applicationContext as BacklogApp).repository
        val pool = repo.games.first().wantToPlay()
        updateAppWidgetState(context, glanceId) { prefs -> prefs[PICK] = pool.randomOrNull()?.id ?: -1L }
        DrawWidget().update(context, glanceId)
    }
}

@Composable
private fun DrawContent(games: List<Game>?, pickedId: Long?) {
    val pool = games.orEmpty().wantToPlay()
    val picked = pickedId?.let { id -> pool.firstOrNull { it.id == id } }
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, picked?.coverUrl) { value = loadCover(context, picked?.coverUrl) }
    val draw = actionRunCallback<DrawGameAction>()
    val tiny = LocalSize.current.width < DrawWidget.LINE.width

    if (tiny) {
        Box(
            GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.primaryContainer)
                .clickable(if (picked != null) WidgetLinks.openGame(picked.id) else draw),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(ImageProvider(cover!!), picked?.title, contentScale = ContentScale.Crop, modifier = GlanceModifier.fillMaxSize())
                Box(GlanceModifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.BottomEnd) {
                    Box(
                        GlanceModifier.size(26.dp).cornerRadius(13.dp).background(GlanceTheme.colors.primaryContainer).clickable(draw),
                        contentAlignment = Alignment.Center,
                    ) { Text("🎲", style = TextStyle(fontSize = 13.sp)) }
                }
            } else {
                Text("🎲", style = TextStyle(fontSize = 22.sp))
            }
        }
        return
    }

    Row(
        GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground).padding(start = 6.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            GlanceModifier.size(36.dp).cornerRadius(18.dp).background(GlanceTheme.colors.primaryContainer).clickable(draw),
            contentAlignment = Alignment.Center,
        ) { Text("🎲", style = TextStyle(fontSize = 18.sp)) }
        Spacer(GlanceModifier.width(8.dp))
        Row(
            GlanceModifier.defaultWeight().clickable(if (picked != null) WidgetLinks.openGame(picked.id) else draw),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (picked != null) {
                CoverThumb(cover, picked.platform, 28.dp, 38.dp, 6.dp)
                Spacer(GlanceModifier.width(8.dp))
            }
            Column(GlanceModifier.defaultWeight()) {
                val title = when {
                    picked != null -> picked.title
                    games == null -> "Carregando..."
                    pool.isEmpty() -> "Nada em \"Quero jogar\""
                    else -> "Sortear um jogo"
                }
                Text(title, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                Text(
                    if (picked != null) "Sorteado · toque para ver" else "${pool.size} em \"Quero jogar\"",
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
        }
    }
}
