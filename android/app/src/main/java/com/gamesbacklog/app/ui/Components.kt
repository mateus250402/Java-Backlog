@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.PLATFORMS

val SpacedRow = Arrangement.spacedBy(8.dp)

/** IGDB serves several sizes; lists use a lighter one (528x748) instead of 720p. */
fun coverUrl(url: String?, hiRes: Boolean): String? =
    if (hiRes || url == null) url else url.replace("/t_720p/", "/t_cover_big_2x/")

@Composable
fun Cover(
    url: String?,
    modifier: Modifier = Modifier,
    grayscale: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    hiRes: Boolean = false,
) {
    if (url.isNullOrBlank()) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.ImageNotSupported, "Sem capa", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        AsyncImage(
            model = coverUrl(url, hiRes),
            contentDescription = "Capa do jogo",
            contentScale = contentScale,
            modifier = modifier,
            colorFilter = if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        )
    }
}

fun Modifier.platinumTint(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithCache {
        val brush = Brush.linearGradient(Palette.PlatinumGradient, start = Offset.Zero, end = Offset(size.width, size.height))
        onDrawWithContent {
            drawContent()
            drawRect(brush, blendMode = BlendMode.SrcAtop)
        }
    }

@Composable
fun PlatinumBadge(modifier: Modifier = Modifier, size: Dp = 30.dp) {
    Box(
        modifier
            .size(size)
            .background(Color(0xB3141823), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.EmojiEvents,
            contentDescription = "Platinado",
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f).platinumTint(),
        )
    }
}

@Composable
fun Pill(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = foreground,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(background, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun MessageCard(
    message: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, null)
                Spacer(Modifier.size(12.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actions() }
        }
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = SpacedRow) { actions() }
    }
}

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Inside a collapsible group the group draws the frame and the title.
    if (LocalBareSection.current) {
        Column(modifier.fillMaxWidth()) { content() }
        return
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            title?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
            }
            content()
        }
    }
}

@Composable
fun <T> DropdownChip(
    selected: T,
    options: List<T>,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    chipLabel: (T) -> String = label,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        FilterChip(
            selected = active,
            onClick = { expanded = true },
            label = { Text(chipLabel(selected), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            modifier = if (modifier == Modifier) Modifier else Modifier.fillMaxWidth(),
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(FilterChipDefaults.IconSize)) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = { onSelect(option); expanded = false },
                    trailingIcon = if (option == selected) { { Icon(Icons.Rounded.Check, null) } } else null,
                )
            }
        }
    }
}

@Composable
fun ToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) { { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null,
    )
}

fun formatScore(score: Double): String =
    if (score % 1.0 == 0.0) score.toInt().toString() else String.format(java.util.Locale.ROOT, "%.1f", score).replace('.', ',')

@Composable
fun ScoreRing(score: Double, modifier: Modifier = Modifier, size: Dp = 96.dp, stroke: Dp = 8.dp) {
    val color by animateColorAsState(Palette.scoreColor(score), label = "scoreColor")
    val sweep by animateFloatAsState((score / 10.0).toFloat().coerceIn(0f, 1f), label = "scoreSweep")
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val arcSize = Size(this.size.width - s, this.size.height - s)
            val topLeft = Offset(s / 2, s / 2)
            drawArc(track, 135f, 270f, false, topLeft, arcSize, style = Stroke(s, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * sweep, false, topLeft, arcSize, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (score > 0) formatScore(score) else "–",
                fontSize = (size.value * 0.3f).sp,
                fontWeight = FontWeight.Bold,
                color = if (score > 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (size >= 80.dp) Text("de 10", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ScoreInput(score: Double, onChange: (Double) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ScoreRing(score)
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 1..10) {
                    val fill = ((score - (i - 1)).coerceIn(0.0, 1.0)).toFloat()
                    ScoreSegment(fill, Palette.scoreColor(score), Modifier.weight(1f)) {
                        onChange(
                            when {
                                score == i.toDouble() -> i - 0.5
                                score == i - 0.5 && i == 1 -> 0.0
                                else -> i.toDouble()
                            },
                        )
                    }
                }
            }
            Text(
                "Toque numa barra. Toque de novo para meio ponto.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { onChange((score - 0.5).coerceAtLeast(0.0)) }, enabled = score > 0) {
                    Icon(Icons.Rounded.Remove, "Diminuir meio ponto")
                }
                FilledTonalIconButton(onClick = { onChange((score + 0.5).coerceAtMost(10.0)) }, enabled = score < 10) {
                    Icon(Icons.Rounded.Add, "Aumentar meio ponto")
                }
                if (score > 0) TextButton(onClick = { onChange(0.0) }) { Text("Sem nota") }
            }
        }
    }
}

@Composable
private fun ScoreSegment(fill: Float, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(track)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache { onDrawBehind { drawRect(color, size = Size(size.width * fill, size.height)) } },
        )
    }
}

