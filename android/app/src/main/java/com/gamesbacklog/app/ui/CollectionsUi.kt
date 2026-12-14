@file:OptIn(ExperimentalLayoutApi::class)

package com.gamesbacklog.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gamesbacklog.core.CollectionRules
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameCollection
import com.gamesbacklog.core.ShareLink

/** "Coleção" dropdown beside the other backlog filters: pick a collection or create one. */
@Composable
fun CollectionFilterChip(
    collections: List<GameCollection>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = collections.firstOrNull { it.id == selected }
    Box(modifier) {
        FilterChip(
            selected = current != null,
            onClick = { expanded = true },
            label = { Text(current?.name ?: "Coleção", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(FilterChipDefaults.IconSize)) },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Todas as coleções") },
                onClick = { onSelect(null); expanded = false },
                trailingIcon = if (current == null) { { Icon(Icons.Rounded.Check, null) } } else null,
            )
            collections.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { onSelect(c.id); expanded = false },
                    trailingIcon = if (c.id == selected) { { Icon(Icons.Rounded.Check, null) } } else null,
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Nova coleção") },
                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                onClick = { expanded = false; onNew() },
            )
        }
    }
}

/** Under the filters while a collection is selected: its count and actions, plus the collection dialogs. */
@Composable
fun CollectionBar(
    collections: List<GameCollection>,
    allGames: List<Game>,
    selected: Long?,
    creating: Boolean,
    onCreatingChange: (Boolean) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onSetGames: (Long, Set<Long>) -> Unit,
) {
    var renaming by remember { mutableStateOf<GameCollection?>(null) }
    var deleting by remember { mutableStateOf<GameCollection?>(null) }
    var editing by remember { mutableStateOf<GameCollection?>(null) }
    val current = collections.firstOrNull { it.id == selected }

    Column(Modifier.fillMaxWidth()) {
        if (current != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "${current.gameIds.size} jogo(s) em ${current.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { editing = current }) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, Modifier.padding(end = 6.dp))
                    Text("Escolher jogos")
                }
                CollectionMenu(onRename = { renaming = current }, onDelete = { deleting = current })
            }
        }
    }

    if (creating) {
        CollectionNameDialog("Nova coleção", "", collections, null, onDismiss = { onCreatingChange(false) }) {
            onCreatingChange(false)
            onCreate(it)
        }
    }
    renaming?.let { c ->
        CollectionNameDialog("Renomear coleção", c.name, collections, c.id, onDismiss = { renaming = null }) {
            renaming = null
            onRename(c.id, it)
        }
    }
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text("Excluir coleção?") },
            text = { Text("\"${c.name}\" deixa de existir. Os jogos continuam no seu backlog.") },
            confirmButton = {
                TextButton(onClick = { deleting = null; onDelete(c.id) }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
    editing?.let { c ->
        CollectionGamesDialog(c, allGames, onDismiss = { editing = null }) { ids ->
            editing = null
            onSetGames(c.id, ids)
        }
    }
}

@Composable
private fun CollectionMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções da coleção") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Renomear") },
                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                onClick = { open = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text("Excluir coleção", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; onDelete() },
            )
        }
    }
}

@Composable
fun CollectionNameDialog(
    title: String,
    initial: String,
    existing: List<GameCollection>,
    ignoreId: Long?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var tried by remember { mutableStateOf(false) }
    val error = CollectionRules.validate(name, existing, ignoreId)
    val submit = { tried = true; if (error == null) onConfirm(name.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= CollectionRules.MAX_NAME + 5) name = it },
                placeholder = { Text("Ex.: Clássicos do PS2") },
                singleLine = true,
                isError = tried && error != null,
                supportingText = { Text(if (tried && error != null) error else "${name.trim().length}/${CollectionRules.MAX_NAME}") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = submit) { Text(if (initial.isEmpty()) "Criar" else "Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Pick the games of a collection: search plus checkboxes, saved at once. */
@Composable
fun CollectionGamesDialog(collection: GameCollection, allGames: List<Game>, onDismiss: () -> Unit, onSave: (Set<Long>) -> Unit) {
    var chosen by remember { mutableStateOf(collection.gameIds) }
    var search by remember { mutableStateOf("") }
    val key = ShareLink.titleKey(search)
    val visible = allGames
        .filter { key.isEmpty() || key in ShareLink.titleKey(it.title) }
        // Games already in the collection first, then A–Z.
        .sortedWith(compareBy<Game> { it.id !in collection.gameIds }.thenBy { it.title.lowercase() })

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f).imePadding(),
        ) {
            Column {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                    Text(collection.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${chosen.size} jogo(s) selecionado(s)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Pesquisar no backlog") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (search.isNotEmpty()) {
                            { IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Clear, "Limpar busca") } }
                        } else null,
                        singleLine = true,
                        shape = CircleShape,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    )
                }
                HorizontalDivider()
                LazyColumn(Modifier.weight(1f)) {
                    if (visible.isEmpty()) {
                        item { Text("Nenhum jogo encontrado.", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(visible, key = { it.id }) { game ->
                        val checked = game.id in chosen
                        val toggle = { chosen = if (checked) chosen - game.id else chosen + game.id }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable(onClick = toggle).padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Cover(game.coverUrl, Modifier.width(40.dp).aspectRatio(3f / 4f), grayscale = !(game.played || game.playing))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(game.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(game.platform, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Checkbox(checked = checked, onCheckedChange = { toggle() })
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    TextButton(onClick = { onSave(chosen) }) { Text("Salvar") }
                }
            }
        }
    }
}

/** In the game details: which collections hold this game, toggled with one tap. */
@Composable
fun GameCollectionsSection(
    gameId: Long,
    collections: List<GameCollection>,
    onToggle: (Long, Boolean) -> Unit,
    onCreate: (String) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    SectionCard("Coleções") {
        if (collections.isEmpty()) {
            Text(
                "Agrupe jogos em listas suas, como \"Zerar com a namorada\" ou \"Clássicos do PS2\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp)) {
            collections.forEach { c ->
                val inside = gameId in c.gameIds
                ToggleChip(c.name, inside) { onToggle(c.id, !inside) }
            }
            AssistChip(
                onClick = { creating = true },
                label = { Text("Nova coleção") },
                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
    }
    if (creating) {
        CollectionNameDialog("Nova coleção", "", collections, null, onDismiss = { creating = false }) {
            creating = false
            onCreate(it)
        }
    }
}
