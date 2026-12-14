package com.gamesbacklog.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Escuro") }

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A5FD0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE3FF),
    onPrimaryContainer = Color(0xFF14205C),
    secondary = Color(0xFF4C7C77),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2ECE8),
    onSecondaryContainer = Color(0xFF0E2F2B),
    tertiary = Color(0xFFA8701E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE6C4),
    onTertiaryContainer = Color(0xFF3B2500),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF3F5FA),
    onBackground = Color(0xFF1A1C23),
    surface = Color(0xFFF3F5FA),
    onSurface = Color(0xFF1A1C23),
    surfaceVariant = Color(0xFFE2E6F0),
    onSurfaceVariant = Color(0xFF5A6074),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFCFF),
    surfaceContainer = Color(0xFFECEFF7),
    surfaceContainerHigh = Color(0xFFE5E9F3),
    surfaceContainerHighest = Color(0xFFDDE2EE),
    outline = Color(0xFF8A90A3),
    outlineVariant = Color(0xFFCBD0DD),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFBBFF),
    onPrimary = Color(0xFF15215E),
    primaryContainer = Color(0xFF2E3D93),
    onPrimaryContainer = Color(0xFFDFE3FF),
    secondary = Color(0xFF9FD0C9),
    onSecondary = Color(0xFF0E322E),
    secondaryContainer = Color(0xFF214A45),
    onSecondaryContainer = Color(0xFFD2ECE8),
    tertiary = Color(0xFFF0C282),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF5E4113),
    onTertiaryContainer = Color(0xFFFFE6C4),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F131E),
    onBackground = Color(0xFFE3E6F0),
    surface = Color(0xFF0F131E),
    onSurface = Color(0xFFE3E6F0),
    surfaceVariant = Color(0xFF2A3147),
    onSurfaceVariant = Color(0xFFAAB1C4),
    surfaceContainerLowest = Color(0xFF0B0E17),
    surfaceContainerLow = Color(0xFF151A27),
    surfaceContainer = Color(0xFF1A202F),
    surfaceContainerHigh = Color(0xFF222939),
    surfaceContainerHighest = Color(0xFF2B3345),
    outline = Color(0xFF747B90),
    outlineVariant = Color(0xFF3A4157),
)

data class PlatformColors(val background: Color, val border: Color)

val LocalDarkTheme = staticCompositionLocalOf { false }

/** Set when a special theme is active and the user wants cards painted with it. */
val LocalCardTheme = staticCompositionLocalOf<SpecialTheme?> { null }

val LocalSpecialTheme = staticCompositionLocalOf<SpecialTheme?> { null }

object Palette {
    val PlatinumGradient = listOf(Color(0xFFF7F9FC), Color(0xFFB9C2CF), Color(0xFFE9EDF2), Color(0xFF9EA8B6))
    val Success = Color(0xFF3F9E6E)

    @Composable
    @ReadOnlyComposable
    fun scoreColor(score: Double): Color {
        val dark = LocalDarkTheme.current
        return when {
            score <= 0 -> MaterialTheme.colorScheme.outline
            score < 5 -> if (dark) Color(0xFFFF9C8F) else Color(0xFFC4473A)
            score < 7 -> if (dark) Color(0xFFF0C282) else Color(0xFFB07415)
            score < 8.5 -> if (dark) Color(0xFF9FD0C9) else Color(0xFF3A8077)
            else -> if (dark) Color(0xFF8FE3A8) else Color(0xFF2E8B57)
        }
    }
}

@Composable
@ReadOnlyComposable
fun platformColors(platform: String, played: Boolean, platinumed: Boolean): PlatformColors {
    val dark = LocalDarkTheme.current
    LocalCardTheme.current?.let { t ->
        val accent = t.cardAccent
        if (!played) {
            return PlatformColors(androidx.compose.ui.graphics.lerp(t.background, t.text, if (dark) 0.08f else 0.06f), androidx.compose.ui.graphics.lerp(t.background, t.text, 0.35f))
        }
        val bg = androidx.compose.ui.graphics.lerp(t.background, accent, if (dark) 0.16f else 0.14f)
        val platinumBg = androidx.compose.ui.graphics.lerp(t.background, t.text, if (dark) 0.1f else 0.07f)
        return PlatformColors(if (platinumed) platinumBg else bg, accent)
    }
    if (!played) return if (dark) PlatformColors(Color(0xFF1D2231), Color(0xFF5B6278)) else PlatformColors(Color(0xFFF0F0F0), Color(0xFF999999))
    val (bg, border) = if (dark) {
        when (platform) {
            "PlayStation" -> Color(0xFF1B2741) to Color(0xFF4C86FF)
            "Nintendo" -> Color(0xFF341D23) to Color(0xFFF0545B)
            "PC" -> Color(0xFF242833) to Color(0xFF9AA0AE)
            "Xbox" -> Color(0xFF1A3024) to Color(0xFF3FB25A)
            "Retro" -> Color(0xFF2E2419) to Color(0xFFF2A541)
            else -> Color(0xFF222839) to Color(0xFF8A90A3)
        }
    } else {
        when (platform) {
            "PlayStation" -> Color(0xFFE3ECFA) to Color(0xFF0050D9)
            "Nintendo" -> Color(0xFFFFEAEA) to Color(0xFFE60012)
            "PC" -> Color(0xFFE6E6E6) to Color(0xFF303030)
            "Xbox" -> Color(0xFFEAFAF1) to Color(0xFF107C10)
            "Retro" -> Color(0xFFF6EBDA) to Color(0xFFD9822B)
            else -> Color(0xFFF8F9FA) to Color(0xFF6C757D)
        }
    }
    val platinumBg = if (dark) Color(0xFF262B37) else Color(0xFFEEF0F4)
    return PlatformColors(if (platinumed) platinumBg else bg, border)
}

@Composable
fun BacklogTheme(mode: ThemeMode = ThemeMode.SYSTEM, special: SpecialTheme? = null, themedCards: Boolean = false, content: @Composable () -> Unit) {
    val dark = special?.dark ?: when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalCardTheme provides special?.takeIf { themedCards }, LocalSpecialTheme provides special) {
        MaterialTheme(
            colorScheme = special?.colorScheme ?: if (dark) DarkColors else LightColors,
            shapes = special?.shapes ?: Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp),
            ),
            typography = special?.typography ?: androidx.compose.material3.Typography(),
            content = content,
        )
    }
}
