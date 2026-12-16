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
    var busy by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val login = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val code = result.data?.getStringExtra(com.gamesbacklog.app.PsnLoginActivity.EXTRA_CODE) ?: return@rememberLauncherForActivityResult
        busy = "Entrando e lendo os jogos seus e dos amigos…"
        scope.launch {
            val r = runCatching { app.psn.signIn(code) }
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
            "O login é o da própria Sony. O app guarda só o acesso no seu celular e nunca vê a sua senha.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val b = busy
        when {
            b != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("  $b", style = MaterialTheme.typography.bodyMedium)
            }
            !signedIn -> Button(onClick = { login.launch(android.content.Intent(context, com.gamesbacklog.app.PsnLoginActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Login, null, Modifier.size(18.dp))
                Text("  Entrar na PSN")
            }
            else -> {
                Text(
                    "Conectada." + if (indexedAt > 0) " Jogos seus e dos amigos lidos em ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(indexedAt))}." else "",
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = {
                        busy = "Lendo os jogos seus e dos amigos…"
                        scope.launch {
                            val n = runCatching { app.psn.rebuildIndex() }
                            runCatching { app.trophies.afterPsnSignIn(repo.allGames(), repo) }
                            busy = null
                            snackbar.showSnackbar(n.fold({ "$it listas de troféus encontradas" }, { it.message ?: "Falhou" }))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Text("  Atualizar agora")
                }
                TextButton(onClick = { scope.launch { app.psn.signOut() } }) {
                    Text("Sair da PSN", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
