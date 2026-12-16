package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gamesbacklog.core.Game

/**
 * Rows of the "Jogando agora" block: one game fills the width; with an even count every
 * row has two squares; with an odd count the first game is wide and the rest go in pairs.
 */
internal fun playingRows(count: Int): List<List<Int>> {
    if (count <= 0) return emptyList()
    val rows = mutableListOf<List<Int>>()
    var start = 0
    if (count % 2 == 1) {
        rows += listOf(0)
        start = 1
    }
    for (i in start until count step 2) rows += listOf(i, i + 1)
    return rows
}

/** Moves [from] to the position of [to], shifting the games in between. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from == to || from !in indices || to !in indices) this
    else toMutableList().apply { add(to, removeAt(from)) }

/**
 * The "Jogando agora" block. Hold a card and drag it onto another to change the order;
 * the new order goes to [onReorder].
 */
@Composable
fun NowPlayingSection(games: List<Game>, onOpen: (Long) -> Unit, onReorder: (List<Long>) -> Unit) {
    val ids = games.map { it.id }
    var order by remember { mutableStateOf(ids) }
    LaunchedEffect(ids) { order = ids }
    val byId = games.associateBy { it.id }
    val shown = order.mapNotNull { byId[it] }.let { if (it.size == games.size) it else games }

    val bounds = remember { mutableStateMapOf<Long, Rect>() }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var dragStart by remember { mutableStateOf(Rect.Zero) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var target by remember { mutableStateOf<Long?>(null) }
    var lastDragEnd by remember { mutableStateOf(0L) }
    val haptics = LocalHapticFeedback.current

    fun commit(newOrder: List<Long>) {
        order = newOrder
        onReorder(newOrder)
    }

    @Composable
    fun Tile(game: Game, index: Int, square: Boolean, modifier: Modifier) {
        val isDragged = dragging == game.id
        val isTarget = target == game.id
        val currentIds = shown.map { it.id }
        Box(
            modifier
                .onGloballyPositioned { bounds[game.id] = it.boundsInRoot() }
                .zIndex(if (isDragged) 1f else 0f)
                .graphicsLayer {
                    if (isDragged) {
                        translationX = offset.x
                        translationY = offset.y
                        scaleX = 1.04f
                        scaleY = 1.04f
                        shadowElevation = 16.dp.toPx()
                    } else if (isTarget) {
                        scaleX = 0.94f
                        scaleY = 0.94f
                        alpha = 0.7f
                    }
                }
                .semantics {
                    customActions = buildList {
                        if (index > 0) add(CustomAccessibilityAction("Mover para antes") { commit(currentIds.moved(index, index - 1)); true })
                        if (index < currentIds.lastIndex) add(CustomAccessibilityAction("Mover para depois") { commit(currentIds.moved(index, index + 1)); true })
                    }
                }
                .pointerInput(game.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            dragging = game.id
                            dragStart = bounds[game.id] ?: Rect.Zero
                            offset = Offset.Zero
                            target = null
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            offset += amount
                            val center = dragStart.center + offset
                            val over = bounds.entries.firstOrNull { (id, r) -> id != game.id && r.contains(center) }?.key
                            if (over != target && over != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            target = over
                        },
                        onDragEnd = {
                            val current = order.filter { it in byId }
                            val to = target?.let(current::indexOf) ?: -1
                            val from = current.indexOf(game.id)
                            if (to >= 0 && from >= 0) commit(current.moved(from, to))
                            dragging = null
                            target = null
                            offset = Offset.Zero
                            lastDragEnd = System.currentTimeMillis()
                        },
                        onDragCancel = {
                            dragging = null
                            target = null
                            offset = Offset.Zero
                            lastDragEnd = System.currentTimeMillis()
                        },
                    )
                },
        ) {
            val open = {
                // A long press that ends without moving must not also open the game.
                if (dragging == null && System.currentTimeMillis() - lastDragEnd > 400) onOpen(game.id)
            }
            if (square) PlayingSquare(game, open) else PlayingWide(game, open)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        playingRows(shown.size).forEach { row ->
            val rowHasDragged = row.any { shown[it].id == dragging }
            if (row.size == 1) {
                Tile(shown[row[0]], row[0], square = false, Modifier.fillMaxWidth().zIndex(if (rowHasDragged) 1f else 0f))
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().zIndex(if (rowHasDragged) 1f else 0f),
                ) {
                    row.forEach { i -> Tile(shown[i], i, square = true, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PlayingWide(game: Game, onClick: () -> Unit) {
    val colors = platformColors(game.platform, played = true, platinumed = false)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(game.coverUrl, Modifier.width(84.dp).aspectRatio(3f / 4f))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Pill("▶ Jogando agora", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
                Text(
                    game.title, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    fontFamily = MaterialTheme.typography.titleMedium.fontFamily, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    game.platform + (game.hours?.let { " · " + formatHours(it) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TrophyLine(game.id, Modifier.padding(top = 6.dp))
            }
        }
        PlatformBorder(game.platform, colors, colored = true)
    }
}

@Composable
private fun PlayingSquare(game: Game, onClick: () -> Unit) {
    val colors = platformColors(game.platform, played = true, platinumed = false)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir ${game.title}", onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Cover(game.coverUrl, Modifier.fillMaxSize(), hiRes = true)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)),
                ),
            )
            Pill("▶ Jogando", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.padding(8.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    game.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp,
                    fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White,
                )
                Text(
                    game.platform + (game.hours?.let { " · " + formatHours(it) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 1,
                )
            }
        }
        PlatformBorder(game.platform, colors, colored = true)
    }
}
