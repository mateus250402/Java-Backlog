package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.gamesbacklog.core.RETRO

/** Retro cards keep the standard layout; they only add a cassette look on top of it. */
@Composable
fun usesRetroLook(platform: String): Boolean = platform == RETRO && LocalCardTheme.current == null

/**
 * The card's bottom border. Same 6dp band for every platform; Retro splits it into the
 * three stripes of an old cassette label (grey band when unplayed, like every other card).
 */
@Composable
fun PlatformBorder(platform: String, colors: PlatformColors, colored: Boolean) {
    if (colored && usesRetroLook(platform)) {
        val stripes = if (LocalDarkTheme.current) {
            listOf(Color(0xFFF7C766), Color(0xFFF2A541), Color(0xFFE0664A))
        } else {
            listOf(Color(0xFFF2B33D), Color(0xFFD9822B), Color(0xFFC0442E))
        }
        Column(Modifier.fillMaxWidth()) {
            stripes.forEach { Box(Modifier.fillMaxWidth().height(2.dp).background(it)) }
        }
    } else {
        Box(Modifier.fillMaxWidth().height(6.dp).background(colors.border))
    }
}

/** Faint tape window with two reels on the right of the card's text area. */
fun Modifier.cassetteMotif(enabled: Boolean, color: Color, seed: Long): Modifier =
    if (!enabled) this else clipToBounds().drawBehind { drawCassette(color, seed) }

private fun DrawScope.drawCassette(color: Color, seed: Long) {
    val h = size.height
    val w = size.width
    val winH = h * 0.46f
    val winW = winH * 2.3f
    val left = w - winW - h * 0.12f
    val top = (h - winH) / 2f
    val line = Stroke(h * 0.035f)
    val faint = color.copy(alpha = 0.28f)
    drawRoundRect(faint, Offset(left, top), Size(winW, winH), CornerRadius(winH * 0.5f), style = line)
    val r = winH * 0.32f
    val spin = (seed % 60) * 6f
    listOf(left + winW * 0.27f, left + winW * 0.73f).forEach { cx ->
        val c = Offset(cx, top + winH / 2f)
        drawCircle(faint, r, c, style = line)
        drawCircle(color.copy(alpha = 0.18f), r * 0.35f, c)
        rotate(spin, c) {
            repeat(3) { k ->
                rotate(k * 120f, c) { drawLine(faint, c, Offset(c.x, c.y - r), h * 0.03f) }
            }
        }
    }
    // Tape running between the reels.
    drawLine(faint, Offset(left + winW * 0.27f, top + winH / 2f + r), Offset(left + winW * 0.73f, top + winH / 2f + r), h * 0.025f)
}
