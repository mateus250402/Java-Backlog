package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.data.AccountImporter
import com.gamesbacklog.core.AccountGame
import com.gamesbacklog.core.ImportGroup
import kotlinx.coroutines.launch

/** Ajustes → APIs e contas: find PSN/Steam games missing from the backlog and pick which to add. */
@Composable
fun AccountImportSection() {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Procura nos seus jogos da PSN e da Steam os que ainda não estão no app. Você escolhe quais adicionar; " +
                "cada um é buscado na IGDB e já vem com a lista de troféus e o que você ganhou online.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Procurar jogos que faltam") }
    }
    if (open) AccountImportSheet(onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountImportSheet(onDismiss: () -> Unit) {
    val app = LocalContext.current.applicationContext as BacklogApp
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val importer = remember { AccountImporter(repo, app.psn, app.trophies) }
    var games by remember { mutableStateOf<List<AccountGame>?>(null) }
    var notes by remember { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<AccountGame>>(emptySet()) }
    var adding by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching { importer.scan() }
            .onSuccess { s -> games = s.games; notes = s.notes; selected = s.games.filter { it.group == ImportGroup.NEW }.toSet() }
            .onFailure { error = it.message ?: "Não foi possível ler as contas." }
    }

    ModalBottomSheet(onDismissRequest = { if (adding == null) onDismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("Jogos das suas contas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            val list = games
            when {
                error != null -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 12.dp))
                list == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                list.isEmpty() -> Text("Nada faltando: todos os jogos das contas já estão no app.", modifier = Modifier.padding(vertical = 12.dp))
                adding != null -> Row(Modifier.padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text("  $adding", style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    Text("${selected.size} de ${list.size} selecionados", style = MaterialTheme.typography.bodyMedium)
                    LazyColumn(Modifier.height(440.dp)) {
                        list.groupBy { it.group }.toSortedMap().forEach { (group, inGroup) ->
                            item(key = "h_" + group.name) {
                                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${group.title} (${inGroup.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        if (group.hint.isNotEmpty()) Text(group.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val all = inGroup.all { it in selected }
                                    TextButton(onClick = { selected = if (all) selected - inGroup.toSet() else selected + inGroup }) {
                                        Text(if (all) "Nenhum" else "Todos")
                                    }
                                }
                            }
                            items(inGroup, key = { it.group.name + it.name + it.platform }) { g ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selected = if (g in selected) selected - g else selected + g }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(checked = g in selected, onCheckedChange = { selected = if (it) selected + g else selected - g })
                                    Column(Modifier.weight(1f)) {
                                        Text(g.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            listOfNotNull(
                                                g.source, g.playedInfo,
                                                when {
                                                    g.platinum -> "entra como Platinado"
                                                    g.played == true && g.barelyPlayed -> "entra como Abandonado"
                                                    g.played == true -> "entra como Finalizado"
                                                    else -> null
                                                },
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        g.similarTo?.let {
                                            Text("Você tem: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            val chosen = list.filter { it in selected }
                            adding = "Adicionando 1 de ${chosen.size}…"
                            scope.launch {
                                val n = runCatching { importer.add(chosen) { i -> adding = "Adicionando ${i + 1} de ${chosen.size}…" } }.getOrDefault(0)
                                adding = null
                                onDismiss()
                                snackbar.showSnackbar("$n jogos adicionados")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) { Text("Adicionar ${selected.size}") }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
        }
    }
}
