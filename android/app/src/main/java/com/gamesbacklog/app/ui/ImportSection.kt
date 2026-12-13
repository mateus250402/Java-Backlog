package com.gamesbacklog.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Text("📥 Importar do PC", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Bs.Dark, modifier = Modifier.padding(top = 24.dp))
    Text(
        "Traga os jogos da versão de computador. Copie o arquivo backlog.db (fica na pasta .games-backlog do seu usuário no PC) " +
            "para o celular e selecione aqui. Jogos que já estão no app não são duplicados.",
        color = Bs.Secondary, modifier = Modifier.padding(vertical = 8.dp),
    )

    when (val s = state) {
        ImportUiState.Idle -> BsButton("Escolher arquivo backlog.db", Bs.Success, { picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
        ImportUiState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is ImportUiState.ChooseUser -> Column {
            Text("De qual conta você quer importar?", fontWeight = FontWeight.Bold)
            s.users.forEach { user ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Bs.Border),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { vm.choose(user.id) },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(user.email, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${user.gameCount} jogos", color = Bs.Secondary)
                    }
                }
            }
            TextButton(onClick = vm::reset) { Text("Cancelar", color = Bs.Secondary) }
        }
        is ImportUiState.Done -> Column {
            Text(
                "✅ ${s.added} jogo(s) importado(s)" + if (s.duplicates > 0) ", ${s.duplicates} já estavam no app." else ".",
                color = Bs.Success, fontWeight = FontWeight.Bold,
            )
            Row {
                TextButton(onClick = onOpenBacklog) { Text("Ver backlog") }
                TextButton(onClick = vm::reset) { Text("Importar outro arquivo") }
            }
        }
        is ImportUiState.Error -> Column {
            ErrorBox(s.message, Modifier.fillMaxWidth())
            TextButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Escolher outro arquivo") }
        }
    }
}
