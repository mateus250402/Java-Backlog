package com.gamesbacklog.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Bs {
    val Primary = Color(0xFF0D6EFD)
    val Success = Color(0xFF198754)
    val Warning = Color(0xFFFFC107)
    val Danger = Color(0xFFDC3545)
    val Secondary = Color(0xFF6C757D)
    val Light = Color(0xFFF8F9FA)
    val Dark = Color(0xFF212529)
    val Border = Color(0xFFE0E0E0)
    val GenreBg = Color(0xFFE3F2FD)
    val GenreFg = Color(0xFF1976D2)
    val ThemeBg = Color(0xFFF3E5F5)
    val ThemeFg = Color(0xFF7B1FA2)
}

data class PlatformColors(val background: Color, val border: Color)

fun platformColors(platform: String, played: Boolean, platinumed: Boolean): PlatformColors {
    if (!played) return PlatformColors(Color(0xFFF0F0F0), Color(0xFF999999))
    val (bg, border) = when (platform) {
        "PlayStation" -> Color(0xFFE3ECFA) to Color(0xFF0050D9)
        "Nintendo" -> Color(0xFFFFEAEA) to Color(0xFFE60012)
        "PC" -> Color(0xFFE6E6E6) to Color(0xFF303030)
        "Xbox" -> Color(0xFFEAFAF1) to Color(0xFF107C10)
        else -> Color(0xFFF8F9FA) to Color(0xFF6C757D)
    }
    return PlatformColors(if (platinumed) Color(0x0D000000) else bg, border)
}

@Composable
fun BacklogTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Bs.Primary,
            onPrimary = Color.White,
            secondary = Bs.Secondary,
            background = Bs.Light,
            surface = Color.White,
            error = Bs.Danger,
        ),
        content = content,
    )
}
