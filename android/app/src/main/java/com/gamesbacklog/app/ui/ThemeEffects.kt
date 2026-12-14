package com.gamesbacklog.app.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Paints a small original motif of the theme's game behind a card's text area. */
fun Modifier.themeMotif(theme: SpecialTheme?, seed: Long): Modifier =
    if (theme == null) this else clipToBounds().drawBehind { drawMotif(theme, seed) }

private fun DrawScope.drawMotif(t: SpecialTheme, seed: Long) {
    val rnd = Random(seed)
    val w = size.width
    val h = size.height
    val u = h / 10f
    when (t) {
        // A jagged green rift with a soft glow.
        SpecialTheme.GOTY_2014 -> {
            val path = Path().apply {
                moveTo(w * 0.62f, 0f)
                var y = 0f
                var x = w * 0.62f
                while (y < h) {
                    y += u * (1.2f + rnd.nextFloat())
                    x += (rnd.nextFloat() - 0.5f) * u * 2.4f
                    lineTo(x, y)
                }
            }
            drawPath(path, t.primary.copy(alpha = 0.18f), style = Stroke(u * 1.6f, cap = StrokeCap.Round))
            drawPath(path, t.primary.copy(alpha = 0.6f), style = Stroke(u * 0.3f, cap = StrokeCap.Round))
        }
        // Three claw slashes.
        SpecialTheme.GOTY_2015 -> repeat(3) { i ->
            val x = w * 0.68f + i * u * 1.4f
            drawLine(t.secondary.copy(alpha = 0.45f), Offset(x, h * 0.15f), Offset(x + u * 2.2f, h * 0.85f), u * 0.45f, StrokeCap.Round)
        }
        // Diagonal hero stripes.
        SpecialTheme.GOTY_2016 -> repeat(4) { i ->
            val x = w * 0.6f + i * u * 1.6f
            drawLine(t.primary.copy(alpha = 0.35f - i * 0.05f), Offset(x, h), Offset(x + h * 0.6f, 0f), u * 0.7f)
        }
        // Glowing ancient-tech circuit lines.
        SpecialTheme.GOTY_2017 -> {
            val c = t.secondary.copy(alpha = 0.45f)
            val path = Path().apply {
                moveTo(w, h * 0.3f); lineTo(w * 0.78f, h * 0.3f); lineTo(w * 0.7f, h * 0.55f); lineTo(w * 0.55f, h * 0.55f)
                moveTo(w, h * 0.75f); lineTo(w * 0.85f, h * 0.75f); lineTo(w * 0.8f, h * 0.9f)
            }
            drawPath(path, c, style = Stroke(u * 0.25f, cap = StrokeCap.Round))
            drawCircle(c, u * 0.5f, Offset(w * 0.55f, h * 0.55f))
            drawCircle(c, u * 0.4f, Offset(w * 0.8f, h * 0.9f))
            drawCircle(t.primary.copy(alpha = 0.12f), u * 4f, Offset(w * 0.9f, h * 0.1f))
        }
        // Angular rune strokes with frost.
        SpecialTheme.GOTY_2018 -> {
            val c = t.tertiary.copy(alpha = 0.45f)
            val base = w * 0.66f
            repeat(3) { i ->
                val x = base + i * u * 2.2f
                drawLine(c, Offset(x, h * 0.2f), Offset(x, h * 0.8f), u * 0.25f, StrokeCap.Round)
                drawLine(c, Offset(x, h * (0.3f + 0.15f * i)), Offset(x + u, h * (0.45f + 0.15f * i)), u * 0.25f, StrokeCap.Round)
            }
            repeat(10) { drawCircle(t.primary.copy(alpha = 0.35f), u * (0.12f + rnd.nextFloat() * 0.12f), Offset(w * (0.5f + rnd.nextFloat() * 0.5f), h * rnd.nextFloat())) }
        }
        // One tapered sumi-e brush stroke.
        SpecialTheme.GOTY_2019 -> repeat(14) { i ->
            val p = i / 13f
            drawCircle(
                t.primary.copy(alpha = 0.35f * (1 - p * 0.6f)),
                u * (1.4f - p * 1.1f),
                Offset(w * (0.55f + 0.42f * p), h * (0.75f - 0.5f * p + 0.08f * sin(p * 6f))),
            )
        }
        // A vine with leaves.
        SpecialTheme.GOTY_2020 -> {
            val c = t.primary.copy(alpha = 0.45f)
            val path = Path().apply { moveTo(w * 0.55f, h); cubicTo(w * 0.7f, h * 0.6f, w * 0.85f, h * 0.9f, w, h * 0.2f) }
            drawPath(path, c, style = Stroke(u * 0.25f))
            listOf(0.62f to 0.78f, 0.74f to 0.7f, 0.86f to 0.62f, 0.95f to 0.38f).forEachIndexed { i, (fx, fy) ->
                rotate(if (i % 2 == 0) -35f else 35f, Offset(w * fx, h * fy)) {
                    drawOval(c, Offset(w * fx - u * 0.5f, h * fy - u * 1.1f), Size(u, u * 2.2f))
                }
            }
        }
        // Little hearts.
        SpecialTheme.GOTY_2021 -> repeat(4) {
            val cx = w * (0.6f + rnd.nextFloat() * 0.35f)
            val cy = h * (0.2f + rnd.nextFloat() * 0.6f)
            val r = u * (0.5f + rnd.nextFloat() * 0.5f)
            val c = (if (it % 2 == 0) t.primary else t.secondary).copy(alpha = 0.4f)
            drawCircle(c, r, Offset(cx - r * 0.7f, cy))
            drawCircle(c, r, Offset(cx + r * 0.7f, cy))
            drawPath(Path().apply { moveTo(cx - r * 1.6f, cy + r * 0.3f); lineTo(cx + r * 1.6f, cy + r * 0.3f); lineTo(cx, cy + r * 2f); close() }, c)
        }
        // Golden arcs radiating like grace.
        SpecialTheme.GOTY_2022 -> {
            val center = Offset(w * 0.95f, h * 0.5f)
            repeat(3) { i ->
                val r = u * (2.5f + i * 2f)
                drawArc(
                    t.primary.copy(alpha = 0.45f - i * 0.1f), 120f, 120f, false,
                    Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(u * 0.22f),
                )
            }
            drawCircle(Brush.radialGradient(listOf(t.primary.copy(alpha = 0.35f), Color.Transparent), center, u * 4f), u * 4f, center)
        }
        // A d20 outline.
        SpecialTheme.GOTY_2023 -> {
            val c = t.secondary.copy(alpha = 0.5f)
            val cx = w * 0.84f
            val cy = h * 0.5f
            val r = h * 0.36f
            val hex = Path().apply {
                for (k in 0..5) {
                    val a = Math.toRadians(60.0 * k - 90).toFloat()
                    val p = Offset(cx + r * cos(a), cy + r * sin(a))
                    if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(hex, c, style = Stroke(u * 0.22f))
            val tri = Path().apply {
                moveTo(cx, cy - r * 0.55f); lineTo(cx + r * 0.5f, cy + r * 0.3f); lineTo(cx - r * 0.5f, cy + r * 0.3f); close()
            }
            drawPath(tri, c, style = Stroke(u * 0.22f))
        }
        // Twinkling stars.
        SpecialTheme.GOTY_2024 -> repeat(6) {
            val cx = w * (0.5f + rnd.nextFloat() * 0.48f)
            val cy = h * (0.1f + rnd.nextFloat() * 0.8f)
            val r = u * (0.35f + rnd.nextFloat() * 0.5f)
            val c = (if (it % 3 == 0) t.tertiary else t.primary).copy(alpha = 0.5f)
            drawLine(c, Offset(cx - r, cy), Offset(cx + r, cy), r * 0.3f, StrokeCap.Round)
            drawLine(c, Offset(cx, cy - r), Offset(cx, cy + r), r * 0.3f, StrokeCap.Round)
        }
        // Falling petals.
        SpecialTheme.GOTY_2025 -> repeat(6) {
            val cx = w * (0.5f + rnd.nextFloat() * 0.48f)
            val cy = h * (0.1f + rnd.nextFloat() * 0.8f)
            rotate(rnd.nextFloat() * 360f, Offset(cx, cy)) {
                drawOval(t.secondary.copy(alpha = 0.5f), Offset(cx - u * 0.4f, cy - u * 0.8f), Size(u * 0.8f, u * 1.6f))
            }
        }
        // Retro sunset stripes.
        SpecialTheme.GOTY_2026 -> {
            val center = Offset(w * 0.86f, h)
            val r = h * 0.75f
            drawCircle(Brush.verticalGradient(listOf(t.primary.copy(alpha = 0.55f), t.secondary.copy(alpha = 0.45f)), center.y - r, center.y), r, center)
            repeat(4) { i ->
                val y = h - r * (0.15f + i * 0.17f)
                drawLine(t.background.copy(alpha = 0.9f), Offset(center.x - r, y), Offset(center.x + r, y), u * (0.2f + i * 0.08f))
            }
        }
        // Circuit-board traces ending in pads.
        SpecialTheme.PLATFORM_PC -> {
            val c = t.secondary.copy(alpha = 0.4f)
            repeat(3) { i ->
                val y = h * (0.25f + i * 0.25f)
                val bend = w * (0.66f + rnd.nextFloat() * 0.12f)
                val path = Path().apply { moveTo(w, y); lineTo(bend + u, y); lineTo(bend, y + u * (if (i % 2 == 0) 1f else -1f)) }
                drawPath(path, c, style = Stroke(u * 0.2f))
                drawCircle(c, u * 0.35f, Offset(bend, y + u * (if (i % 2 == 0) 1f else -1f)))
            }
        }
        // Soft concentric ripples.
        SpecialTheme.PLATFORM_PLAYSTATION -> {
            val center = Offset(w * 0.92f, h * 0.5f)
            repeat(4) { i ->
                drawCircle((if (i % 2 == 0) t.primary else t.secondary).copy(alpha = 0.35f - i * 0.06f), u * (1.5f + i * 1.6f), center, style = Stroke(u * 0.2f))
            }
        }
        // Speed streaks with a green glow.
        SpecialTheme.PLATFORM_XBOX -> {
            val center = Offset(w * 0.9f, h * 0.5f)
            drawCircle(Brush.radialGradient(listOf(t.primary.copy(alpha = 0.3f), Color.Transparent), center, u * 4f), u * 4f, center)
            repeat(4) { i ->
                val y = h * (0.2f + i * 0.2f)
                drawLine(t.secondary.copy(alpha = 0.35f), Offset(w * (0.6f + rnd.nextFloat() * 0.15f), y), Offset(w, y), u * 0.18f, StrokeCap.Round)
            }
        }
        // Bouncy dots.
        SpecialTheme.PLATFORM_NINTENDO -> repeat(5) {
            val c = listOf(t.primary, t.secondary, t.tertiary)[it % 3].copy(alpha = 0.35f)
            drawCircle(c, u * (0.5f + rnd.nextFloat() * 0.7f), Offset(w * (0.6f + rnd.nextFloat() * 0.37f), h * (0.15f + rnd.nextFloat() * 0.7f)))
        }
        // CRT scanlines and a cassette label stripe.
        SpecialTheme.PLATFORM_RETRO -> {
            var y = 0f
            while (y < h) {
                drawLine(t.primary.copy(alpha = 0.07f), Offset(w * 0.5f, y), Offset(w, y), u * 0.12f)
                y += u * 0.5f
            }
            listOf(t.primary, t.secondary, t.tertiary).forEachIndexed { i, c ->
                drawLine(c.copy(alpha = 0.4f), Offset(w * 0.62f, h * 0.7f + i * u * 0.5f), Offset(w, h * 0.7f + i * u * 0.5f), u * 0.35f)
            }
        }
    }
}
