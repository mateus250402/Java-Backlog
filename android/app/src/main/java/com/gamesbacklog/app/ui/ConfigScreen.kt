package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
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

/** Categorias de Ajustes. Para incluir um item novo, adicione aqui e trate em [ConfigSectionScreen]. */
enum class ConfigSection(val key: String, val title: String, val subtitle: String, val icon: ImageVector, val group: String) {
    APPEARANCE("aparencia", "Aparência", "Modo claro/escuro e temas especiais", Icons.Rounded.Palette, "Geral"),
    IGDB("igdb", "APIs e contas", "IGDB, PlayStation Network, Steam, tempo para zerar e lançamentos", Icons.Rounded.Key, "Geral"),
    BACKUP("backup", "Backup", "Exportar, restaurar, backup automático e importar do PC", Icons.Rounded.CloudSync, "Seus dados"),
    SHARE("compartilhar", "Compartilhar com amigos", "Comparar backlogs, indicados e seu nome nos links", Icons.Rounded.Share, "Amigos"),
    HELP("tutorial", "Tutorial e dicas", "Rever as dicas de cada tela", Icons.Rounded.Lightbulb, "Sobre o app"),
    UPDATES("atualizacoes", "Atualizações", "Versão instalada e novas versões", Icons.Rounded.SystemUpdate, "Sobre o app"),
    DIAGNOSTICS("diagnostico", "Diagnóstico", "Registro de erros do app", Icons.Rounded.BugReport, "Sobre o app");

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key }
    }
}

@Composable
fun ConfigScreen(themeMode: ThemeMode, onOpenSection: (ConfigSection) -> Unit) {
    val repo = LocalRepository.current
    val saved by repo.credentials.collectAsState(initial = null)
    val psnIn by (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.gamesbacklog.app.BacklogApp).psn.signedIn.collectAsState(initial = false)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ConfigSection.entries.groupBy { it.group }.forEach { (group, items) ->
            Column {
                Text(
                    group,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        items.forEachIndexed { index, section ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            val subtitle = when (section) {
                                ConfigSection.APPEARANCE -> "Modo ${themeMode.label.lowercase()} e temas especiais"
                                ConfigSection.IGDB -> (if (saved?.isComplete == true) "IGDB conectada" else "IGDB não configurada: busca desligada") +
                                    if (psnIn) " · PSN conectada" else " · PSN desconectada"
                                else -> section.subtitle
                            }
                            ListItem(
                                headlineContent = { Text(section.title) },
                                supportingContent = { Text(subtitle) },
                                leadingContent = { Icon(section.icon, null, tint = MaterialTheme.colorScheme.primary) },
                                trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
                                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                modifier = Modifier.clickable { onOpenSection(section) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfigSectionScreen(
    section: ConfigSection,
    themeMode: ThemeMode,
    onOpenBacklog: () -> Unit,
    onCompare: () -> Unit,
    onOpenPicks: () -> Unit,
    onOpenGame: (Long) -> Unit,
) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (section) {
            ConfigSection.APPEARANCE -> {
                SectionCard("Modo") {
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
            }
            ConfigSection.IGDB -> {
                SectionCard("Chaves da API IGDB") { IgdbSection() }
                SectionCard("PlayStation Network") { PsnSection() }
                SectionCard("Steam") { SteamProfileSection() }
                SectionCard("Adicionar jogos das contas") { AccountImportSection() }
                SectionCard("Tempo para zerar e lançamentos") { GameDataSection() }
            }
            ConfigSection.BACKUP -> {
                SectionCard(null) { BackupSection(onCompare) }
                SectionCard("Importar do PC") { ImportSection(onOpenBacklog) }
            }
            ConfigSection.SHARE -> SectionCard(null) { ShareLinksSection(onCompare, onOpenPicks) }
            ConfigSection.HELP -> TutorialSection(onRestart = onOpenBacklog)
            ConfigSection.UPDATES -> SectionCard(null) { UpdateSection() }
            ConfigSection.DIAGNOSTICS -> SectionCard(null) { CrashSection() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IgdbSection() {
    val repo = LocalRepository.current
    val vm: ConfigViewModel = viewModel { ConfigViewModel(repo) }
    val saved by vm.credentials.collectAsState()
    val state by vm.state.collectAsState()
    val uri = LocalUriHandler.current
    val snackbar = LocalSnackbar.current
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

        if (saved?.isComplete == true) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                Text("  Conectada. Busca e recomendações ativas.", color = MaterialTheme.colorScheme.secondary)
            }
        } else {
            Text(
                "Sem as chaves você ainda usa Meus jogos e o sorteio. Busca e recomendações precisam da API.",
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
