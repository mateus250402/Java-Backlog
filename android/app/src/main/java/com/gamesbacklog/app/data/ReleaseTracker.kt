package com.gamesbacklog.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.app.MainActivity
import com.gamesbacklog.app.R
import com.gamesbacklog.app.widget.WidgetLinks
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.Release
import com.gamesbacklog.core.ReleaseState
import com.gamesbacklog.core.Releases
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** An awaited game: in the backlog, not finished, release still to come. */
data class Upcoming(val game: Game, val release: Release)

/**
 * Release dates of the backlog's unreleased games, kept in releases.json (a cache of IGDB data, so it needs no
 * Room migration and is rebuilt by the next refresh if lost). Also remembers which launches were already notified.
 */
class ReleaseTracker(private val context: Context) {

    private val file = File(context.filesDir, "releases.json")
    private val lock = Mutex()
    private val state = MutableStateFlow(load())

    private val _releases = MutableStateFlow(state.value.releases.associateBy { it.igdbId })
    val releases: StateFlow<Map<Long, Release>> = _releases.asStateFlow()

    val askedPermission: Boolean get() = state.value.askedPermission

    private fun load(): ReleaseState = if (file.exists()) ReleaseState.decode(file.readText()) else ReleaseState()

    private suspend fun save(transform: (ReleaseState) -> ReleaseState) = lock.withLock {
        withContext(Dispatchers.IO) {
            val next = transform(state.value)
            state.value = next
            _releases.value = next.releases.associateBy { it.igdbId }
            runCatching { file.writeText(next.encode()) }
        }
    }

    suspend fun markPermissionAsked() = save { it.copy(askedPermission = true) }

    /** Upcoming games of this backlog, nearest first. */
    fun upcoming(games: List<Game>, releases: Map<Long, Release>, today: LocalDate = LocalDate.now()): List<Upcoming> {
        val byId = games.filter { !it.played }.mapNotNull { g -> g.igdbId?.let { releases[it] }?.let { Upcoming(g, it) } }
            .filter { Releases.isUpcoming(it.release, today) }
        val order = Releases.sorted(byId.map { it.release }).withIndex().associate { it.value.igdbId to it.index }
        return byId.sortedBy { order[it.release.igdbId] ?: Int.MAX_VALUE }
    }

    /** Asks IGDB for the current dates (they move: delays) and stores the ones still to come. */
    suspend fun refresh(repository: BacklogRepository) {
        val fresh = repository.releaseInfo()
        val today = LocalDate.now()
        save { s ->
            s.copy(
                releases = fresh.filter { Releases.isUpcoming(it, today) },
                // A game delayed after its notification gets a new one on the new day.
                notified = s.notified.filter { id -> fresh.any { it.igdbId == id && Releases.day(it) == today } }.toSet(),
                refreshedAt = System.currentTimeMillis(),
            )
        }
        runCatching { com.gamesbacklog.app.widget.ReleaseWidget().updateAll(context) }
    }

    /** Posts one notification per game launching today that was not announced yet. */
    suspend fun notifyDue(games: List<Game>) {
        val today = LocalDate.now()
        val s = state.value
        val due = Releases.dueToday(s.releases, today, s.notified)
        if (due.isEmpty()) return
        val byIgdb = games.filter { !it.played && it.igdbId != null }.associateBy { it.igdbId!! }
        val posted = due.filter { r -> byIgdb[r.igdbId]?.let { post(it) } == true }.map { it.igdbId }
        if (posted.isNotEmpty()) save { it.copy(notified = it.notified + posted) }
    }

    private fun post(game: Game): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        createChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(WidgetLinks.GAME_ID, game.id)
        val pending = PendingIntent.getActivity(
            context, NOTIFICATION_BASE + game.id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // "Ver trailer" opens the YouTube search for the launch trailer, in the app when installed.
        val trailer = PendingIntent.getActivity(
            context, TRAILER_BASE + game.id.toInt(),
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(trailerUrl(game.title))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_release)
            .setContentTitle("${game.title} chegou")
            .setContentText("Lança hoje. Hora de tirar da fila de espera.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Lança hoje na ${game.platform}. Veja o trailer de lançamento ou abra o jogo para começar a jogar."))
            .addAction(0, "Ver trailer", trailer)
            .addAction(0, "Abrir jogo", pending)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_BASE + game.id.toInt(), notification) }.isSuccess
    }

    companion object {
        private const val CHANNEL = "releases"
        private const val NOTIFICATION_BASE = 40_000
        private const val TRAILER_BASE = 45_000

        fun trailerUrl(title: String) =
            "https://www.youtube.com/results?search_query=" + android.net.Uri.encode("$title launch trailer")
        private const val WORK = "release-check"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Lançamentos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Aviso no dia em que um jogo seu aguardado lança"
                },
            )
        }

        /** Checks once a day: refreshes dates from IGDB and notifies launches of the day. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReleaseWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

class ReleaseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as BacklogApp
        // Without network or keys the stored dates still serve the notification.
        runCatching { app.releases.refresh(app.repository) }
        runCatching { app.releases.notifyDue(app.repository.allGames()) }
        // The countdown changes with the day.
        runCatching { com.gamesbacklog.app.widget.ReleaseWidget().updateAll(applicationContext) }
        return Result.success()
    }
}
