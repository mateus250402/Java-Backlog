package com.gamesbacklog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Recommend
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.FriendPick
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameIdentity
import kotlinx.coroutines.launch

/**
 * Games friends recommended: from single-game links and from "Quero jogar" in a comparison. Each row says
 * who sent it and whether it is already in the backlog.
 */
@Composable
fun FriendPicksScreen(onOpenGame: (Long) -> Unit, onOpenShared: (FriendPick) -> Unit, onCompare: () -> Unit) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val picks by repo.friendPicks.collectAsState(initial = null)
    val games by repo.games.collectAsState(initial = emptyList())
    val list = picks ?: return Loading()
    val owned = remember(games) { GameIdentity.Index(games) }

    if (list.isEmpty()) {
        EmptyState(
            Icons.Rounded.Recommend,
            "Nenhuma indicação ainda",
            "Jogos que amigos mandarem por link, ou que você marcar como \"Quero jogar\" ao comparar backlogs, aparecem aqui com o nome de quem indicou.",
        ) { TextButton(onClick = onCompare) { Text("Comparar com um amigo") } }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(list, key = { "${it.at}-${it.title}-${it.from}" }) { pick ->
            val game = owned.find(pick.ref).firstOrNull()
            PickRow(
                pick = pick,
                game = game,
                onClick = { if (game != null) onOpenGame(game.id) else onOpenShared(pick) },
                onAdd = {
                    scope.launch { repo.add(Game(title = pick.title, coverUrl = pick.coverUrl, igdbId = pick.igdbId?.takeIf { it > 0 })) }
                },
                onRemove = { scope.launch { repo.removeFriendPick(pick) } },
            )
        }
    }
}

@Composable
private fun PickRow(pick: FriendPick, game: Game?, onClick: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game?.coverUrl ?: pick.coverUrl, Modifier.width(52.dp).aspectRatio(3f / 4f), grayscale = game != null && !game.played)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(game?.title ?: pick.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val who = pick.from.ifBlank { "um amigo" }
                Text(
                    "Indicado por $who" + if (pick.at > 0) " · ${formatDate(pick.at)}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (game != null) {
                    Text(
                        when {
                            game.playing -> "Jogando agora"
                            game.played -> "Finalizado" + if (game.score > 0) " · nota ${formatScore(game.score)}" else ""
                            else -> "Na sua fila"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (game == null) {
                FilledTonalButton(onClick = onAdd, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Adicionar") }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, "Remover indicação", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
