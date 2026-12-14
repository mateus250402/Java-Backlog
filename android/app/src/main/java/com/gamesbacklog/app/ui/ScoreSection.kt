@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamesbacklog.core.DetailedScore
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.Performance

/**
 * In the game details: shows only the final score, with the editor (direct or detailed)
 * one tap away. Opens straight in the editor while the game has no score yet.
 */
@Composable
fun ScoreSummary(game: Game, onChange: (Game) -> Unit) {
    val rated = game.score > 0.0 || game.scoreDetails != null
    var editing by rememberSaveable(game.id) { mutableStateOf(!rated) }
    if (editing) {
        ScoreSection(game, onChange)
        if (rated) {
            androidx.compose.material3.TextButton(onClick = { editing = false }, modifier = Modifier.fillMaxWidth()) { Text("Recolher") }
        }
        return
    }
    val details = DetailedScore.parse(game.scoreDetails)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Ver e editar nota") { editing = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScoreRing(game.score, size = 72.dp, stroke = 6.dp)
        Column(Modifier.weight(1f)) {
            Text(
                if (details != null) "Nota detalhada" else "Nota direta",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (details != null && details.performance.penalty > 0) {
                Text(
                    "Inclui −${formatScore(details.performance.penalty)} de desempenho",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                if (details != null) "Toque para ver os critérios ou editar" else "Toque para editar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun ScoreSection(game: Game, onChange: (Game) -> Unit) {
    var detailed by rememberSaveable { mutableStateOf(game.scoreDetails != null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !detailed,
                onClick = { detailed = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
            ) { Text("Nota direta") }
            SegmentedButton(
                selected = detailed,
                onClick = { detailed = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
            ) { Text("Nota detalhada") }
        }
        if (detailed) {
            DetailedScoreForm(game, onChange)
        } else {
            ScoreInput(game.score) { onChange(game.copy(score = it, scoreDetails = null)) }
        }
    }
}

@Composable
private fun DetailedScoreForm(game: Game, onChange: (Game) -> Unit) {
    val details = DetailedScore.parse(game.scoreDetails) ?: DetailedScore()
    fun update(next: DetailedScore) = onChange(game.copy(score = next.final ?: 0.0, scoreDetails = next.serialize()))

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ScoreRing(details.final ?: 0.0)
        Column(Modifier.weight(1f)) {
            val average = details.average
            Text(
                if (average == null) "Responda as perguntas abaixo." else "Média ${formatScore(DetailedScore.roundHalf(average))}" +
                    if (details.performance.penalty > 0) "  −${formatScore(details.performance.penalty)} desempenho" else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "${details.answers.size} de ${DetailedScore.CRITERIA.size} respondidas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    DetailedScore.CRITERIA.forEach { criterion ->
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val answered = criterion.id in details.answers
        val value = details.answers[criterion.id]
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${criterion.emoji} ${criterion.label}  ·  ${criterion.weight}%", fontWeight = FontWeight.SemiBold)
                    Text(criterion.question, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    when {
                        !answered -> "–"
                        value == null -> "N/A"
                        else -> formatScore(value)
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = value?.let { Palette.scoreColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                val current = value ?: 0.0
                for (i in 1..10) {
                    val fill = ((current - (i - 1)).coerceIn(0.0, 1.0)).toFloat()
                    MiniSegment(fill, Palette.scoreColor(current), Modifier.weight(1f)) {
                        val next = if (current == i.toDouble()) i - 0.5 else i.toDouble()
                        update(details.answer(criterion.id, next))
                    }
                }
                FilterChip(
                    selected = answered && value == null,
                    onClick = { update(details.answer(criterion.id, null)) },
                    label = { Text("N/A", fontSize = 12.sp) },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    Text("⚙️ Desempenho técnico", fontWeight = FontWeight.SemiBold)
    Text(
        "Não soma pontos: só desconta se houver problemas.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = SpacedRow) {
        Performance.entries.forEach { p ->
            FilterChip(
                selected = details.performance == p,
                onClick = { update(details.copy(performance = p)) },
                label = { Text("${p.emoji} ${p.label}" + if (p.penalty > 0) " (−${formatScore(p.penalty)})" else "") },
            )
        }
    }
}

@Composable
private fun MiniSegment(fill: Float, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier
            .height(28.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(track)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize().drawWithCache { onDrawBehind { drawRect(color, size = Size(size.width * fill, size.height)) } })
    }
}
