package com.gamesbacklog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gamesbacklog.app.LocalUpdater
import com.gamesbacklog.app.data.UpdateState
import java.io.File

@Composable
private fun NotesList(notes: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        notes.forEach { note ->
            Row {
                Text("•  ", color = MaterialTheme.colorScheme.primary)
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Global dialog: shows when a newer release exists and walks through download and install. */
@Composable
fun UpdateDialog() {
    val updater = LocalUpdater.current
    val context = LocalContext.current
    val state by updater.state.collectAsState()
    val dismissed by updater.dismissed.collectAsState()
    val whatsNew by updater.whatsNew.collectAsState()

    whatsNew?.let { notes ->
        AlertDialog(
            onDismissRequest = { updater.dismissWhatsNew() },
            icon = { Icon(Icons.Rounded.NewReleases, null) },
            title = { Text("Novidades da versão ${updater.currentVersionName}") },
            text = { NotesList(notes, Modifier.heightIn(max = 360.dp)) },
            confirmButton = { Button(onClick = { updater.dismissWhatsNew() }) { Text("Entendi") } },
        )
        return
    }
    var awaitingPermission by remember { mutableStateOf<File?>(null) }

    // Back from "Permitir desta fonte": continue straight to the installer.
    LifecycleResumeEffect(awaitingPermission) {
        val file = awaitingPermission
        if (file != null && !updater.needsInstallPermission()) {
            awaitingPermission = null
            updater.install(context, file)
        }
        onPauseOrDispose {}
    }

    val release = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Ready -> s.release
        is UpdateState.Failed -> s.release
        else -> null
    }
    if (release == null || dismissed) return

    val downloading = state is UpdateState.Downloading
    AlertDialog(
        onDismissRequest = { if (!downloading) updater.dismiss() },
        icon = { Icon(Icons.Rounded.SystemUpdate, null) },
        title = { Text("Atualização disponível") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Versão ${release.versionName} (você tem ${updater.currentVersionName}). Seus jogos e ajustes continuam.")
                if (release.notes.isNotEmpty()) {
                    Text("O que muda", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                    NotesList(release.notes, Modifier.heightIn(max = 240.dp))
                }
                when (val s = state) {
                    is UpdateState.Downloading -> {
                        val p = s.progress
                        if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                        else LinearProgressIndicator({ p }, Modifier.fillMaxWidth().clip(CircleShape))
                        Text("Baixando...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    is UpdateState.Ready -> if (awaitingPermission != null) {
                        Text(
                            "Ative \"Permitir desta fonte\" e volte. A instalação continua sozinha.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    else -> {}
                }
            }
        },
        confirmButton = {
            when (val s = state) {
                is UpdateState.Ready -> Button(onClick = {
                    if (updater.needsInstallPermission()) {
                        awaitingPermission = s.file
                        updater.openInstallPermissionSettings(context)
                    } else {
                        updater.install(context, s.file)
                    }
                }) { Text("Instalar") }
                is UpdateState.Downloading -> {}
                else -> Button(onClick = { updater.download(release) }) {
                    Text(if (state is UpdateState.Failed) "Tentar de novo" else "Atualizar")
                }
            }
        },
        dismissButton = {
            if (!downloading) TextButton(onClick = { updater.dismiss() }) { Text("Agora não") }
        },
    )
}

/** Ajustes > Atualizações: current version and a manual check. */
@Composable
fun UpdateSection() {
    val updater = LocalUpdater.current
    val state by updater.state.collectAsState()
    Text("Versão instalada: ${updater.currentVersionName}", style = MaterialTheme.typography.bodyMedium)
    when (val s = state) {
        UpdateState.UpToDate -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
            Text("  Você está na versão mais recente.", color = MaterialTheme.colorScheme.secondary)
        }
        is UpdateState.Failed -> if (s.release == null) {
            Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
        UpdateState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
        else -> {}
    }
    Text(
        "O app confere sozinho ao abrir. Ao atualizar, o Android pede para confirmar a instalação.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading
    FilledTonalButton(
        onClick = { updater.check() },
        enabled = !busy,
        modifier = Modifier.padding(top = 12.dp),
    ) { Text(if (state is UpdateState.Checking) "Verificando..." else "Verificar agora") }
}
