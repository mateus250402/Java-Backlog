package com.gamesbacklog.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.MainActivity
import com.gamesbacklog.core.Game
import kotlinx.coroutines.flow.first

private val PICK = longPreferencesKey("picked_game")

class BacklogWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as BacklogApp).repository
        provideContent {
            val games by repo.games.collectAsState(initial = null)
            val prefs = currentState<Preferences>()
            GlanceTheme { Content(games, prefs[PICK]) }
        }
    }

    companion object {
        suspend fun refresh(context: Context) = BacklogWidget().updateAll(context)
    }
}

class BacklogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BacklogWidget()
}

class DrawGameAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = (context.applicationContext as BacklogApp).repository
        val queue = repo.games.first().filter { it.inQueue && !it.playing }
        updateAppWidgetState(context, glanceId) { prefs -> prefs[PICK] = queue.randomOrNull()?.id ?: -1L }
        BacklogWidget().update(context, glanceId)
    }
}

@Composable
private fun Content(games: List<Game>?, pickedId: Long?) {
    val all = games.orEmpty()
    val picked = pickedId?.let { id -> all.firstOrNull { it.id == id && !it.played } }
    val playing = all.firstOrNull { it.playing }
    val (label, game) = when {
        picked != null -> "🎲 Sorteado da fila" to picked
        playing != null -> "▶ Jogando agora" to playing
        else -> "Próximo da fila" to all.filter { it.inQueue && !it.playing }.maxByOrNull { it.id }
    }
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, game?.coverUrl) { value = loadCover(context, game?.coverUrl) }

    Row(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover?.let {
            Image(
                ImageProvider(it),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.width(60.dp).height(80.dp).cornerRadius(12.dp),
            )
        }
        Column(GlanceModifier.defaultWeight().padding(horizontal = 12.dp)) {
            Text(label, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
            Text(
                game?.title ?: if (games == null) "Carregando..." else "Sua fila está vazia",
                maxLines = 2,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                game?.platform ?: "Adicione jogos no app",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
        }
        Box(
            GlanceModifier
                .size(44.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .cornerRadius(22.dp)
                .clickable(actionRunCallback<DrawGameAction>()),
            contentAlignment = Alignment.Center,
        ) { Text("🎲", style = TextStyle(fontSize = 20.sp)) }
    }
}

private suspend fun loadCover(context: Context, url: String?): Bitmap? {
    if (url.isNullOrBlank()) return null
    val request = ImageRequest.Builder(context).data(url).size(240, 320).allowHardware(false).build()
    val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
    return (result as? SuccessResult)?.image?.toBitmap()
}
