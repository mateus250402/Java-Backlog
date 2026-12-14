package com.gamesbacklog.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.MainActivity
import com.gamesbacklog.app.R
import com.gamesbacklog.app.widget.WidgetLinks
import com.gamesbacklog.core.Sessions
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Daily "Jogou hoje?" notification with one-tap durations. Off by default (Ajustes > Sessões de jogo). */
object SessionReminder {
    private const val CHANNEL = "session_reminder"
    private const val NOTIFICATION_ID = 4100
    const val EXTRA_GAME = "game_id"
    const val EXTRA_MINUTES = "minutes"
    private const val ACTION_FIRE = "com.gamesbacklog.app.SESSION_REMINDER"
    private const val ACTION_LOG = "com.gamesbacklog.app.SESSION_LOG"

    /** Durations offered as notification buttons (Android shows at most 3). */
    private val NOTIFICATION_MINUTES = listOf(30, 60, 120)

    fun schedule(context: Context, hour: Int?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = firePending(context)
        alarms.cancel(pending)
        if (hour == null) return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Inexact: no exact-alarm permission needed; a few minutes late is fine for a reminder.
        alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP, at, AlarmManager.INTERVAL_DAY, pending)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun firePending(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, SessionReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Lembrete de sessões", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Pergunta uma vez por dia se você jogou, para registrar o tempo."
                },
            )
        }
    }

    /** Called by the alarm: asks only when a game is in progress and nothing was logged today. */
    suspend fun fire(context: Context) {
        val repo = (context.applicationContext as BacklogApp).repository
        if (!canNotify(context) || repo.playedToday() || repo.timer.first() != null) return
        val playing = repo.games.first().filter { it.playing }
        val game = playing.firstOrNull() ?: return
        ensureChannel(context)

        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java)
                .setAction(WidgetLinks.ACTION_LOG_SESSION)
                .putExtra(WidgetLinks.LOG_SESSION, game.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (playing.size > 1) {
            "Toque em um tempo para registrar, ou abra para escolher entre seus ${playing.size} jogos em andamento."
        } else {
            "Toque em um tempo para somar nas horas jogadas."
        }
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle("Jogou ${game.title} hoje?")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        NOTIFICATION_MINUTES.forEachIndexed { i, minutes ->
            val log = PendingIntent.getBroadcast(
                context, 10 + i,
                Intent(context, SessionReminderReceiver::class.java)
                    .setAction(ACTION_LOG)
                    .putExtra(EXTRA_GAME, game.id)
                    .putExtra(EXTRA_MINUTES, minutes),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, Sessions.formatMinutes(minutes), log)
        }
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }
    }

    suspend fun logFromNotification(context: Context, gameId: Long, minutes: Int) {
        val repo = (context.applicationContext as BacklogApp).repository
        val session = repo.logSession(gameId, minutes)
        val manager = NotificationManagerCompat.from(context)
        if (session == null || !canNotify(context)) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        val title = repo.games.first().firstOrNull { it.id == gameId }?.title.orEmpty()
        ensureChannel(context)
        val done = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle("Sessão registrada")
            .setContentText("${Sessions.formatMinutes(minutes)} em $title")
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(5_000)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, done) }
    }

    fun isLog(intent: Intent) = intent.action == ACTION_LOG

    fun isFire(intent: Intent) = intent.action == ACTION_FIRE
}

class SessionReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when {
                    SessionReminder.isLog(intent) -> {
                        val gameId = intent.getLongExtra(SessionReminder.EXTRA_GAME, -1L)
                        val minutes = intent.getIntExtra(SessionReminder.EXTRA_MINUTES, 0)
                        if (gameId > 0 && minutes > 0) SessionReminder.logFromNotification(context, gameId, minutes)
                    }
                    SessionReminder.isFire(intent) -> SessionReminder.fire(context)
                    // Boot or app update: alarms are cleared, schedule again.
                    else -> {
                        val repo = (context.applicationContext as BacklogApp).repository
                        SessionReminder.schedule(context, repo.sessionReminder.first())
                        PlayTimer.showNotification(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
