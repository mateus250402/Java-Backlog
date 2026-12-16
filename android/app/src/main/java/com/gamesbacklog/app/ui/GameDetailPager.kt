package com.gamesbacklog.app.ui

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.gamesbacklog.core.Game

/**
 * The list a game was opened from (Backlog with its filters and order, Em breve...), so the detail
 * screen can swipe to the previous/next game. A screen sets it right before opening a game; the
 * detail screen takes it once, so a game opened from anywhere else shows on its own.
 */
object GameBrowse {
    private var pending: List<Long> = emptyList()

    fun set(ids: List<Long>) { pending = ids }

    fun take(id: Long): List<Long> {
        val ids = pending
        pending = emptyList()
        return if (id in ids) ids else listOf(id)
    }
}

@Composable
fun GameDetailPager(
    startId: Long,
    onBack: () -> Unit,
    onDelete: (Game) -> Unit,
    onSaved: () -> Unit,
    onOpenDiary: (Long) -> Unit,
    onOpenTrophies: (Long) -> Unit,
) {
    val ids = rememberSaveable { GameBrowse.take(startId).toLongArray() }
    val pager = rememberPagerState(initialPage = ids.indexOf(startId).coerceAtLeast(0)) { ids.size }
    // Games with unsaved edits: swiping away from one would lose them, so the swipe stays off there.
    var dirty by remember { mutableStateOf(emptySet<Long>()) }
    val currentId = ids.getOrElse(pager.currentPage) { startId }

    HorizontalPager(
        state = pager,
        key = { ids[it] },
        userScrollEnabled = ids.size > 1 && currentId !in dirty,
    ) { page ->
        val id = ids[page]
        GameDetailScreen(
            id = id,
            onBack = onBack,
            onDelete = onDelete,
            onSaved = onSaved,
            onOpenDiary = { onOpenDiary(id) },
            onOpenTrophies = { onOpenTrophies(id) },
            onChangedChange = { changed -> dirty = if (changed) dirty + id else dirty - id },
        )
    }
}
