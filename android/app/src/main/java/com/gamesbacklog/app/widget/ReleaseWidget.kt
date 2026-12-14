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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.data.Upcoming
import com.gamesbacklog.core.Releases
import java.time.LocalDate

/** "Próximo lançamento": one line with the nearest awaited game (exact date) and the countdown beside it. */
class ReleaseWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(TINY, LINE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as BacklogApp
        provideContent {
            val games by app.repository.games.collectAsState(initial = null)
            val releases by app.releases.releases.collectAsState()
            val today = LocalDate.now()
            val next = games?.let { list ->
                val upcoming = app.releases.upcoming(list, releases, today)
                val nearest = Releases.next(upcoming.map { it.release }, today)
                upcoming.firstOrNull { it.release == nearest }
            }
            GlanceTheme { NextRelease(next, loading = games == null, today) }
        }
    }

    companion object {
        val TINY = DpSize(50.dp, 40.dp)
        val LINE = DpSize(120.dp, 40.dp)
    }
}

class ReleaseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ReleaseWidget()
}

@Composable
private fun NextRelease(next: Upcoming?, loading: Boolean, today: LocalDate) {
    val game = next?.game
    val context = LocalContext.current
    val size = LocalSize.current
    val cover by produceState<Bitmap?>(null, game?.coverUrl) { value = loadCover(context, game?.coverUrl, 96, 128) }
    val open = WidgetLinks.openGame(game?.id)
    val countdown = next?.let { Releases.short(it.release, today) }

    if (size.width < ReleaseWidget.LINE.width) {
        Box(
            GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground).clickable(open),
            contentAlignment = Alignment.Center,
        ) {
            Text(countdown ?: "–", style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
        return
    }

    Row(
        GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground).clickable(open),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.width(5.dp).fillMaxHeight().background(game?.let { platformAccent(it.platform) } ?: GlanceTheme.colors.outline)) {}
        Spacer(GlanceModifier.width(8.dp))
        if (game != null) CoverThumb(cover, game.platform, 30.dp, 40.dp, 6.dp)
        Column(GlanceModifier.defaultWeight().padding(horizontal = 10.dp)) {
            Text(
                game?.title ?: if (loading) "Carregando..." else "Nenhum lançamento com data",
                maxLines = 1,
                style = TextStyle(
                    color = if (game != null) GlanceTheme.colors.onSurface else GlanceTheme.colors.onSurfaceVariant,
                    fontSize = if (game != null) 14.sp else 12.sp,
                    fontWeight = if (game != null) FontWeight.Bold else FontWeight.Normal,
                ),
            )
            if (next != null) {
                Text(
                    "Próximo lançamento · " + Releases.dateLabel(next.release),
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
        }
        if (countdown != null) {
            Text(countdown, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(12.dp))
        }
    }
}
