package com.gamesbacklog.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.data.AutoBackup
import com.gamesbacklog.app.data.AutoBackupConfig
import com.gamesbacklog.app.data.BackupTarget
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val intervals = listOf(1 to "Diário", 7 to "Semanal", 30 to "Mensal")
private val keeps = listOf(5, 10, 30)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoBackupSection() {
    val context = LocalContext.current.applicationContext
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val config by remember { AutoBackup.config(context) }.collectAsState(initial = AutoBackupConfig())

    fun choose(target: BackupTarget, uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            runCatching { AutoBackup.setTarget(context, target, uri) }
                .onSuccess { snackbar.showSnackbar("Backup automático ligado. Fazendo o primeiro agora.") }
                .onFailure { snackbar.showSnackbar("Esse local não permite acesso permanente. Tente outro.") }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { choose(BackupTarget.FOLDER, it) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { choose(BackupTarget.FILE, it) }

    HorizontalDivider(Modifier.padding(vertical = 16.dp))
    Text("Backup automático", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

    if (config.target == BackupTarget.NONE) {
        Text(
            "Salva o backup sozinho, sem precisar abrir o app. Escolha uma pasta (guarda vários arquivos) ou um arquivo único no Google Drive (o Drive não deixa escolher pasta, mas guarda as versões antigas).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Folder, null)
                Text("  Pasta")
            }
            OutlinedButton(onClick = { filePicker.launch("games-backlog-auto.json") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Description, null)
                Text("  Arquivo (Drive)")
            }
        }
        return
    }

    Column(Modifier.padding(top = 4.dp)) {
        val kind = if (config.target == BackupTarget.FOLDER) "Pasta" else "Arquivo"
        Text("$kind: ${config.label.ifBlank { "escolhido" }}", style = MaterialTheme.typography.bodyMedium)
        Text(
            lastBackupText(config),
            style = MaterialTheme.typography.bodySmall,
            color = if (config.lastError.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
        )

        Text("Frequência", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)) {
            intervals.forEachIndexed { index, (days, label) ->
                SegmentedButton(
                    selected = config.intervalDays == days,
                    onClick = { scope.launch { AutoBackup.setInterval(context, days) } },
                    shape = SegmentedButtonDefaults.itemShape(index, intervals.size),
                ) { Text(label) }
            }
        }

        if (config.target == BackupTarget.FOLDER) {
            Text("Manter os últimos", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)) {
                keeps.forEachIndexed { index, n ->
                    SegmentedButton(
                        selected = config.keep == n,
                        onClick = { scope.launch { AutoBackup.setKeep(context, n) } },
                        shape = SegmentedButtonDefaults.itemShape(index, keeps.size),
                    ) { Text("$n") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = {
                AutoBackup.runNow(context)
                scope.launch { snackbar.showSnackbar("Backup em andamento") }
            }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Backup, null)
                Text("  Fazer agora")
            }
            OutlinedButton(onClick = {
                if (config.target == BackupTarget.FOLDER) folderPicker.launch(null) else filePicker.launch("games-backlog-auto.json")
            }, modifier = Modifier.weight(1f)) {
                Text("Trocar local")
            }
        }
        TextButton(onClick = { scope.launch { AutoBackup.disable(context) } }, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Rounded.Close, null)
            Text("  Desligar backup automático")
        }
    }
}

private fun lastBackupText(config: AutoBackupConfig): String {
    if (config.lastError.isNotBlank()) return "Último backup falhou: ${config.lastError}"
    if (config.lastAt == 0L) return "Nenhum backup feito ainda."
    val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(config.lastAt))
    return "Último backup: $date (${config.lastCount} jogo(s))"
}
