package com.gamesbacklog.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.request.crossfade
import com.gamesbacklog.app.data.AppDatabase
import com.gamesbacklog.app.data.AutoBackup
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.app.data.CrashLog
import com.gamesbacklog.app.data.DiaryStore
import com.gamesbacklog.app.data.TrophyStore
import com.gamesbacklog.app.data.PsnStore
import com.gamesbacklog.app.data.AccountImporter
import com.gamesbacklog.app.data.ReleaseTracker
import com.gamesbacklog.app.data.SettingsStore
import com.gamesbacklog.app.data.Updater
import com.gamesbacklog.app.notify.PlayTimer
import com.gamesbacklog.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class BacklogApp : Application(), SingletonImageLoader.Factory {

    lateinit var repository: BacklogRepository
        private set

    lateinit var diary: DiaryStore
        private set

    lateinit var trophies: TrophyStore
        private set

    lateinit var psn: PsnStore
        private set

    val updater by lazy { Updater(this) }

    val releases by lazy { ReleaseTracker(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        val db = AppDatabase.create(this)
        repository = BacklogRepository(db.gameDao(), SettingsStore(this), db.sessionDao(), db.collectionDao())
        diary = DiaryStore(this, db.photoDao())
        psn = PsnStore(this)
        trophies = TrophyStore(this, db.trophyDao(), psn)
        appScope.launch { runCatching { AutoBackup.onAppStart(this@BacklogApp) } }
        appScope.launch {
            repository.timer.collect {
                runCatching { Widgets.refreshAll(this@BacklogApp) }
                if (it != null) runCatching { PlayTimer.showNotification(this@BacklogApp) }
            }
        }
        cancelLegacyReminder()
        appScope.launch {
            repository.games.drop(1).debounce(1_000).collect {
                runCatching { Widgets.refreshAll(this@BacklogApp) }
            }
        }
        // Time to beat and release date for games added before they existed (or while offline).
        appScope.launch {
            kotlinx.coroutines.delay(4_000)
            // Duplicates from the account import become one entry first, so the update sees the final list.
            runCatching { AccountImporter(repository, psn, trophies).cleanUpImported() }
            repository.startBackfill()
            // Trophy lists for games in progress, found by themselves.
            kotlinx.coroutines.delay(6_000)
            runCatching { trophies.autoFindMissing(repository.allGames(), repository) }
            runCatching { AccountImporter(repository, psn, trophies).fixImportedOnce(db.trophyDao()) }
            runCatching { AccountImporter(repository, psn, trophies).fixTrophyNamesOnce() }
        }
        // Awaited games: daily check (dates + launch-day notification), plus a check when the backlog
        // gains a game that may be unreleased.
        ReleaseTracker.createChannel(this)
        ReleaseTracker.schedule(this)
        appScope.launch {
            var checked: Set<Long>? = null
            repository.games.debounce(2_000).collect { games ->
                val ids = repository.releaseCandidates(games)
                if (ids != checked) {
                    checked = ids
                    runCatching { releases.refresh(repository) }
                    runCatching { releases.notifyDue(games) }
                }
            }
        }
    }

    // Covers live in filesDir so they survive cache clears and work offline.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(filesDir.resolve("covers").toOkioPath())
                    .maxSizeBytes(300L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()

    /** The daily "Jogou hoje?" reminder was removed; drop its alarm on phones that had it on. */
    private fun cancelLegacyReminder() = runCatching {
        val intent = android.content.Intent()
            .setComponent(android.content.ComponentName(this, "com.gamesbacklog.app.notify.SessionReminderReceiver"))
            .setAction("com.gamesbacklog.app.SESSION_REMINDER")
        val pending = android.app.PendingIntent.getBroadcast(
            this, 0, intent, android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE,
        ) ?: return@runCatching
        getSystemService(android.app.AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }
}
