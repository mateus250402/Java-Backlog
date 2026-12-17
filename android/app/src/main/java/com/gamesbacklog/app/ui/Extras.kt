package com.gamesbacklog.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.core.Game

/** Links to things outside the app: soundtrack, guides, walkthroughs. All are searches, no API keys. */
object ExternalLinks {
    private fun enc(s: String) = Uri.encode(s)

    fun youtube(query: String) = "https://www.youtube.com/results?search_query=" + enc(query)

    fun web(query: String) = "https://www.google.com/search?q=" + enc(query)

    /** "trophy" for PlayStation, "achievement" elsewhere: the word guides use. */
    private fun term(platform: String) = if (platform == "PlayStation") "trophy" else "achievement"

    fun trophyGuide(game: Game) = web("${game.title} ${term(game.platform)} guide")

    fun walkthrough(game: Game) = youtube("${game.title} detonado")

    fun trophyVideo(gameTitle: String, platform: String, trophy: String) = youtube("$gameTitle $trophy ${term(platform)} guide")

    fun trophyWeb(gameTitle: String, platform: String, trophy: String) = web("$gameTitle \"$trophy\" ${term(platform)} guide")

    /** Opens the soundtrack search in the Spotify app, or on the web when it isn't installed. */
    fun openSoundtrack(context: Context, title: String) {
        val query = "$title soundtrack"
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + enc(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(app)
        } catch (_: ActivityNotFoundException) {
            open(context, "https://open.spotify.com/search/" + enc(query))
        }
    }

    fun open(context: Context, url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** "Extras" group of the game screen: soundtrack, guides and videos, two buttons per row. */
@Composable
fun GameExtras(game: Game, showPrice: Boolean, showTrailer: Boolean) {
    val context = LocalContext.current
    val buttons = buildList<Triple<ImageVector, String, () -> Unit>> {
        add(Triple(Icons.Rounded.LibraryMusic, "Trilha sonora", { ExternalLinks.openSoundtrack(context, game.title) }))
        add(Triple(Icons.Rounded.OndemandVideo, "Detonado", { ExternalLinks.open(context, ExternalLinks.walkthrough(game)) }))
        add(Triple(Icons.AutoMirrored.Rounded.MenuBook, "Guia de troféus", { ExternalLinks.open(context, ExternalLinks.trophyGuide(game)) }))
        add(Triple(Icons.Rounded.OndemandVideo, if (showTrailer) "Trailer" else "Review", {
            ExternalLinks.open(context, ExternalLinks.youtube(game.title + if (showTrailer) " trailer" else " game review"))
        }))
        if (showPrice) {
            add(Triple(Icons.Rounded.Sell, "Consultar preço", {
                ExternalLinks.open(context, "https://www.google.com/search?tbm=shop&q=" + Uri.encode("${game.title} ${game.platform} jogo"))
            }))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        buttons.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (icon, label, action) ->
                    FilledTonalButton(onClick = action, modifier = Modifier.weight(1f)) {
                        Icon(icon, null, Modifier.size(18.dp))
                        Text("  $label", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** "?" on a trophy: a video or a written guide for that trophy. */
@Composable
fun TrophyGuideButton(gameTitle: String, platform: String, trophy: String) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Rounded.HelpOutline, "Guia deste troféu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(
                text = { Text("Vídeo no YouTube") },
                leadingIcon = { Icon(Icons.Rounded.OndemandVideo, null) },
                onClick = { open = false; ExternalLinks.open(context, ExternalLinks.trophyVideo(gameTitle, platform, trophy)) },
            )
            DropdownMenuItem(
                text = { Text("Guia escrito") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null) },
                onClick = { open = false; ExternalLinks.open(context, ExternalLinks.trophyWeb(gameTitle, platform, trophy)) },
            )
        }
    }
}
