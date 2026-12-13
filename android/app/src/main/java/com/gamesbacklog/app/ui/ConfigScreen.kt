package com.gamesbacklog.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar

@Composable
fun ConfigScreen(onOpenBacklog: () -> Unit) {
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
        if (state.success) {
            snackbar.showSnackbar("✅ Chaves validadas e salvas")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("⚙️ Configurar API IGDB", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Bs.Dark)
        Text(
            if (saved?.isComplete == true) "✅ API configurada. A busca e as recomendações estão ativas."
            else "Sem as chaves você ainda pode usar o backlog e o torneio. Busca e recomendações precisam da API.",
            color = Bs.Secondary, modifier = Modifier.padding(vertical = 8.dp),
        )
        Text("Como obter (grátis):", fontWeight = FontWeight.Bold)
        Text("1. Acesse o Twitch Developer Console e entre com sua conta.")
        Text("2. Registre um aplicativo (OAuth Redirect: http://localhost).")
        Text("3. Copie o Client ID e gere um Client Secret.")
        TextButton(onClick = { uri.openUri("https://dev.twitch.tv/console/apps") }) { Text("Abrir Twitch Developer Console ↗") }

        OutlinedTextField(
            value = clientId.orEmpty(), onValueChange = { clientId = it.trim() },
            label = { Text("Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = clientSecret.orEmpty(), onValueChange = { clientSecret = it.trim() },
            label = { Text("Client Secret") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton(onClick = { showSecret = !showSecret }) { Text(if (showSecret) "Ocultar" else "Mostrar") } },
        )
        state.error?.let { ErrorBox(it, Modifier.fillMaxWidth().padding(top = 12.dp)) }
        if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        Spacer(Modifier.height(16.dp))
        BsButton(
            if (state.saving) "Validando..." else "Validar e Salvar",
            Bs.Primary,
            { vm.save(clientId.orEmpty(), clientSecret.orEmpty()) },
            Modifier.fillMaxWidth(),
            enabled = !state.saving,
        )
        Text(
            "As chaves ficam salvas só neste aparelho e são usadas apenas para falar com a Twitch/IGDB.",
            fontSize = 12.sp, color = Bs.Secondary, modifier = Modifier.padding(top = 8.dp),
        )
        ImportSection(onOpenBacklog)
    }
}
