package com.gamesbacklog.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.data.CrashLog
import kotlinx.coroutines.launch

@Composable
fun BackupSection(onCompare: () -> Unit) {
    val repo = LocalRepository.current
    val context = LocalContext.current.applicationContext
    val vm: BackupViewModel = viewModel { BackupViewModel(repo, context) }
    val state by vm.state.collectAsState()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restore(uri)
    }

    Text(
        "Salve tudo num arquivo .json (jogos, notas e ignorados) para guardar no Drive ou passar para outro celular. Restaurar só adiciona o que falta.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 12.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = { exporter.launch("games-backlog-${java.time.LocalDate.now()}.json") },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Rounded.Save, null)
            Text("  Exportar")
        }
        OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.Restore, null)
            Text("  Restaurar")
        }
    }
    when (val s = state) {
        FileOpState.Idle -> Unit
        FileOpState.Working -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape))
        is FileOpState.Done -> Text(s.message, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        is FileOpState.Error -> MessageCard(s.message, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
    TextButton(onClick = onCompare, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Rounded.CompareArrows, null)
        Text("  Comparar com o backlog de um amigo")
    }
    AutoBackupSection()
}

@Composable
fun CrashSection() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var log by remember { mutableStateOf(CrashLog.read(context)) }

    val current = log
    if (current == null) {
        Text("Nenhum erro registrado. Se o app fechar sozinho, o detalhe aparece aqui.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Text("O app fechou com um erro. Copie e me mande para eu corrigir.", style = MaterialTheme.typography.bodyMedium)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()).padding(10.dp)) {
            Text(current, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = {
            clipboard.setText(AnnotatedString(current))
            scope.launch { snackbar.showSnackbar("Erro copiado") }
        }) {
            Icon(Icons.Rounded.ContentCopy, null)
            Text("  Copiar")
        }
        TextButton(onClick = { CrashLog.clear(context); log = null }) {
            Icon(Icons.Rounded.DeleteOutline, null)
            Text("  Apagar")
        }
    }
}
