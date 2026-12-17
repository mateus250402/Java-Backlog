@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.data.DiaryStore
import com.gamesbacklog.app.data.GamePhoto
import com.gamesbacklog.app.data.NoteEntity
import com.gamesbacklog.core.Sessions
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun diaryStore(): DiaryStore = (LocalContext.current.applicationContext as BacklogApp).diary

private val ptBr = Locale.forLanguageTag("pt-BR")
private val longDay = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ptBr)
private val timeOfDay = DateTimeFormatter.ofPattern("HH:mm", ptBr)

private fun millisToDay(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

private fun GamePhoto.day(): Long = Instant.ofEpochMilli(takenAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

private fun dayTitle(day: Long): String {
    val today = LocalDate.now().toEpochDay()
    return when (day) {
        today -> "Hoje"
        today - 1 -> "Ontem"
        else -> LocalDate.ofEpochDay(day).format(longDay)
    }
}

/** Multi-select photo picker that adds the chosen images to the game's diary. */
@Composable
private fun rememberPhotoAdder(gameId: Long): () -> Unit {
    val store = diaryStore()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val added = store.add(gameId, uris)
            val msg = when {
                added == 0 -> "Não consegui abrir essas fotos"
                added == 1 -> "Foto adicionada ao diário"
                else -> "$added fotos adicionadas ao diário"
            }
            snackbar.showSnackbar(msg)
        }
    }
    return { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
private fun PhotoThumb(photo: GamePhoto, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AsyncImage(
        model = photo.file,
        contentDescription = photo.caption ?: "Foto do diário",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClickLabel = "Ver foto", onClick = onClick),
    )
}

/** Grid of [columns] without lazy layout, so it fits inside the detail screen's scrolling column. */
@Composable
internal fun PhotoGrid(photos: List<GamePhoto>, columns: Int, onOpen: (GamePhoto) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { PhotoThumb(it, Modifier.weight(1f)) { onOpen(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "Diário" card on the game screen: latest photos, add button and a way into the full diary. */
@Composable
fun GameDiaryCard(gameId: Long, onOpenDiary: () -> Unit) {
    val store = diaryStore()
    val photos by remember(gameId) { store.photos(gameId) }.collectAsState(initial = emptyList())
    val addPhotos = rememberPhotoAdder(gameId)
    var viewing by remember { mutableStateOf<Int?>(null) }

    SectionCard("Diário") {
        if (photos.isEmpty()) {
            Text(
                "Guarde aqui as fotos que você tira jogando. Elas ficam em ordem, com a data de cada uma.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val since = LocalDate.ofEpochDay(photos.minOf { it.day() }).format(DateTimeFormatter.ofPattern("d MMM yyyy", ptBr))
            Text(
                "${photos.size} ${if (photos.size == 1) "foto" else "fotos"} · desde $since",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val shown = photos.take(6)
            PhotoGrid(shown, columns = 3) { viewing = photos.indexOf(it) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = addPhotos, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp))
                Text("  Adicionar fotos")
            }
            FilledTonalButton(onClick = onOpenDiary, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp))
                Text("  Abrir diário")
            }
        }
    }

    viewing?.let { start -> PhotoViewer(photos, start) { viewing = null } }
}

/** Full diary of a game: photos grouped by day, with the time played that day from the sessions. */
@Composable
fun DiaryScreen(gameId: Long) {
    val store = diaryStore()
    val repo = LocalRepository.current
    val context = LocalContext.current
    val photos by remember(gameId) { store.photos(gameId) }.collectAsState(initial = emptyList())
    val sessions by remember(gameId) { repo.sessionsFor(gameId) }.collectAsState(initial = emptyList())
    val game by remember(gameId) { repo.game(gameId) }.collectAsState(initial = null)
    val addPhotos = rememberPhotoAdder(gameId)
    var viewing by remember { mutableStateOf<Int?>(null) }

    val trophyData by remember(gameId) { (context.applicationContext as BacklogApp).trophies.forGame(gameId) }.collectAsState(initial = null)
    val minutesByDay = remember(sessions) { sessions.groupBy { it.day }.mapValues { (_, s) -> s.sumOf { it.minutes } } }
    val trophiesByDay = remember(trophyData) {
        trophyData?.trophies.orEmpty().filter { it.earnedAt != null }.groupBy { millisToDay(it.earnedAt!!) }
    }
    val photosByDay = remember(photos) { photos.groupBy { it.day() } }
    // The timeline is every day with a photo or a trophy, newest first.
    val days = remember(photosByDay, trophiesByDay) { (photosByDay.keys + trophiesByDay.keys).distinct().sortedDescending() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(game?.title.orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            if (days.isEmpty()) {
                item {
                    Text(
                        "Nenhuma foto ainda. Toque em Adicionar fotos e escolha as da sua galeria. Troféus marcados também aparecem aqui, no dia em que você pegou.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(days, key = { it }) { day ->
                val dayPhotos = photosByDay[day].orEmpty()
                val dayTrophies = trophiesByDay[day].orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(dayTitle(day), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        minutesByDay[day]?.let {
                            Text(
                                "${Sessions.formatMinutes(it)} jogadas",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    dayTrophies.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = trophyColor(t.type ?: com.gamesbacklog.core.TrophyType.GOLD), modifier = Modifier.size(18.dp))
                            Text("  ${t.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (dayPhotos.isNotEmpty()) PhotoGrid(dayPhotos, columns = 2) { viewing = photos.indexOf(it) }
                    dayPhotos.mapNotNull { it.caption }.forEach {
                        Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = addPhotos,
            icon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
            text = { Text("Adicionar fotos") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    viewing?.let { start -> PhotoViewer(photos, start) { viewing = null } }
}

/** Full-screen photos, swiping between them, with caption, share and delete. */
@Composable
internal fun PhotoViewer(photos: List<GamePhoto>, start: Int, onDismiss: () -> Unit) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val store = diaryStore()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, photos.lastIndex)) { photos.size }
    var editing by remember { mutableStateOf<GamePhoto?>(null) }
    val current = photos.getOrNull(pager.currentPage.coerceAtMost(photos.lastIndex))

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = photos[page].file,
                    contentDescription = photos[page].caption ?: "Foto do diário",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Fechar", tint = Color.White) }
                Text(
                    "${pager.currentPage + 1} de ${photos.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                current?.let { photo ->
                    IconButton(onClick = { editing = photo }) { Icon(Icons.Rounded.Edit, "Editar legenda", tint = Color.White) }
                    IconButton(onClick = {
                        runCatching {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", photo.file)
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("image/*")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            context.startActivity(Intent.createChooser(send, "Compartilhar foto"))
                        }
                    }) { Icon(Icons.Rounded.Share, "Compartilhar foto", tint = Color.White) }
                    IconButton(onClick = {
                        onDismiss()
                        scope.launch {
                            store.remove(photo)
                            val r = snackbar.showSnackbar("Foto removida do diário", "Desfazer")
                            if (r == SnackbarResult.ActionPerformed) store.restore(photo) else store.purge(photo)
                        }
                    }) { Icon(Icons.Rounded.DeleteOutline, "Remover foto", tint = Color.White) }
                }
            }
            current?.let { photo ->
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) {
                    photo.caption?.let { Text(it, color = Color.White, style = MaterialTheme.typography.bodyLarge) }
                    val at = Instant.ofEpochMilli(photo.takenAt).atZone(ZoneId.systemDefault())
                    Text(
                        "${dayTitle(at.toLocalDate().toEpochDay())} às ${at.format(timeOfDay)}",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }

    editing?.let { photo ->
        var text by remember(photo.id) { mutableStateOf(photo.caption.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Legenda") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Ex.: chegando em Lordran") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { store.setCaption(photo, text) }
                    editing = null
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } },
        )
    }
}

/** "Onde parei": a sticky note on a game in progress. One line when empty, so it never nags. */
@Composable
fun WhereILeftCard(gameId: Long) {
    val store = diaryStore()
    val note by remember(gameId) { store.note(gameId) }.collectAsState(initial = null)
    var editing by remember { mutableStateOf(false) }
    val n = note
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.large,
        color = if (n != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Editar onde parei") { editing = true },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            if (n == null) {
                Text("Onde parei? Toque para anotar (opcional)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column {
                    val day = Instant.ofEpochMilli(n.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                    Text("Onde parei · ${dayTitle(day).replaceFirstChar { it.lowercase() }.let { if (it.first().isDigit()) "em $it" else it }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(n.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
    if (editing) NoteDialog(gameId, n?.text.orEmpty()) { editing = false }
}

/** Edits the "Onde parei" note; saving it empty clears it. */
@Composable
fun NoteDialog(gameId: Long, initial: String, onDismiss: () -> Unit) {
    val store = diaryStore()
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Onde parei?") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Ex.: antes do chefe da ponte, falta a espada") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { scope.launch { store.setNote(gameId, text) }; onDismiss() }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Agora não") } },
    )
}

/**
 * Shown when a session starts and the game has an "Onde parei" note. "Fechar" clears the note
 * (it was read, the session moved on); "Manter" or tapping outside keeps it.
 */
@Composable
fun ResumeNoteDialog(title: String, note: NoteEntity, onClose: (clear: Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onClose(false) },
        icon = { Icon(Icons.Rounded.Edit, null) },
        title = { Text("Onde parei", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text(note.text, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                val day = java.time.Instant.ofEpochMilli(note.updatedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                Text(
                    "Anotado ${dayTitle(day).replaceFirstChar { it.lowercase() }.let { if (it.first().isDigit()) "em $it" else it }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onClose(true) }) { Text("Fechar") } },
        dismissButton = { TextButton(onClick = { onClose(false) }) { Text("Manter nota") } },
    )
}