@Composable
fun PlatformPicker(selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = SpacedRow) {
        PLATFORMS.forEach { p ->
            val colors = platformColors(p, played = true, platinumed = false)
            FilterChip(
                selected = selected == p,
                onClick = { onSelect(p) },
                label = { Text(p) },
                leadingIcon = { Box(Modifier.size(10.dp).background(colors.border, CircleShape)) },
            )
        }
    }
}

enum class PlayStatus(val label: String) {
    WANT("Quero jogar"),
    PLAYING("Jogando"),
    PLAYED("Finalizado"),
    DROPPED("Abandonado"),
    PLATINUM("Platinado"),
}

fun Game.status(): PlayStatus = when {
    platinumed -> PlayStatus.PLATINUM
    dropped -> PlayStatus.DROPPED
    played -> PlayStatus.PLAYED
    playing -> PlayStatus.PLAYING
    else -> PlayStatus.WANT
}

fun Game.withStatus(status: PlayStatus): Game {
    val finished = finishedAt ?: java.time.LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    return when (status) {
        PlayStatus.WANT -> copy(wishlist = false, playing = false, played = false, platinumed = false, dropped = false, score = 0.0, scoreDetails = null, finishedAt = null)
        PlayStatus.PLAYING -> copy(wishlist = false, playing = true, played = false, platinumed = false, dropped = false, score = 0.0, scoreDetails = null, finishedAt = null)
        PlayStatus.PLAYED -> copy(wishlist = false, playing = false, played = true, platinumed = false, dropped = false, finishedAt = finished)
        PlayStatus.DROPPED -> copy(wishlist = false, playing = false, played = true, platinumed = false, dropped = true, finishedAt = finished)
        PlayStatus.PLATINUM -> copy(wishlist = false, playing = false, played = true, platinumed = true, dropped = false, finishedAt = finished)
    }
}

@Composable
fun StatusPicker(status: PlayStatus, onSelect: (PlayStatus) -> Unit) {
    FlowRow(horizontalArrangement = SpacedRow) {
        PlayStatus.entries.forEach { s ->
            FilterChip(
                selected = status == s,
                onClick = { onSelect(s) },
                label = { Text(s.label) },
                leadingIcon = if (status == s) { { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null,
            )
        }
    }
}

private val dateFormat = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun formatDate(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().format(dateFormat)

fun formatHours(hours: Double): String = formatScore(hours) + " h"

@Composable
fun ProgressFields(game: Game, onChange: (Game) -> Unit) {
    var pickingDate by remember { mutableStateOf(false) }
    var hoursText by remember(game.id) { mutableStateOf(game.hours?.let { formatScore(it) }.orEmpty()) }
    // Hours also change when a session is logged: show the new total unless it is what is being typed.
    androidx.compose.runtime.LaunchedEffect(game.hours) {
        if (hoursText.replace(',', '.').toDoubleOrNull() != game.hours) hoursText = game.hours?.let { formatScore(it) }.orEmpty()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (game.played) {
            androidx.compose.material3.OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Event, null, Modifier.size(18.dp))
                Text("  Terminei em: " + (game.finishedAt?.let(::formatDate) ?: "escolher data"))
            }
        }
        androidx.compose.material3.OutlinedTextField(
            value = hoursText,
            onValueChange = { v ->
                val clean = v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                hoursText = clean
                onChange(game.copy(hours = clean.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 99_999.0)))
            },
            label = { Text("Horas jogadas") },
            suffix = { Text("h") },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (pickingDate) {
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = game.finishedAt ?: System.currentTimeMillis(),
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickingDate = false
                    state.selectedDateMillis?.let { onChange(game.copy(finishedAt = it)) }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancelar") } },
        ) { androidx.compose.material3.DatePicker(state) }
    }
}

@Composable
fun GameEditor(game: Game, onChange: (Game) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard("Status") { StatusPicker(game.status()) { onChange(game.withStatus(it)) } }
        SectionCard("Plataforma") { PlatformPicker(game.platform) { onChange(game.copy(platform = it)) } }
        if (game.played || game.playing) {
            SectionCard("Progresso") { ProgressFields(game, onChange) }
        }
        if (game.played) {
            SectionCard("Sua nota") { ScoreSection(game, onChange) }
        }
    }
}

@Composable
fun StatusCard(game: Game, onChange: (Game) -> Unit) =
    SectionCard("Status") { StatusPicker(game.status()) { onChange(game.withStatus(it)) } }

@Composable
fun PlatformCard(game: Game, onChange: (Game) -> Unit) =
    SectionCard("Plataforma") { PlatformPicker(game.platform) { onChange(game.copy(platform = it)) } }

@Composable
fun ScoreCard(game: Game, onChange: (Game) -> Unit) =
    SectionCard("Sua nota") { ScoreSection(game, onChange) }
