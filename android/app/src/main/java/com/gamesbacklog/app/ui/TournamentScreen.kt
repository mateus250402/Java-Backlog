package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.TournamentState

@Composable
fun TournamentScreen(onBacklog: () -> Unit, onAdd: () -> Unit) {
    val repo = LocalRepository.current
    val vm: TournamentViewModel = viewModel { TournamentViewModel(repo) }
    val candidates by vm.candidates.collectAsState()
    val selected by vm.selected.collectAsState()
    val state by vm.state.collectAsState()

    BackHandler(enabled = state != null) { vm.reset() }

    when (val s = state) {
        null -> Selection(candidates, selected, vm::toggle, vm::selectAll, vm::start, onAdd)
        is TournamentState.Battle -> Battle(s, vm::vote, vm::reset)
        is TournamentState.Winner -> Winner(s.game, onBacklog, vm::reset)
    }
}

@Composable
private fun Selection(
    candidates: List<Game>?,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onStart: () -> Unit,
    onAdd: () -> Unit,
) {
    if (candidates == null) return Loading()
    if (candidates.size < 2) {
        EmptyState(
            "Você precisa de pelo menos 2 jogos não jogados para um torneio.",
            "Adicione jogos marcados como \"Quero jogar\".",
            "Adicionar Jogo", onAdd,
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("🏆 O que jogar?", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Bs.Dark)
                Text("Escolha os candidatos. Eles se enfrentam em duelos até sobrar um.", color = Bs.Secondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${selected.size} de ${candidates.size} selecionados", color = Bs.Secondary, modifier = Modifier.weight(1f))
                    val allSelected = selected.size == candidates.size
                    TextButton(onClick = { onSelectAll(!allSelected) }) { Text(if (allSelected) "Limpar" else "Selecionar todos") }
                }
            }
            items(candidates, key = { it.id }) { game ->
                val checked = game.id in selected
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = if (checked) Color(0xFFE7F1FF) else Color.White),
                    border = BorderStroke(if (checked) 2.dp else 1.dp, if (checked) Bs.Primary else Bs.Border),
                    modifier = Modifier.fillMaxWidth().clickable { onToggle(game.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Cover(game.coverUrl, Modifier.size(56.dp, 72.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(game.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.platform, fontSize = 12.sp, color = Bs.Secondary)
                        }
                        Checkbox(checked = checked, onCheckedChange = { onToggle(game.id) })
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color.White).padding(12.dp)) {
            BsButton(
                if (selected.size < 2) "Selecione pelo menos 2 jogos" else "Começar torneio (${selected.size})",
                Bs.Warning, onStart, Modifier.fillMaxWidth(), contentColor = Bs.Dark, bold = true, enabled = selected.size >= 2,
            )
        }
    }
}

@Composable
private fun Battle(battle: TournamentState.Battle, onVote: (Game) -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Qual você prefere jogar?", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Bs.Dark)
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { battle.progress },
            color = Bs.Warning,
            trackColor = Color(0xFFE9ECEF),
            modifier = Modifier.fillMaxWidth().height(10.dp),
        )
        Text(
            "Duelo ${battle.total - battle.remaining.size - 1} de ${battle.total - 1}",
            color = Bs.Secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BattleCard(battle.left, Modifier.weight(1f)) { onVote(battle.left) }
            Box(
                Modifier.size(44.dp).background(Bs.Primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("VS", color = Color.White, fontWeight = FontWeight.Bold) }
            BattleCard(battle.right, Modifier.weight(1f)) { onVote(battle.right) }
        }
        Text("Toque no jogo que você prefere.", color = Bs.Secondary, modifier = Modifier.padding(top = 12.dp))
        TextButton(onClick = onCancel) { Text("Cancelar torneio", color = Bs.Secondary) }
    }
}

@Composable
private fun BattleCard(game: Game, modifier: Modifier, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier.clickable(onClickLabel = "Escolher ${game.title}", onClick = onClick),
    ) {
        Cover(game.coverUrl, Modifier.fillMaxWidth().height(220.dp))
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(game.title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Pill(game.platform, Bs.Primary, Color.White)
        }
    }
}

@Composable
private fun Winner(game: Game, onBacklog: () -> Unit, onNew: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🎉 Temos um vencedor!", fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Card(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(4.dp, Bs.Warning),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth(0.8f),
        ) {
            Cover(game.coverUrl, Modifier.fillMaxWidth().height(320.dp))
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(game.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("Você deve começar a jogar este hoje!", textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = SpacedRow) {
            BsOutlineButton("Voltar ao Backlog", Bs.Primary, onBacklog)
            BsButton("Novo Torneio", Bs.Primary, onNew)
        }
    }
}
