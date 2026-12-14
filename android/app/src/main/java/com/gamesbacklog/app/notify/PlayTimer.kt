package com.gamesbacklog.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.MainActivity
import com.gamesbacklog.app.R
import com.gamesbacklog.app.data.RunningTimer
import com.gamesbacklog.app.widget.WidgetLinks
import com.gamesbacklog.core.Sessions
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Começar a jogar agora": a stopwatch kept in settings (no service running), shown as an ongoing
 * notification with a live chronometer. Stopping logs the elapsed time as a session.
 */
object PlayTimer {
    private const val CHANNEL = "play_timer"
    private const val NOTIFICATION_ID = 4200
    private const val ACTION_START = "com.gamesbacklog.app.TIMER_START"
    private const val ACTION_STOP = "com.gamesbacklog.app.TIMER_STOP"
    private const val ACTION_DISCARD = "com.gamesbacklog.app.TIMER_DISCARD"
    private const val EXTRA_GAME = "game_id"

    private fun repo(context: Context) = (context.applicationContext as BacklogApp).repository

    /** Starts timing [gameId]; a stopwatch already running for another game is stopped and saved first. */
    suspend fun start(context: Context, gameId: Long) {
        val current = repo(context).timer.first()
        if (current?.gameId == gameId) return
        if (current != null) stop(context, save = true)
        repo(context).setTimer(RunningTimer(gameId, System.currentTimeMillis()))
        showNotification(context)
    }

    /** Starts the first game in progress (Quick Settings tile, widget with no game id). False when there is none. */
    suspend fun startPlaying(context: Context): Boolean {
        val game = repo(context).games.first().firstOrNull { it.playing } ?: return false
        start(context, game.id)
        return true
    }

    /** Stops the stopwatch; with [save], logs the time (under a minute is dropped). Returns the minutes logged. */
    suspend fun stop(context: Context, save: Boolean): Int {
        val repo = repo(context)
        val timer = repo.timer.first() ?: return 0
        repo.setTimer(null)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        if (!save) return 0
        val minutes = Sessions.timerMinutes(timer.startedAt, System.currentTimeMillis())
        if (minutes < 1) return 0
        val day = Instant.ofEpochMilli(timer.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        repo.logSession(timer.gameId, minutes, day)
        return minutes
    }

    suspend fun toggle(context: Context): String {
        val running = repo(context).timer.first()
        return if (running != null) {
            val title = repo(context).gameTitle(running.gameId).orEmpty()
            val minutes = stop(context, save = true)
            if (minutes > 0) "Registrado: ${Sessions.formatMinutes(minutes)} em $title" else "Menos de 1 minuto: nada registrado"
        } else if (startPlaying(context)) {
            "Cronômetro iniciado"
        } else {
            "Marque um jogo como \"Jogando\" para usar o cronômetro"
        }
    }

    /** Ongoing notification with a chronometer; re-posted after boot or app update while running. */
    suspend fun showNotification(context: Context) {
        val timer = repo(context).timer.first() ?: return
        if (!canNotify(context)) return
        val title = repo(context).gameTitle(timer.gameId) ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Cronômetro de jogo", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Mostra há quanto tempo você está jogando, com o botão Parar."
                    setShowBadge(false)
                },
            )
        }
        val open = PendingIntent.getActivity(
            context, 20,
            Intent(context, MainActivity::class.java)
                .putExtra(WidgetLinks.GAME_ID, timer.gameId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle(title)
            .setContentText("Jogando agora. Pare para registrar a sessão.")
            .setWhen(timer.startedAt)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(open)
            .addAction(0, "Parar e registrar", broadcast(context, ACTION_STOP))
            .addAction(0, "Descartar", broadcast(context, ACTION_DISCARD))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun broadcast(context: Context, action: String, gameId: Long? = null): PendingIntent {
        val intent = Intent(context, PlayTimerReceiver::class.java).setAction(action)
        gameId?.let { intent.putExtra(EXTRA_GAME, it) }
        return PendingIntent.getBroadcast(
            context, (action.hashCode() + (gameId ?: 0L).toInt()), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Intent for the widget: start timing [gameId], or stop when [stop]. */
    fun widgetIntent(context: Context, gameId: Long?, stop: Boolean): Intent =
        Intent(context, PlayTimerReceiver::class.java).apply {
            action = if (stop) ACTION_STOP else ACTION_START
            gameId?.let { putExtra(EXTRA_GAME, it) }
        }

    fun canNotify(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    internal suspend fun handle(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_START -> {
                val id = intent.getLongExtra(EXTRA_GAME, -1L)
                if (id > 0) start(context, id) else toast(context, toggle(context))
            }
            ACTION_STOP -> {
                val title = repo(context).timer.first()?.let { repo(context).gameTitle(it.gameId) }.orEmpty()
                val minutes = stop(context, save = true)
                toast(context, if (minutes > 0) "Registrado: ${Sessions.formatMinutes(minutes)} em $title" else "Menos de 1 minuto: nada registrado")
            }
            ACTION_DISCARD -> stop(context, save = false)
            // Boot or app update: put the running stopwatch notification back.
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> showNotification(context)
        }
    }

    suspend fun toast(context: Context, text: String) = withContext(Dispatchers.Main) {
        Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
    }
}

class PlayTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PlayTimer.handle(context, intent)
            } finally {
                pending.finish()
            }
        }
    }
}
