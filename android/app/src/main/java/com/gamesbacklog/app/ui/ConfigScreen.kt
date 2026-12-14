package com.gamesbacklog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    themeMode: ThemeMode,
    onOpenBacklog: () -> Unit,
    onCompare: () -> Unit,
    onOpenPicks: () -> Unit,
    onOpenGame: (Long) -> Unit,
) {
    val repo = LocalRepository.current
    val vm: ConfigViewModel = viewModel { ConfigViewModel(repo) }
    val saved by vm.credentials.collectAsState()
    val state by vm.state.collectAsState()
    val uri = LocalUriHandler.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var clientId by rememberSaveable { mutableStateOf<String?>(null) }
    var clientSecret by rememberSaveable { mutableStateOf<String?>(null) }
    var showSecret by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(saved) {
        saved?.let {
            if (clientId == null) clientId = it.clientId
            if (clientSecret == null) clientSecret = it.clientSecret
        }
    }
    LaunchedEffect(state.success) {
        if (state.success) snackbar.showSnackbar("Chaves validadas e salvas")
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Aparência") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { scope.launch { repo.setThemeMode(mode.name) } },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    ) { Text(mode.label) }
                }
            }
        }

        SectionCard("Temas especiais") { SpecialThemeSection() }

        SectionCard("API IGDB (Twitch)") {
            if (saved?.isComplete == true) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                    Text("  Conectada. Busca e recomendações ativas.", color = MaterialTheme.colorScheme.secondary)
                }
            } else {
                Text(
                    "Sem as chaves você ainda usa o backlog e o torneio. Busca e recomendações precisam da API.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Para obter (grátis): entre no Twitch Developer Console, registre um app com OAuth Redirect http://localhost, copie o Client ID e gere um Client Secret.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = { uri.openUri("https://dev.twitch.tv/console/apps") }) {
                Text("Abrir Twitch Developer Console ")
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
            }
            OutlinedTextField(
                value = clientId.orEmpty(), onValueChange = { clientId = it.trim() },
                label = { Text("Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = clientSecret.orEmpty(), onValueChange = { clientSecret = it.trim() },
                label = { Text("Client Secret") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showSecret = !showSecret }) {
                        Icon(if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (showSecret) "Ocultar" else "Mostrar")
                    }
                },
            )
            state.error?.let { MessageCard(it, Modifier.fillMaxWidth().padding(top = 12.dp)) }
            if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
            Button(
                onClick = { vm.save(clientId.orEmpty(), clientSecret.orEmpty()) },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp),
            ) { Text(if (state.saving) "Validando..." else "Validar e salvar") }
            Text(
                "As chaves ficam só neste aparelho.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        SectionCard("Sessões de jogo") { SessionReminderSection() }

        SectionCard("Compartilhar com amigos") { ShareLinksSection(onCompare, onOpenPicks) }

        SectionCard("Backup") { BackupSection(onCompare) }

        SectionCard("Jogos repetidos") { DuplicatesSection(onOpenGame) }

        SectionCard("Importar do PC") { ImportSection(onOpenBacklog) }

        SectionCard("Atualizações") { UpdateSection() }

        SectionCard("Diagnóstico") { CrashSection() }
    }
}
