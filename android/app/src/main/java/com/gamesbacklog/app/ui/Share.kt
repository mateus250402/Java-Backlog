@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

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
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Recommend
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.ShareLink
import com.gamesbacklog.core.SharedGame

/**
 * Opens the Android share sheet (WhatsApp, copy, ...) with the cover as a photo and the name + link as
 * its caption. Without a cover (no URL, offline and not cached) it shares only the text.
 */
suspend fun shareGame(context: Context, name: String, igdbId: Long?, coverUrl: String?, from: String? = null) {
    val text = ShareLink.message(SharedGame(name, igdbId, from))
    val image = coverFile(context, coverUrl)?.let {
        runCatching { FileProvider.getUriForFile(context, "${context.packageName}.updates", it) }.getOrNull()
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_TITLE, name)
        if (image != null) {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, image)
            clipData = android.content.ClipData.newRawUri(name, image)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
    }
    context.startActivity(Intent.createChooser(send, "Compartilhar $name"))
}

/** Writes the cover (from the offline cache when possible) to a shareable JPEG. */
private suspend fun coverFile(context: Context, url: String?): File? {
    val bitmap = com.gamesbacklog.app.widget.loadCover(context, coverUrl(url, hiRes = false), 528, 704) ?: return null
    return withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, "capa-${System.currentTimeMillis()}.jpg").also { file ->
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
            }
        }.getOrNull()
    }
}

@Composable
fun ShareIconButton(name: String, igdbId: Long?, coverUrl: String?, filled: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val onClick: () -> Unit = {
        if (!busy) {
            busy = true
            scope.launch {
                try { shareGame(context, name, igdbId, coverUrl, repo.currentProfileName()) } finally { busy = false }
            }
        }
    }
    if (filled) {
        FilledTonalIconButton(onClick = onClick, modifier = modifier) { Icon(Icons.Rounded.Share, "Compartilhar") }
    } else {
        androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier) {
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
    /** False when opened from "Indicados por amigos": the pick is already saved. */
    record: Boolean = true,
    onOwned: (Long) -> Unit,
    onAdded: (Long) -> Unit,
    onOpenConfig: () -> Unit,
) {
    val repo = LocalRepository.current
    val vm: SharedGameViewModel = viewModel(key = "shared-${shared.igdbId}-${shared.name}") { SharedGameViewModel(repo, shared, recorded = !record) }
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
                    shared.from?.let { "$it te indicou" } ?: "Um amigo te indicou",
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
                    "Ainda não está nos seus jogos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                s.error?.let { error ->
                    MessageCard(error, Modifier.fillMaxWidth()) {
                        if (error.contains("API")) TextButton(onClick = onOpenConfig) { Text("Configurar API") }
                        TextButton(onClick = { vm.load() }) { Text("Tentar novamente") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReviewButton(name, Modifier.weight(1f))
                    PriceButton(name, info?.let(::guessPlatform) ?: "PC", Modifier.weight(1f))
                }
                GameRatingsCard(info, s.timeToBeat)
                info?.let { GameAboutCard(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            adding = Game(title = name, coverUrl = info?.coverUrl, platform = info?.let(::guessPlatform) ?: "PC", igdbId = info?.id)
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                        Text("  Adicionar aos meus jogos")
                    }
                    ShareIconButton(name, info?.id ?: shared.igdbId, info?.coverUrl, filled = true)
                }
                Spacer(Modifier.navigationBarsPadding().height(8.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
            Spacer(Modifier.weight(1f))
            ShareIconButton(name, info?.id ?: shared.igdbId, info?.coverUrl, filled = true)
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
fun ShareLinksSection(onCompare: () -> Unit, onOpenPicks: () -> Unit) {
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
        modifier = Modifier.padding(bottom = 12.dp),
    )
    ProfileNameField()
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = SpacedRow, modifier = Modifier.padding(top = 8.dp)) {
        TextButton(onClick = onCompare) {
            Icon(Icons.Rounded.CompareArrows, null)
            Text("  Comparar backlogs")
        }
        TextButton(onClick = onOpenPicks) {
            Icon(Icons.Rounded.Recommend, null)
            Text("  Indicados por amigos")
        }
    }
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
