package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.core.Psn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Ajustes → PlayStation Network: sign in with Sony's own page, see the index, sign out. */
@Composable
fun PsnSection() {
    val app = LocalContext.current.applicationContext as BacklogApp
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val signedIn by app.psn.signedIn.collectAsState(initial = false)
    val indexedAt by app.psn.indexedAt.collectAsState(initial = 0L)
    val indexInfo by app.psn.indexInfo.collectAsState(initial = null)
    var busy by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var pasting by remember { mutableStateOf(false) }
    fun connect(npsso: String) {
        pasting = false
        busy = "Entrando e lendo os jogos seus e dos amigos…"
        scope.launch {
            val r = runCatching { app.psn.signInNpsso(npsso) }
            if (r.isSuccess) runCatching { app.trophies.afterPsnSignIn(repo.allGames(), repo) }
            busy = null
            snackbar.showSnackbar(if (r.isSuccess) "PSN conectada" else r.exceptionOrNull()?.message ?: "Não foi possível entrar")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Com a sua conta da PSN, o app acha a lista de troféus de qualquer jogo de PlayStation que você ou um amigo seu " +
                "já jogou online, com bronze, prata, ouro e platina. A marcação continua sua, então serve para o console offline também.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Você entra no site da PlayStation pelo navegador e cola aqui um código da Sony. O app guarda só o acesso no seu celular e nunca vê a sua senha.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val b = busy
        when {
            b != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("  $b", style = MaterialTheme.typography.bodyMedium)
            }
            !signedIn -> Button(onClick = { pasting = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Login, null, Modifier.size(18.dp))
                Text("  Entrar na PSN")
            }
            else -> {
                Text(
                    "Conectada." + if (indexedAt > 0) " Jogos seus e dos amigos lidos em ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(indexedAt))}." else "",
                    fontWeight = FontWeight.Bold,
                )
                indexInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedButton(
                    onClick = {
                        busy = "Lendo os jogos seus e dos amigos…"
                        scope.launch {
                            val n = runCatching { app.psn.rebuildIndex() }
                            runCatching { app.trophies.afterPsnSignIn(repo.allGames(), repo) }
                            val marked = runCatching { app.trophies.syncAll(repo.allGames(), repo) }.getOrDefault(0)
                            busy = null
                            snackbar.showSnackbar(n.fold({ "$it listas conhecidas · $marked troféus marcados pelo que você ganhou" }, { it.message ?: "Falhou" }))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Text("  Atualizar agora")
                }
                PsnExtraProfiles()
                TextButton(onClick = { scope.launch { app.psn.signOut() } }) {
                    Text("Sair da PSN", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (pasting) PsnCodeDialog(onDismiss = { pasting = false }, onCode = ::connect)
}

/** Three steps: sign in on the browser, open Sony's code page, paste the code here. */
@Composable
private fun PsnCodeDialog(onDismiss: () -> Unit, onCode: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    val npsso = Psn.npssoFrom(text)
    fun open(url: String) {
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entrar na PSN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Entre na sua conta no site da PlayStation (botão Entrar, no topo).", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { open(Psn.SIGNIN_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir playstation.com") }
                Text("2. Depois de entrar, abra a página do código e copie o texto todo.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { open(Psn.NPSSO_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir página do código") }
                Text("3. Volte aqui e cole.", style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Código (npsso)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        TextButton(onClick = { clipboard.getText()?.text?.let { text = it } }) { Text("Colar") }
                    },
                    isError = text.isNotBlank() && npsso == null,
                    supportingText = {
                        if (text.isNotBlank() && npsso == null) {
                            Text("Não achei o código. Se aparecer \"Invalid login\", você ainda não entrou no site.")
                        }
                    },
                )
            }
        },
        confirmButton = { Button(onClick = { npsso?.let(onCode) }, enabled = npsso != null) { Text("Conectar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Public profiles whose games also feed the search, for games no friend has played. */
@Composable
private fun PsnExtraProfiles() {
    val app = LocalContext.current.applicationContext as BacklogApp
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val profiles by app.psn.extraProfiles.collectAsState(initial = emptyList())
    var id by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Perfis extras para busca", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            "Se um jogo não aparece porque nenhum amigo jogou, adicione o ID da PSN de alguém com troféus públicos e muitos jogos, " +
                "como um caçador de troféus do ranking do PSNProfiles. O app só lê a lista de jogos dessa pessoa.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        profiles.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p, modifier = Modifier.weight(1f))
                TextButton(enabled = !busy, onClick = { scope.launch { busy = true; app.psn.removeProfile(p); busy = false } }) { Text("Remover") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedTextField(
                value = id,
                onValueChange = { id = it.trim() },
                label = { Text("ID da PSN") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                enabled = id.length >= 3 && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        val r = runCatching { app.psn.addProfile(id) }
                        busy = false
                        if (r.isSuccess) id = ""
                        snackbar.showSnackbar(r.fold({ "Perfil adicionado: $it listas conhecidas" }, { it.message ?: "Falhou" }))
                    }
                },
            ) { Text(if (busy) "Lendo…" else "Adicionar") }
        }
    }
}

/** Ajustes: the user's public Steam profile, to mark achievements already unlocked. */
@Composable
fun SteamProfileSection() {
    val app = LocalContext.current.applicationContext as BacklogApp
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val saved by app.psn.steamProfile.collectAsState(initial = null)
    var text by remember(saved) { mutableStateOf(saved.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Cole o link do seu perfil da Steam (ou o ID). O app marca sozinho as conquistas que você já desbloqueou. " +
                "O perfil e os \"Detalhes de jogos\" precisam estar públicos nas configurações de privacidade da Steam.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Perfil da Steam") },
            placeholder = { Text("steamcommunity.com/id/seunome") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            isError = text.isNotBlank() && com.gamesbacklog.core.Trophies.steamProfileBase(text) == null,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !busy && text.isNotBlank() && com.gamesbacklog.core.Trophies.steamProfileBase(text) != null,
                onClick = {
                    busy = true
                    scope.launch {
                        app.psn.setSteamProfile(com.gamesbacklog.core.Trophies.steamProfileBase(text))
                        val n = runCatching { app.trophies.syncAll(repo.allGames(), repo) }.getOrDefault(0)
                        busy = false
                        snackbar.showSnackbar(
                            if (n > 0) "Perfil salvo · $n conquistas marcadas"
                            else "Perfil salvo. Nenhuma conquista nova nos jogos de PC do app; use \"Adicionar jogos das contas\" para trazer os que faltam.",
                        )
                    }
                },
            ) { Text(if (busy) "Sincronizando…" else "Salvar e sincronizar") }
            if (saved != null) TextButton(onClick = { scope.launch { app.psn.setSteamProfile(null) } }) { Text("Remover") }
        }
        val apiKey by app.psn.steamApiKeyFlow.collectAsState(initial = null)
        var keyText by remember(apiKey) { mutableStateOf(apiKey.orEmpty()) }
        Text(
            "Opcional: com uma chave da API da Steam (steamcommunity.com/dev/apikey), \"Adicionar jogos das contas\" lê a sua biblioteca toda, não só os jogos recentes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it.trim() },
                label = { Text("Chave da API da Steam") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { scope.launch { app.psn.setSteamApiKey(keyText); snackbar.showSnackbar(if (keyText.isBlank()) "Chave removida" else "Chave salva") } }) {
                Text("Salvar")
            }
        }
    }
}
