package com.gamesbacklog.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository

@Composable
fun ImportSection(onOpenBacklog: () -> Unit) {
    val repo = LocalRepository.current
    val context = LocalContext.current.applicationContext
    val vm: ImportViewModel = viewModel { ImportViewModel(repo, context) }
    val state by vm.state.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.open(uri)
    }

    Text(
        "Copie o backlog.db da versão de PC (pasta .games-backlog do seu usuário) para o celular e selecione aqui. Jogos repetidos não são duplicados.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 12.dp),
    )

    when (val s = state) {
        ImportUiState.Idle -> FilledTonalButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Download, null)
            Text("  Escolher backlog.db")
        }
        ImportUiState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
        is ImportUiState.ChooseUser -> Column {
            Text("De qual conta importar?", fontWeight = FontWeight.Bold)
            s.users.forEach { user ->
                ListItem(
                    headlineContent = { Text(user.email) },
                    supportingContent = { Text("${user.gameCount} jogos") },
                    leadingContent = { Icon(Icons.Rounded.Person, null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.padding(top = 8.dp).clip(MaterialTheme.shapes.medium).clickable { vm.choose(user.id) },
                )
            }
            TextButton(onClick = vm::reset) { Text("Cancelar") }
        }
        is ImportUiState.Done -> Column {
            Text(
                "${s.added} jogo(s) importado(s)" + if (s.duplicates > 0) ", ${s.duplicates} já estavam no app." else ".",
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
            )
            Row {
                TextButton(onClick = onOpenBacklog) { Text("Ver meus jogos") }
                TextButton(onClick = vm::reset) { Text("Importar outro") }
            }
        }
        is ImportUiState.Error -> Column {
            MessageCard(s.message, Modifier.fillMaxWidth())
            TextButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Escolher outro arquivo") }
        }
    }
}
