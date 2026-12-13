package com.gamesbacklog.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Color palettes inspired by each The Game Awards Game of the Year winner. Colors only, no game art. */
enum class SpecialTheme(
    val year: Int,
    val game: String,
    val dark: Boolean,
    val background: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
) {
    GOTY_2014(2014, "Dragon Age: Inquisition", true, Color(0xFF111914), Color(0xFF7FCF8C), Color(0xFFC9A86A), Color(0xFF4FB3A9)),
    GOTY_2015(2015, "The Witcher 3", true, Color(0xFF14161A), Color(0xFFC9CED6), Color(0xFFC0504D), Color(0xFFD9A441)),
    GOTY_2016(2016, "Overwatch", false, Color(0xFFF4F6F8), Color(0xFFE88A0C), Color(0xFF405275), Color(0xFF218FFE)),
    GOTY_2017(2017, "Zelda: Breath of the Wild", false, Color(0xFFEEF3F1), Color(0xFF2F86A6), Color(0xFF5F8A45), Color(0xFFD9922B)),
    GOTY_2018(2018, "God of War", true, Color(0xFF111619), Color(0xFF9ECFE8), Color(0xFFD0564A), Color(0xFFC9B79C)),
    GOTY_2019(2019, "Sekiro", true, Color(0xFF17120F), Color(0xFFE06A63), Color(0xFFC7B08B), Color(0xFF9AA676)),
    GOTY_2020(2020, "The Last of Us Part II", true, Color(0xFF111611), Color(0xFF9DBF7A), Color(0xFFD98C5F), Color(0xFF8FB3C9)),
    GOTY_2021(2021, "It Takes Two", false, Color(0xFFFFF6EC), Color(0xFFD6496F), Color(0xFF3F83CF), Color(0xFFE0A21F)),
    GOTY_2022(2022, "Elden Ring", true, Color(0xFF14120C), Color(0xFFE3C16F), Color(0xFF9AAA8A), Color(0xFFC4A27A)),
    GOTY_2023(2023, "Baldur's Gate 3", true, Color(0xFF16110F), Color(0xFFD1A85F), Color(0xFFC05A6A), Color(0xFFA98BD6)),
    GOTY_2024(2024, "Astro Bot", false, Color(0xFFEEF3FF), Color(0xFF1E62E0), Color(0xFF1A9EBF), Color(0xFFE5951A)),
    GOTY_2025(2025, "Clair Obscur: Expedition 33", true, Color(0xFF121014), Color(0xFFE6D3B3), Color(0xFFCF4D57), Color(0xFFC9A24D)),
    GOTY_2026(2026, "GTA VI", true, Color(0xFF140F1E), Color(0xFFFF6FAB), Color(0xFFFFA94D), Color(0xFF4DD8E0));

    val colorScheme: ColorScheme by lazy { if (dark) darkScheme() else lightScheme() }

    private fun darkScheme(): ColorScheme {
        val bg = background
        fun up(f: Float) = lerp(bg, Color.White, f)
        fun container(c: Color) = lerp(bg, c, 0.32f)
        fun onContainer(c: Color) = lerp(c, Color.White, 0.65f)
        return darkColorScheme(
            primary = primary, onPrimary = lerp(bg, Color.Black, 0.3f),
            primaryContainer = container(primary), onPrimaryContainer = onContainer(primary),
            secondary = secondary, onSecondary = lerp(bg, Color.Black, 0.3f),
            secondaryContainer = container(secondary), onSecondaryContainer = onContainer(secondary),
            tertiary = tertiary, onTertiary = lerp(bg, Color.Black, 0.3f),
            tertiaryContainer = container(tertiary), onTertiaryContainer = onContainer(tertiary),
            background = bg, onBackground = Color(0xFFE8E6E3),
            surface = bg, onSurface = Color(0xFFE8E6E3),
            surfaceVariant = up(0.14f), onSurfaceVariant = lerp(Color(0xFFB4B2AE), primary, 0.15f),
            surfaceContainerLowest = lerp(bg, Color.Black, 0.3f),
            surfaceContainerLow = up(0.04f),
            surfaceContainer = up(0.065f),
            surfaceContainerHigh = up(0.095f),
            surfaceContainerHighest = up(0.13f),
            outline = up(0.38f), outlineVariant = up(0.18f),
        )
    }

    private fun lightScheme(): ColorScheme {
        val bg = background
        fun down(f: Float) = lerp(bg, Color(0xFF1A1C23), f)
        fun container(c: Color) = lerp(Color.White, c, 0.2f)
        fun onContainer(c: Color) = lerp(c, Color.Black, 0.6f)
        return lightColorScheme(
            primary = primary, onPrimary = Color.White,
            primaryContainer = container(primary), onPrimaryContainer = onContainer(primary),
            secondary = secondary, onSecondary = Color.White,
            secondaryContainer = container(secondary), onSecondaryContainer = onContainer(secondary),
            tertiary = tertiary, onTertiary = Color.White,
            tertiaryContainer = container(tertiary), onTertiaryContainer = onContainer(tertiary),
            background = bg, onBackground = Color(0xFF1A1C23),
            surface = bg, onSurface = Color(0xFF1A1C23),
            surfaceVariant = down(0.08f), onSurfaceVariant = Color(0xFF5A6074),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(bg, Color.White, 0.6f),
            surfaceContainer = down(0.04f),
            surfaceContainerHigh = down(0.07f),
            surfaceContainerHighest = down(0.1f),
            outline = Color(0xFF8A90A3), outlineVariant = down(0.15f),
        )
    }

    companion object {
        fun fromId(id: String?): SpecialTheme? = entries.firstOrNull { it.name == id }
    }
}
