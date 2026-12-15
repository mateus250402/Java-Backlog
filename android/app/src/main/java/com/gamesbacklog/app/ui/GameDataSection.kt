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
        GameDataCounts(
            withTime = list.count { (it.timeToBeat ?: 0.0) > 0.0 },
            noTime = list.count { it.timeToBeat == 0.0 },
            onIgdb = list.count { (it.igdbId ?: 0L) > 0L },
            notOnIgdb = list.count { it.igdbId == 0L },
        )
    }
    val total = list.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$total jogos na sua lista", style = MaterialTheme.typography.titleSmall)
        CountLine("Com tempo para zerar", counts.withTime, total)
        CountLine("Sem tempo conhecido (nem IGDB, nem HowLongToBeat)", counts.noTime, total)
        CountLine("Identificados no IGDB (necessário para Aguardados)", counts.onIgdb, total)
        CountLine("Não encontrados no IGDB", counts.notOnIgdb, total)
        val waiting = total - counts.withTime - counts.noTime
        if (waiting > 0) CountLine("Ainda sem verificar o tempo", waiting, total)
        Text(
            "O tempo vem do IGDB e, quando ele não tem, do HowLongToBeat. A data de lançamento vem do IGDB. " +
                "O app atualiza sozinho ao abrir; o botão busca de novo os que faltam.",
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
        sync.igdbError?.let {
            Text("IGDB: último erro: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        sync.hltbError?.let {
            Text(
                if (it.startsWith("o HowLongToBeat limitou")) "Aviso: $it" else "Último erro: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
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

private data class GameDataCounts(val withTime: Int, val noTime: Int, val onIgdb: Int, val notOnIgdb: Int)

@Composable
private fun CountLine(label: String, count: Int, total: Int) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            "$count" + if (total > 0) "  (${count * 100 / total}%)" else "",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
}
