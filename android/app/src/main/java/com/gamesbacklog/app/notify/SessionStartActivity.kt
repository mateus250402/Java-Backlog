package com.gamesbacklog.app.notify

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.data.NoteEntity
import com.gamesbacklog.app.ui.BacklogTheme
import com.gamesbacklog.app.ui.ResumeNoteDialog
import com.gamesbacklog.app.ui.SpecialTheme
import com.gamesbacklog.app.ui.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Widget "▶": starts the stopwatch and, if the game has an "Onde parei" note, shows it over the
 * home screen. Transparent and gone right away when there is no note, so the widget stays one tap.
 */
class SessionStartActivity : ComponentActivity() {
    private val shown = mutableStateOf<Pair<String, NoteEntity>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as BacklogApp
        val gameId = intent.getLongExtra(EXTRA_GAME, -1L)
        setContent {
            val modeName by app.repository.themeMode.collectAsState(initial = ThemeMode.SYSTEM.name)
            val specialId by app.repository.specialTheme.collectAsState(initial = "")
            val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
            BacklogTheme(mode, SpecialTheme.fromId(specialId)) {
                shown.value?.let { (title, note) ->
                    ResumeNoteDialog(title, note) { clear ->
                        shown.value = null
                        lifecycleScope.launch {
                            if (clear) app.diary.setNote(note.gameId, "")
                            finish()
                        }
                    }
                }
            }
        }
        if (savedInstanceState != null) return
        lifecycleScope.launch {
            val id = if (gameId > 0) {
                PlayTimer.start(this@SessionStartActivity, gameId)
                gameId
            } else if (PlayTimer.startPlaying(this@SessionStartActivity)) {
                app.repository.timer.first()?.gameId
            } else {
                PlayTimer.toast(this@SessionStartActivity, "Marque um jogo como \"Jogando\" para usar o cronômetro")
                null
            }
            val note = id?.let { app.diary.note(it).first() }
            if (id == null || note == null) {
                if (id != null) PlayTimer.toast(this@SessionStartActivity, "Cronômetro iniciado")
                finish()
            } else {
                shown.value = app.repository.gameTitle(id).orEmpty() to note
            }
        }
    }

    companion object {
        private const val EXTRA_GAME = "game_id"

        fun intent(context: Context, gameId: Long?): Intent =
            Intent(context, SessionStartActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .apply { gameId?.let { putExtra(EXTRA_GAME, it) } }
    }
}
