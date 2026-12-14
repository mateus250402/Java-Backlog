package com.gamesbacklog.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.gamesbacklog.app.data.SummaryTranslator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.core.GameResult

fun formatReleaseDate(epochSeconds: Long): String =
    java.time.Instant.ofEpochSecond(epochSeconds).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

/** IGDB ratings come 0–100; shown 0–10 like the user's own scores. */
fun formatRating(rating: Double): String = formatScore(Math.round(rating) / 10.0)

/** Compact one-line ratings with a fixed height, so cards stay aligned with or without scores. */
@Composable
fun RatingPills(info: GameResult, modifier: Modifier = Modifier) {
    Row(modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        info.criticRating?.let { RatingItem(Icons.Rounded.Newspaper, "Crítica", it) }
        info.userRating?.let { RatingItem(Icons.Rounded.Groups, "Jogadores", it) }
    }
}

@Composable
private fun RatingItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, rating: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            " " + formatRating(rating),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Palette.scoreColor(rating / 10),
            maxLines = 1,
        )
    }
}

@Composable
fun GameInfoCard(info: GameResult) {
    SectionCard("Sobre o jogo") {
        RatingsRow(info)
        AboutContent(info)
    }
}

/** Release date and critic/player scores. */
@Composable
fun GameRatingsCard(info: GameResult, extra: @Composable () -> Unit = {}) {
    SectionCard("Notas") {
        RatingsRow(info)
        extra()
    }
}

/** Genres and summary, plus optional actions (review, trailer). */
@Composable
fun GameAboutCard(info: GameResult?, actions: @Composable () -> Unit = {}) {
    SectionCard("Sobre o jogo") {
        info?.let { AboutContent(it, padTop = false) }
        actions()
    }
}

@Composable
private fun RatingsRow(info: GameResult) {
    Row(Modifier.fillMaxWidth()) {
        InfoValue("Lançamento", info.releaseDate?.let(::formatReleaseDate) ?: "–", Modifier.weight(1.2f))
        InfoValue(
            "Crítica",
            info.criticRating?.let(::formatRating) ?: "–",
            Modifier.weight(1f),
            info.criticCount?.let { "$it análises" },
            info.criticRating,
        )
        InfoValue(
            "Jogadores",
            info.userRating?.let(::formatRating) ?: "–",
            Modifier.weight(1f),
            info.userCount?.let { "$it votos" },
            info.userRating,
        )
    }
}

@Composable
private fun AboutContent(info: GameResult, padTop: Boolean = true) {
    var expanded by remember(info.name) { mutableStateOf(false) }
    if (info.genres.isNotEmpty()) {
        Text(
            (info.genres + info.themes).take(5).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = if (padTop) 10.dp else 0.dp),
        )
    }
    info.summary?.takeIf { it.isNotBlank() }?.let { summary -> SummaryText(summary, expanded) { expanded = !expanded } }
}

/** Summary in the original English; "Traduzir" translates it on the device (ML Kit), toggling back to the original. */
@Composable
private fun SummaryText(original: String, expanded: Boolean, onToggleExpand: () -> Unit) {
    var translated by remember(original) { mutableStateOf<String?>(null) }
    var showTranslation by remember(original) { mutableStateOf(false) }
    var loading by remember(original) { mutableStateOf(false) }
    var failed by remember(original) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val text = if (showTranslation) translated ?: original else original
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp).animateContentSize(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (text.length > 180) {
            TextButton(onClick = onToggleExpand) { Text(if (expanded) "Mostrar menos" else "Ler mais") }
        }
        Spacer(Modifier.weight(1f))
        if (loading) {
            Text(
                if (SummaryTranslator.isModelReady) "Traduzindo..." else "Baixando tradutor...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            TextButton(onClick = {
                if (showTranslation) {
                    showTranslation = false
                } else if (translated != null) {
                    showTranslation = true
                } else {
                    loading = true
                    failed = false
                    scope.launch {
                        translated = SummaryTranslator.translate(original)
                        failed = translated == null
                        showTranslation = translated != null
                        loading = false
                    }
                }
            }) {
                Icon(Icons.Rounded.Translate, null, Modifier.size(16.dp))
                Text(
                    when {
                        showTranslation -> "  Ver original"
                        failed -> "  Tentar traduzir"
                        else -> "  Traduzir"
                    },
                )
            }
        }
    }
}

@Composable
private fun InfoValue(label: String, value: String, modifier: Modifier, caption: String? = null, rating: Double? = null) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = rating?.let { Palette.scoreColor(it / 10) } ?: MaterialTheme.colorScheme.onSurface,
        )
        caption?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun PriceButton(title: String, platform: String, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    FilledTonalButton(
        onClick = { uri.openUri("https://www.google.com/search?tbm=shop&q=" + android.net.Uri.encode("$title $platform jogo")) },
        modifier = modifier,
    ) {
        Icon(Icons.Rounded.Sell, null, Modifier.size(18.dp))
        Text("  Consultar preço")
    }
}

fun youtubeReviewUrl(title: String): String =
    "https://www.youtube.com/results?search_query=" + android.net.Uri.encode("$title game review")

@Composable
fun ReviewButton(title: String, modifier: Modifier = Modifier, trailer: Boolean = false) {
    val uri = LocalUriHandler.current
    val url = if (trailer) {
        "https://www.youtube.com/results?search_query=" + android.net.Uri.encode("$title trailer")
    } else {
        youtubeReviewUrl(title)
    }
    FilledTonalButton(onClick = { uri.openUri(url) }, modifier = modifier) {
        Icon(Icons.Rounded.PlayCircleOutline, null, Modifier.size(18.dp))
        Text(if (trailer) "  Trailer" else "  Review")
    }
}
