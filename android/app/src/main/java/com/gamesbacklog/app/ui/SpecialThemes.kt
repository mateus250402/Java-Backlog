package com.gamesbacklog.app.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness7
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Color palettes: one per supported platform (year 0) and one per The Game Awards Game of the Year winner.
 * Colors and original motifs only, no logos or game art.
 */
enum class SpecialTheme(
    val year: Int,
    val game: String,
    val mood: String,
    val dark: Boolean,
    val background: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val text: Color,
) {
    // Stone halls, the green glow of the Breach, Inquisition crimson and gold.
    GOTY_2014(2014, "Dragon Age: Inquisition", "Fenda verde, carmim e ouro", true,
        Color(0xFF0E1311), Color(0xFF6FE0A6), Color(0xFFC8423A), Color(0xFFC9A55A), Color(0xFFE6E2D6)),
    // Logo silver (#ACB8BB) and red (#F41020), medallion gold, cold northern night.
    GOTY_2015(2015, "The Witcher 3", "Prata, sangue e medalhão", true,
        Color(0xFF121416), Color(0xFFC7D0D3), Color(0xFFE5323C), Color(0xFFD8A94B), Color(0xFFE4E6E7)),
    // Brand orange (#FC9D1F) and grey (#4D4E53) on a bright, optimistic world.
    GOTY_2016(2016, "Overwatch", "Laranja heroico e céu claro", false,
        Color(0xFFF3F4F6), Color(0xFFE5850A), Color(0xFF4D4E53), Color(0xFF2F80D1), Color(0xFF26272B)),
    // Sheikah blue tech, Hyrule field greens, Guardian orange, old parchment maps.
    GOTY_2017(2017, "Zelda: Breath of the Wild", "Campos de Hyrule e azul Sheikah", false,
        Color(0xFFEAF0DA), Color(0xFF4A8A34), Color(0xFF1E8FB0), Color(0xFFD9731F), Color(0xFF233021)),
    // Logo frost grey (#CCCFD8) and blood red (#981B19), Leviathan ice blue.
    GOTY_2018(2018, "God of War", "Gelo nórdico e vermelho espartano", true,
        Color(0xFF0F1418), Color(0xFFD0D6E0), Color(0xFFC2312E), Color(0xFF7FB6D9), Color(0xFFE3E6EB)),
    // Sumi-e ink black, shinobi red, aged paper, temple bronze.
    GOTY_2019(2019, "Sekiro", "Tinta sumi-e, papel e vermelho", true,
        Color(0xFF120F0D), Color(0xFFD23B33), Color(0xFFE6D8B8), Color(0xFFB08D57), Color(0xFFEDE4D3)),
    // Overgrown Seattle green, sunset/blood orange, rainy grey-blue.
    GOTY_2020(2020, "The Last of Us Part II", "Seattle tomada pelo verde", true,
        Color(0xFF101410), Color(0xFF8DB36B), Color(0xFFE07A4F), Color(0xFF9FB4BF), Color(0xFFE2E5DD)),
    // Warm storybook world, Dr. Hakim's romance pink, May's blue, Cody's sunny orange.
    GOTY_2021(2021, "It Takes Two", "Livro infantil, rosa e azul", false,
        Color(0xFFFFF4E6), Color(0xFFE2577A), Color(0xFF3B7DD8), Color(0xFFE09A10), Color(0xFF2B2330)),
    // Erdtree gold, "Elden Ring orange" (#ED8A09), lichen stone of the Lands Between.
    GOTY_2022(2022, "Elden Ring", "Ouro da Árvore Térrea", true,
        Color(0xFF13110B), Color(0xFFE0BC63), Color(0xFFED8A09), Color(0xFF9BA88E), Color(0xFFE9E2CF)),
    // Gilded UI frames, illithid purple, wine-dark tavern red.
    GOTY_2023(2023, "Baldur's Gate 3", "Ouro, roxo illithid e vinho", true,
        Color(0xFF141014), Color(0xFFD4A856), Color(0xFF9B6FD1), Color(0xFFB5414B), Color(0xFFECE3D4)),
    // PlayStation blue, visor cyan, playful orange on a bright sky.
    GOTY_2024(2024, "Astro Bot", "Azul PlayStation e céu brilhante", false,
        Color(0xFFEDF3FF), Color(0xFF0B63E5), Color(0xFF168FBE), Color(0xFFE47C14), Color(0xFF14213D)),
    // Belle Époque ivory, red petals, gilded frames, the dark of the Paintress.
    GOTY_2025(2025, "Clair Obscur: Expedition 33", "Marfim, pétalas e ouro", true,
        Color(0xFF100E12), Color(0xFFE8DCC4), Color(0xFFC8323F), Color(0xFFD1A84E), Color(0xFFEDE7DD)),
    // Vice City night: neon pink, sunset orange, turquoise water.
    GOTY_2026(2026, "GTA VI", "Neon, pôr do sol e mar turquesa", true,
        Color(0xFF150D20), Color(0xFFFF5FA8), Color(0xFFFF9A3D), Color(0xFF2ECFCF), Color(0xFFF3E9F5)),

    // Platform themes. Built from each platform's card colors.
    // Dark desk setup: steel grey, terminal green, RGB violet.
    PLATFORM_PC(0, "PC", "Grafite, verde terminal e RGB", true,
        Color(0xFF0E1013), Color(0xFFB8C0CC), Color(0xFF3DDC97), Color(0xFF8C7CFF), Color(0xFFE4E7EC)),
    // Deep navy with the classic button-face pink and green.
    PLATFORM_PLAYSTATION(0, "PlayStation", "Azul profundo, rosa e verde", true,
        Color(0xFF0B1226), Color(0xFF4C86FF), Color(0xFFE86A92), Color(0xFF41C9A4), Color(0xFFE6ECFA)),
    // Near-black with console green and a lime glow.
    PLATFORM_XBOX(0, "Xbox", "Preto, verde e brilho lima", true,
        Color(0xFF0C120D), Color(0xFF3FB25A), Color(0xFFB7F34A), Color(0xFFB8C4BA), Color(0xFFE3EBE4)),
    // Bright and playful: red, neon blue, sunny yellow.
    PLATFORM_NINTENDO(0, "Nintendo", "Vermelho, azul neon e amarelo", false,
        Color(0xFFFFF5F4), Color(0xFFE60012), Color(0xFF0096C8), Color(0xFFE0A100), Color(0xFF2A1416)),
    // Amber CRT glow on a brown cassette shell, label stripes in orange and red.
    PLATFORM_RETRO(0, "Retro", "Fita cassete, CRT âmbar e listras", true,
        Color(0xFF17130E), Color(0xFFF2A541), Color(0xFFE0664A), Color(0xFF4FB3A9), Color(0xFFEFE6D4));

    val isPlatform: Boolean get() = year == 0

    /** Title shown on the theme picker. */
    val label: String get() = if (isPlatform) game else "GOTY $year"

    /** Display font (bundled, SIL OFL), used for titles and headings only so body text stays readable. */
    private val fontRes: Int?
        get() = when (this) {
            GOTY_2014 -> R.font.theme_cinzel
            GOTY_2015 -> R.font.theme_medievalsharp
            GOTY_2016 -> R.font.theme_teko
            GOTY_2017 -> R.font.theme_philosopher
            GOTY_2018 -> R.font.theme_uncial
            GOTY_2019 -> R.font.theme_caveatbrush
            GOTY_2020 -> R.font.theme_specialelite
            GOTY_2021 -> R.font.theme_fredoka
            GOTY_2022 -> R.font.theme_cormorant
            GOTY_2023 -> R.font.theme_almendra
            GOTY_2024 -> R.font.theme_lilita
            GOTY_2025 -> R.font.theme_playfair
            GOTY_2026 -> R.font.theme_pacifico
            PLATFORM_PC -> R.font.theme_teko
            PLATFORM_PLAYSTATION, PLATFORM_XBOX -> null
            PLATFORM_NINTENDO -> R.font.theme_fredoka
            PLATFORM_RETRO -> R.font.theme_vt323
        }

    val fontFamily: FontFamily by lazy { fontRes?.let { FontFamily(Font(it)) } ?: FontFamily.Default }

    private val scriptFont: Boolean get() = this == GOTY_2018 || this == GOTY_2019 || this == GOTY_2026

    /** Pixel font is narrow and small: keep it to big headings, not card titles or labels. */
    private val headingsOnly: Boolean get() = this == PLATFORM_RETRO

    val typography: Typography by lazy {
        val base = Typography()
        // Note: inside a TextStyle extension, a bare `fontFamily` would be the style's own (default) font.
        val themeFont = this@SpecialTheme.fontFamily
        fun TextStyle.themed() = copy(fontFamily = themeFont)
        if (headingsOnly) return@lazy base.copy(
            displayLarge = base.displayLarge.themed(), displayMedium = base.displayMedium.themed(), displaySmall = base.displaySmall.themed(),
            headlineLarge = base.headlineLarge.themed(), headlineMedium = base.headlineMedium.themed(), headlineSmall = base.headlineSmall.themed(),
            titleLarge = base.titleLarge.themed(),
        )
        base.copy(
            displayLarge = base.displayLarge.themed(), displayMedium = base.displayMedium.themed(), displaySmall = base.displaySmall.themed(),
            headlineLarge = base.headlineLarge.themed(), headlineMedium = base.headlineMedium.themed(), headlineSmall = base.headlineSmall.themed(),
            titleLarge = base.titleLarge.themed(), titleMedium = base.titleMedium.themed(), titleSmall = base.titleSmall.themed(),
            // Script fonts stay out of small labels, where they would hurt legibility.
            labelLarge = if (scriptFont) base.labelLarge else base.labelLarge.themed(),
            labelMedium = if (scriptFont) base.labelMedium else base.labelMedium.themed(),
        )
    }

    /** Icon for the Backlog tab, a nod to the game. */
    val icon: ImageVector
        get() = when (this) {
            GOTY_2014 -> Icons.Rounded.Shield
            GOTY_2015 -> Icons.Rounded.Pets
            GOTY_2016 -> Icons.Rounded.Bolt
            GOTY_2017 -> Icons.Rounded.Landscape
            GOTY_2018 -> Icons.Rounded.AcUnit
            GOTY_2019 -> Icons.Rounded.WaterDrop
            GOTY_2020 -> Icons.Rounded.Forest
            GOTY_2021 -> Icons.Rounded.Favorite
            GOTY_2022 -> Icons.Rounded.Brightness7
            GOTY_2023 -> Icons.Rounded.Casino
            GOTY_2024 -> Icons.Rounded.SmartToy
            GOTY_2025 -> Icons.Rounded.LocalFlorist
            GOTY_2026 -> Icons.Rounded.DirectionsCar
            PLATFORM_PC -> Icons.Rounded.Computer
            PLATFORM_PLAYSTATION, PLATFORM_XBOX -> Icons.Rounded.SportsEsports
            PLATFORM_NINTENDO -> Icons.Rounded.VideogameAsset
            PLATFORM_RETRO -> Icons.Rounded.Album
        }

    /** Corner style: sharp for grim worlds, cut for Overwatch, extra round for the playful ones. */
    val shapes: Shapes
        get() = when (this) {
            GOTY_2016 -> Shapes(small = CutCornerShape(6.dp), medium = CutCornerShape(12.dp), large = CutCornerShape(16.dp))
            GOTY_2014, GOTY_2015, GOTY_2018, GOTY_2019, GOTY_2022, GOTY_2023 ->
                Shapes(small = RoundedCornerShape(4.dp), medium = RoundedCornerShape(6.dp), large = RoundedCornerShape(10.dp))
            PLATFORM_RETRO -> Shapes(small = RoundedCornerShape(2.dp), medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(6.dp))
            GOTY_2021, GOTY_2024, PLATFORM_NINTENDO ->
                Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(32.dp))
            else -> Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp))
        }

    /** The game's signature color, used on every card when cards follow the theme. */
    val cardAccent: Color
        get() = when (this) {
            GOTY_2014 -> primary // Breach green
            GOTY_2015 -> secondary // Witcher red
            GOTY_2016 -> primary // Overwatch orange
            GOTY_2017 -> primary // Hyrule green
            GOTY_2018 -> secondary // Spartan red
            GOTY_2019 -> primary // shinobi red
            GOTY_2020 -> primary // overgrown green
            GOTY_2021 -> primary // romance pink
            GOTY_2022 -> primary // Erdtree gold
            GOTY_2023 -> secondary // illithid purple
            GOTY_2024 -> primary // PlayStation blue
            GOTY_2025 -> secondary // petal red
            GOTY_2026 -> primary // neon pink
            PLATFORM_PC -> secondary // terminal green
            PLATFORM_PLAYSTATION, PLATFORM_XBOX, PLATFORM_NINTENDO, PLATFORM_RETRO -> primary
        }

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
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = up(0.14f), onSurfaceVariant = lerp(lerp(text, bg, 0.3f), primary, 0.12f),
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
        fun down(f: Float) = lerp(bg, text, f)
        fun container(c: Color) = lerp(Color.White, c, 0.2f)
        fun onContainer(c: Color) = lerp(c, Color.Black, 0.6f)
        return lightColorScheme(
            primary = primary, onPrimary = Color.White,
            primaryContainer = container(primary), onPrimaryContainer = onContainer(primary),
            secondary = secondary, onSecondary = Color.White,
            secondaryContainer = container(secondary), onSecondaryContainer = onContainer(secondary),
            tertiary = tertiary, onTertiary = Color.White,
            tertiaryContainer = container(tertiary), onTertiaryContainer = onContainer(tertiary),
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = down(0.08f), onSurfaceVariant = lerp(text, bg, 0.3f),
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
