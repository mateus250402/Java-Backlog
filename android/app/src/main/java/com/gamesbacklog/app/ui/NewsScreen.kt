@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.MatchedNews
import com.gamesbacklog.core.News
import com.gamesbacklog.core.NewsItem
import com.gamesbacklog.core.NewsKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

/** Last download, kept for the app's lifetime so going back and forth doesn't fetch every feed again. */
private object NewsCache {
    var items: List<NewsItem>? = null
    var at: Long = 0
}

private enum class NewsFilter(val label: String) { ALL("Tudo"), NEWS("Notícias"), TRAILERS("Trailers") }

@Composable
fun NewsScreen() {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val games by repo.games.collectAsState(initial = emptyList())
    var items by remember { mutableStateOf(NewsCache.items) }
    var loading by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(NewsFilter.ALL) }
    var only by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            val fresh = withContext(Dispatchers.IO) { News.fetchAll() }
            if (fresh.isNotEmpty() || NewsCache.items == null) {
                NewsCache.items = fresh
                NewsCache.at = System.currentTimeMillis()
                items = fresh
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { if (NewsCache.items == null || System.currentTimeMillis() - NewsCache.at > 30 * 60_000) refresh() }

    val keywords = remember(games) { News.keywords(games) }
    val matched = remember(items, keywords) { items?.let { News.match(it, keywords) } }
    val shown = matched.orEmpty().filter { m ->
        (filter == NewsFilter.ALL || (filter == NewsFilter.NEWS) == (m.item.kind == NewsKind.NEWS)) &&
            (only == null || only in m.matches)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Só o que fala dos jogos e franquias da sua lista.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (loading) CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp), strokeWidth = 2.dp)
                else IconButton(onClick = ::refresh) { Icon(Icons.Rounded.Refresh, "Atualizar") }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NewsFilter.entries.forEach { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) }) }
                only?.let { name -> InputChip(selected = true, onClick = { only = null }, label = { Text("$name  ✕") }) }
            }
        }
        when {
            matched == null -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            shown.isEmpty() -> item {
                Text(
                    if (items.isNullOrEmpty()) "Não consegui baixar as notícias. Verifique sua internet e toque em atualizar."
                    else "Nada recente sobre os seus jogos por aqui. As fontes mostram só as últimas publicações, então vale olhar de novo depois.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            else -> items(shown, key = { it.item.link }) { m ->
                NewsCard(
                    m,
                    onOpen = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.item.link))) } },
                    onFilter = { only = it },
                )
            }
        }
    }
}

private fun ago(millis: Long): String {
    if (millis <= 0) return ""
    val d = Duration.between(Instant.ofEpochMilli(millis), Instant.now())
    return when {
        d.toMinutes() < 60 -> "há ${d.toMinutes().coerceAtLeast(1)} min"
        d.toHours() < 24 -> "há ${d.toHours()} h"
        d.toDays() < 30 -> "há ${d.toDays()} ${if (d.toDays() == 1L) "dia" else "dias"}"
        else -> "há ${d.toDays() / 30} ${if (d.toDays() / 30 == 1L) "mês" else "meses"}"
    }
}

@Composable
private fun NewsCard(m: MatchedNews, onOpen: () -> Unit, onFilter: (String) -> Unit) {
    val item = m.item
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir", onClick = onOpen),
    ) {
        Column {
            if (item.kind == NewsKind.TRAILER) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    AsyncImage(item.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Icon(
                        Icons.Rounded.PlayArrow,
                        "Assistir",
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(56.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(8.dp),
                    )
                }
            }
            Row(Modifier.padding(12.dp)) {
                if (item.kind == NewsKind.NEWS && item.imageUrl != null) {
                    AsyncImage(
                        item.imageUrl,
                        null,
                        Modifier.width(110.dp).aspectRatio(16f / 10f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentScale = ContentScale.Crop,
                    )
                    Box(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(item.source, ago(item.publishedAt)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.matches.forEach { name ->
                    AssistChip(onClick = { onFilter(name) }, label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
        }
    }
}
