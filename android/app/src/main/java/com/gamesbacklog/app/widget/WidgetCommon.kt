package com.gamesbacklog.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.gamesbacklog.app.MainActivity
import com.gamesbacklog.core.Game

/** Extras read by [MainActivity] to open a game or a tab straight from a widget. */
object WidgetLinks {
    const val GAME_ID = "widget_game_id"
    const val TAB = "widget_tab"
    const val TAB_DRAW = "draw"
    /** Opens the "Registrar sessão" sheet; value = game id, 0 to choose. */
    const val LOG_SESSION = "log_session_game_id"
    const val ACTION_LOG_SESSION = "com.gamesbacklog.app.LOG_SESSION"
    const val ACTION_TOGGLE_TIMER = "com.gamesbacklog.app.TOGGLE_TIMER"

    private val gameKey = ActionParameters.Key<Long>(GAME_ID)
    private val tabKey = ActionParameters.Key<String>(TAB)

    fun openGame(id: Long?): Action =
        if (id == null) openApp() else actionStartActivity<MainActivity>(actionParametersOf(gameKey to id))

    private val sessionKey = ActionParameters.Key<Long>(LOG_SESSION)

    fun logSession(id: Long?): Action = actionStartActivity<MainActivity>(actionParametersOf(sessionKey to (id ?: 0L)))

    fun openDraw(): Action = actionStartActivity<MainActivity>(actionParametersOf(tabKey to TAB_DRAW))

    fun openApp(): Action = actionStartActivity<MainActivity>()
}

object Widgets {
    suspend fun refreshAll(context: Context) {
        BacklogWidget().updateAll(context)
        DrawWidget().updateAll(context)
        QueueWidget().updateAll(context)
        StatsWidget().updateAll(context)
        ReleaseWidget().updateAll(context)
    }
}

/** "Quero jogar": what the draw, duel and queue use. */
fun List<Game>.wantToPlay(): List<Game> = filter { it.inQueue && !it.playing && !it.wishlist }

fun List<Game>.nowPlaying(): List<Game> = filter { it.playing }

/** Same accent as the platform border on the app's game cards. */
fun platformAccent(platform: String) = when (platform) {
    "PlayStation" -> ColorProvider(day = Color(0xFF0050D9), night = Color(0xFF4C86FF))
    "Nintendo" -> ColorProvider(day = Color(0xFFE60012), night = Color(0xFFF0545B))
    "Xbox" -> ColorProvider(day = Color(0xFF107C10), night = Color(0xFF3FB25A))
    "Retro" -> ColorProvider(day = Color(0xFFD9822B), night = Color(0xFFF2A541))
    else -> ColorProvider(day = Color(0xFF6B7280), night = Color(0xFF9AA0AE))
}

suspend fun loadCover(context: Context, url: String?, width: Int = 180, height: Int = 240): Bitmap? {
    if (url.isNullOrBlank()) return null
    val request = ImageRequest.Builder(context).data(url).size(width, height).allowHardware(false).build()
    val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
    return (result as? SuccessResult)?.image?.toBitmap()
}

suspend fun loadCovers(context: Context, games: List<Game>, width: Int = 96, height: Int = 128): Map<Long, Bitmap> =
    games.mapNotNull { g -> loadCover(context, g.coverUrl, width, height)?.let { g.id to it } }.toMap()

/** Cover thumbnail, or a platform-colored placeholder when there is none. */
@Composable
fun CoverThumb(cover: Bitmap?, platform: String, width: Dp, height: Dp, radius: Dp = 8.dp) {
    if (cover != null) {
        Image(
            ImageProvider(cover),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.width(width).height(height).cornerRadius(radius),
        )
    } else {
        Box(
            GlanceModifier.width(width).height(height).cornerRadius(radius).background(GlanceTheme.colors.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("🎮", style = TextStyle(fontSize = 14.sp, color = platformAccent(platform)))
        }
    }
}
