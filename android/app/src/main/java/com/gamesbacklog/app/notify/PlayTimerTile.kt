package com.gamesbacklog.app.notify

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quick Settings tile: starts the stopwatch for the game in progress, or stops and logs it. */
class PlayTimerTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val repo get() = (application as BacklogApp).repository

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { render() }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val message = withContext(Dispatchers.IO) { PlayTimer.toggle(this@PlayTimerTile) }
            PlayTimer.toast(this@PlayTimerTile, message)
            render()
        }
    }

    private suspend fun render() {
        val tile = qsTile ?: return
        val timer = repo.timer.first()
        val playing = repo.games.first().firstOrNull { it.playing }
        val title = timer?.let { repo.gameTitle(it.gameId) }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_session)
        tile.label = if (timer != null) "Parar sessão" else "Começar a jogar"
        tile.state = when {
            timer != null -> Tile.STATE_ACTIVE
            playing != null -> Tile.STATE_INACTIVE
            else -> Tile.STATE_UNAVAILABLE
        }
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = title ?: playing?.title ?: "Nenhum jogo em andamento"
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
