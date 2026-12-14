@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.ShareLink
import com.gamesbacklog.core.SharedGame

/** Opens the Android share sheet (WhatsApp, copy, ...) with the game's name and link. */
fun shareGame(context: Context, name: String, igdbId: Long?) {
    val text = ShareLink.message(SharedGame(name, igdbId))
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_TITLE, name)
    }
    context.startActivity(Intent.createChooser(send, "Compartilhar $name"))
}

@Composable
fun ShareIconButton(name: String, igdbId: Long?, filled: Boolean = false) {
    val context = LocalContext.current
    if (filled) {
        FilledTonalIconButton(onClick = { shareGame(context, name, igdbId) }) { Icon(Icons.Rounded.Share, "Compartilhar") }
    } else {
        androidx.compose.material3.IconButton(onClick = { shareGame(context, name, igdbId) }) {
            Icon(Icons.Rounded.Share, "Compartilhar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A game opened from a friend's link. If it is already in this backlog the screen hands over to its
 * details ([onOwned]); otherwise it shows the IGDB info with an "Adicionar" button.
 */
@Composable
fun SharedGameScreen(
    shared: SharedGame,
    onBack: () -> Unit,
    onOwned: (Long) -> Unit,
    onAdded: (Long) -> Unit,
    onOpenConfig: () -> Unit,
) {
    val repo = LocalRepository.current
    val vm: SharedGameViewModel = viewModel(key = "shared-${shared.igdbId}-${shared.name}") { SharedGameViewModel(repo, shared) }
    val state by vm.state.collectAsState()
    var adding by remember { mutableStateOf<Game?>(null) }

    LaunchedEffect(state) { (state as? SharedState.Owned)?.let { onOwned(it.id) } }
    val s = state as? SharedState.NotOwned ?: return Loading()
    val info = s.info
    val name = info?.name ?: shared.name.ifBlank { "Jogo compartilhado" }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(400.dp)) {
                Cover(info?.coverUrl, Modifier.fillMaxSize().blur(28.dp).alpha(0.55f))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 12.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).width(210.dp).aspectRatio(3f / 4f),
                ) { Cover(info?.coverUrl, Modifier.fillMaxSize(), hiRes = true) }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Um amigo te indicou",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Ainda não está no seu backlog.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        adding = Game(title = name, coverUrl = info?.coverUrl, platform = info?.let(::guessPlatform) ?: "PC")
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                    Text("  Adicionar ao backlog")
                }
                ReviewButton(name, Modifier.fillMaxWidth())
                s.error?.let { error ->
                    MessageCard(error, Modifier.fillMaxWidth()) {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.load() }) { Text("Tentar novamente") }
                    }
                }
                info?.let { GameInfoCard(it) }
                Spacer(Modifier.navigationBarsPadding().height(8.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
            Spacer(Modifier.weight(1f))
            ShareIconButton(name, info?.id ?: shared.igdbId, filled = true)
        }
    }

    adding?.let { game ->
        AddSheet(
            initial = game,
            info = info,
            onDismiss = { adding = null },
            onConfirm = { final ->
                adding = null
                vm.add(final, onAdded)
            },
        )
    }
}

/** True when Android opens the shared-game links in this app (verified App Link or chosen by the user). */
private fun linksOpenInApp(context: Context): Boolean {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(android.content.pm.verify.domain.DomainVerificationManager::class.java) ?: return true
    val state = runCatching { manager.getDomainVerificationUserState(context.packageName) }.getOrNull() ?: return true
    val host = state.hostToStateMap[ShareLink.HOST] ?: return true
    return host != android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE
}

@Composable
fun ShareLinksSection() {
    val context = LocalContext.current
    var inApp by remember { mutableStateOf(linksOpenInApp(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        inApp = linksOpenInApp(context)
        onPauseOrDispose {}
    }
    Text(
        "Use o botão Compartilhar em um jogo para mandar o link para um amigo. Quem tem o app abre o jogo direto nele.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (inApp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
            Text("  Links de jogos abrem neste app.", color = MaterialTheme.colorScheme.secondary)
        }
    } else {
        Text(
            "Para os links abrirem direto aqui, e não no navegador, ative o endereço ${ShareLink.HOST} em \"Abrir por padrão\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        TextButton(onClick = {
            val intent = Intent(
                android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}"),
            )
            runCatching { context.startActivity(intent) }
        }) { Text("Abrir links no app") }
    }
}
