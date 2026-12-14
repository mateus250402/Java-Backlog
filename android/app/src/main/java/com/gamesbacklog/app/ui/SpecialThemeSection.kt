@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalRepository
import kotlinx.coroutines.launch

@Composable
fun SpecialThemeSection() {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val currentId by repo.specialTheme.collectAsState(initial = "")
    val current = SpecialTheme.fromId(currentId)
    val themedCards by repo.themedCards.collectAsState(initial = false)

    Text(
        "Temas das plataformas e paletas inspiradas nos vencedores de Jogo do Ano do The Game Awards. Substituem o tema claro/escuro enquanto estiverem ativos.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    androidx.compose.material3.ListItem(
        headlineContent = { Text("Cards com as cores do tema") },
        supportingContent = {
            Text(
                if (current == null) "Escolha um tema especial para usar." else "Ligado: todos os cards na cor marcante do tema. Desligado: cor da plataforma.",
            )
        },
        trailingContent = {
            androidx.compose.material3.Switch(
                checked = themedCards,
                onCheckedChange = { on -> scope.launch { repo.setThemedCards(on) } },
                enabled = current != null,
            )
        },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(bottom = 8.dp),
    )
    FlowRow(
        maxItemsInEachRow = 2,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ThemeTile(
            title = "Padrão",
            subtitle = "Tema do app",
            background = MaterialTheme.colorScheme.surfaceContainerHigh,
            dots = listOf(Color(0xFF4A5FD0), Color(0xFF4C7C77), Color(0xFFA8701E)),
            dark = LocalDarkTheme.current,
            selected = current == null,
            modifier = Modifier.weight(1f),
        ) { scope.launch { repo.setSpecialTheme("") } }
        Spacer(Modifier.weight(1f))
    }
    ThemeGroupTitle("Plataformas")
    ThemeGrid(SpecialTheme.entries.filter { it.isPlatform }, current) { scope.launch { repo.setSpecialTheme(it.name) } }
    ThemeGroupTitle("Jogo do Ano")
    ThemeGrid(SpecialTheme.entries.filter { !it.isPlatform }.reversed(), current) { scope.launch { repo.setSpecialTheme(it.name) } }
}

@Composable
private fun ThemeGroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
}

@Composable
private fun ThemeGrid(themes: List<SpecialTheme>, current: SpecialTheme?, onSelect: (SpecialTheme) -> Unit) {
    FlowRow(
        maxItemsInEachRow = 2,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        themes.forEach { theme ->
            ThemeTile(
                title = theme.label,
                font = theme.fontFamily,
                icon = theme.icon,
                subtitle = if (theme.isPlatform) theme.mood else theme.game,
                background = theme.background,
                dots = listOf(theme.primary, theme.secondary, theme.tertiary),
                dark = theme.dark,
                selected = current == theme,
                modifier = Modifier.weight(1f),
            ) { onSelect(theme) }
        }
        // Keeps the last tile half-width when the count is odd.
        if (themes.size % 2 == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ThemeTile(
    title: String,
    subtitle: String,
    background: Color,
    dots: List<Color>,
    dark: Boolean,
    selected: Boolean,
    modifier: Modifier,
    font: androidx.compose.ui.text.font.FontFamily? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val text = if (dark) Color(0xFFE8E6E3) else Color(0xFF1A1C23)
    Surface(
        onClick = onClick,
        color = background,
        shape = MaterialTheme.shapes.medium,
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (selected) 6.dp else 1.dp,
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                dots.forEach { c ->
                    Box(Modifier.size(18.dp).background(c, CircleShape))
                    Spacer(Modifier.size(4.dp))
                }
                Spacer(Modifier.weight(1f))
                if (selected) Icon(Icons.Rounded.CheckCircle, "Selecionado", tint = dots.first(), modifier = Modifier.size(20.dp))
                else icon?.let { Icon(it, null, tint = dots.first(), modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, fontFamily = font ?: MaterialTheme.typography.titleSmall.fontFamily)
            Text(
                subtitle, color = text.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
