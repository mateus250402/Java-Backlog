package com.gamesbacklog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalRepository

/** How many games have a time to beat / release date, with a button to look the rest up again. */
@Composable
fun GameDataSection() {
    val repo = LocalRepository.current
    val games by repo.games.collectAsState(initial = null)
    val sync by repo.syncState.collectAsState()
    val list = games ?: return
    val counts = remember(list) {
        val withTime = list.count { (it.timeToBeat ?: 0.0) > 0.0 }
        val noTime = list.count { it.timeToBeat == 0.0 }
        val matched = list.count { (it.igdbId ?: 0L) > 0L }
        Triple(withTime, noTime, matched)
    }
    val (withTime, noTime, matched) = counts
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Tempo para zerar em $withTime de ${list.size} jogos. $matched encontrados no IGDB." +
                if (noTime > 0) " $noTime sem tempo no IGDB nem no HowLongToBeat." else "",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "O tempo vem do IGDB e, quando ele não tem, do HowLongToBeat. A data de lançamento vem do IGDB. " +
                "O app atualiza sozinho ao abrir; use o botão para buscar de novo os que faltam.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sync.running) {
            val progress = if (sync.total > 0) sync.done.toFloat() / sync.total else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().clip(CircleShape))
            Text("Atualizando ${sync.done} de ${sync.total}...", style = MaterialTheme.typography.labelMedium)
        } else if (sync.finishedAt != null) {
            Text(
                if (sync.total == 0) "Tudo atualizado." else "Última atualização: ${sync.found} jogo(s) ganharam tempo para zerar.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        sync.error?.let {
            Text("Último erro: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = { repo.startBackfill(force = true) },
            enabled = !sync.running,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Rounded.Refresh, null)
            Text("  Atualizar dados dos jogos")
        }
    }
}
