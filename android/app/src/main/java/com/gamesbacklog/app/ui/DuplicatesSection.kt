package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Duplicates
import com.gamesbacklog.core.GameFilter

/** Lists games that appear more than once in the backlog (same name, cover or IGDB id). */
@Composable
fun DuplicatesSection(onOpenGame: (Long) -> Unit) {
    val repo = LocalRepository.current
    val games by repo.games.collectAsState(initial = null)
    val groups = remember(games) { games?.let(Duplicates::groups) }
    when {
        groups == null -> Unit
        groups.isEmpty() -> Text(
            "Nenhum jogo repetido no backlog. Ao adicionar, o app avisa se o jogo já estiver na lista.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${groups.size} jogo(s) aparecem mais de uma vez. Toque para abrir e excluir a cópia.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            groups.forEachIndexed { i, group ->
                if (i > 0) HorizontalDivider()
                group.forEach { game ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onOpenGame(game.id) }.padding(vertical = 4.dp),
                    ) {
                        Cover(game.coverUrl, Modifier.width(36.dp).aspectRatio(3f / 4f).clip(MaterialTheme.shapes.extraSmall))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(game.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                game.platform + " · " + GameFilter.statusLabel(game),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
