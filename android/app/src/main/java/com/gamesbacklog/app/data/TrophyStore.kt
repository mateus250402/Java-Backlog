package com.gamesbacklog.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.gamesbacklog.core.TrophyDef
import com.gamesbacklog.core.TrophyList
import com.gamesbacklog.core.TrophyType
import com.gamesbacklog.core.Trophies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** The trophy list chosen for a game. No foreign key, like sessions: "Desfazer" on a deleted game keeps it. */
@Entity(tableName = "trophy_lists")
data class TrophyListEntity(
    @PrimaryKey @ColumnInfo(name = "game_id") val gameId: Long,
    val url: String,
    val title: String,
    val platform: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
) {
    companion object {
        const val CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS `trophy_lists` (`game_id` INTEGER NOT NULL, `url` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `platform` TEXT NOT NULL, `fetched_at` INTEGER NOT NULL, PRIMARY KEY(`game_id`))"
    }
}

@Entity(tableName = "trophies", indices = [Index("game_id")])
data class TrophyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "game_id") val gameId: Long,
    val position: Int,
    val name: String,
    val description: String,
    @ColumnInfo(name = "icon_url") val iconUrl: String?,
    val type: String?,
    val rarity: Double?,
    @ColumnInfo(name = "earned_at") val earnedAt: Long? = null,
) {
    companion object {
        const val CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS `trophies` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `game_id` INTEGER NOT NULL, " +
                "`position` INTEGER NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `icon_url` TEXT, " +
                "`type` TEXT, `rarity` REAL, `earned_at` INTEGER)"
        const val INDEX_SQL = "CREATE INDEX IF NOT EXISTS `index_trophies_game_id` ON `trophies` (`game_id`)"
    }
}

data class Trophy(
    val id: Long,
    val name: String,
    val description: String,
    val iconUrl: String?,
    val type: TrophyType?,
    val rarity: Double?,
    /** When it was marked as earned (epoch millis); null while missing. */
    val earnedAt: Long?,
    val gameId: Long = 0,
) {
    val earned: Boolean get() = earnedAt != null
}

data class GameTrophies(val list: TrophyListEntity, val trophies: List<Trophy>) {
    val earned: Int get() = trophies.count { it.earned }
    val total: Int get() = trophies.size
    val percent: Int get() = if (total == 0) 0 else earned * 100 / total
    fun count(type: TrophyType) = trophies.count { it.type == type }
    fun earned(type: TrophyType) = trophies.count { it.type == type && it.earned }
    val complete: Boolean get() = total > 0 && earned == total
}

@Dao
interface TrophyDao {
    @Query("SELECT * FROM trophy_lists WHERE game_id = :gameId")
    fun observeList(gameId: Long): Flow<TrophyListEntity?>

    @Query("SELECT * FROM trophies WHERE game_id = :gameId ORDER BY position")
    fun observeTrophies(gameId: Long): Flow<List<TrophyEntity>>

    @Query("SELECT game_id FROM trophy_lists")
    suspend fun gamesWithList(): List<Long>

    @Query("SELECT * FROM trophy_lists")
    suspend fun allLists(): List<TrophyListEntity>

    @Query("SELECT * FROM trophies WHERE earned_at IS NOT NULL AND game_id IN (SELECT id FROM games) ORDER BY earned_at DESC")
    fun observeEarned(): Flow<List<TrophyEntity>>

    @Query("SELECT * FROM trophies WHERE game_id = :gameId ORDER BY position")
    suspend fun trophies(gameId: Long): List<TrophyEntity>

    @Query("SELECT * FROM trophies WHERE game_id IN (SELECT id FROM games)")
    fun observeAll(): Flow<List<TrophyEntity>>

    @Query("SELECT * FROM trophies WHERE earned_at IS NOT NULL")
    suspend fun allEarned(): List<TrophyEntity>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun putList(list: TrophyListEntity)

    @Insert
    suspend fun insertTrophies(trophies: List<TrophyEntity>)

    @Query("DELETE FROM trophies WHERE game_id = :gameId")
    suspend fun clearTrophies(gameId: Long)

    @Query("DELETE FROM trophy_lists WHERE game_id = :gameId")
    suspend fun clearList(gameId: Long)

    @Query("UPDATE trophies SET earned_at = :earnedAt WHERE id = :id")
    suspend fun setEarned(id: Long, earnedAt: Long?)

    @Query("UPDATE trophies SET earned_at = :earnedAt WHERE game_id = :gameId AND earned_at IS NULL")
    suspend fun earnAll(gameId: Long, earnedAt: Long)

    /** Replaces the list, keeping what was already marked (matched by name). */
    @Transaction
    suspend fun replace(list: TrophyListEntity, trophies: List<TrophyEntity>) {
        val marked = trophies(list.gameId).filter { it.earnedAt != null }.associate { it.name.lowercase() to it.earnedAt }
        clearTrophies(list.gameId)
        putList(list)
        insertTrophies(trophies.map { it.copy(earnedAt = marked[it.name.lowercase()]) })
    }

    @Transaction
    suspend fun remove(gameId: Long) {
        clearTrophies(gameId)
        clearList(gameId)
    }
}

/** Where a game's list came from, kept in [TrophyListEntity.platform]. */
private const val SOURCE_STEAM = "Steam"
/** A PlayStation game whose list comes from its Steam version: same trophies, plus a platinum added here. */
private const val SOURCE_STEAM_FOR_PS = "Lista da versão Steam"

val TROPHY_PLATFORMS = setOf("PlayStation", "PC", "Xbox")

class TrophyStore(private val context: android.content.Context, private val dao: TrophyDao, private val psn: PsnStore) {
    /** Plain request first; when a site blocks it (Cloudflare), the same URL through a hidden WebView. */
    private fun http(url: String): String = try {
        Trophies.get(url)
    } catch (e: com.gamesbacklog.core.TrophyException) {
        if (e.status?.let { it in setOf(403, 429, 503) } != true) throw e
        kotlinx.coroutines.runBlocking { BrowserFetch.get(context, url) }
            ?: throw com.gamesbacklog.core.TrophyException("O site da lista bloqueou a busca. Tente de novo em instantes.")
    }

    fun forGame(gameId: Long): Flow<GameTrophies?> =
        kotlinx.coroutines.flow.combine(dao.observeList(gameId), dao.observeTrophies(gameId)) { list, rows ->
            list?.let { GameTrophies(it, rows.map(::toTrophy)) }
        }

    /** Every marked trophy of games still in the list (stats). */
    val earned: Flow<List<Trophy>> = dao.observeEarned().map { rows -> rows.map(::toTrophy) }

    /** Every trophy of every list of games still in the list, earned or not (platinum hunter). */
    val all: Flow<List<Trophy>> = dao.observeAll().map { rows -> rows.map(::toTrophy) }

    private val tried = java.util.concurrent.ConcurrentHashMap<Long, Long>()

    /**
     * Finds and saves the game's list with no questions: its Steam version first (IGDB knows the
     * store link; PlayStation games get the same list plus a platinum), then, for PlayStation
     * exclusives, the closest Exophase list. Returns false when nothing was found; tries again
     * only after an hour unless [force].
     */
    suspend fun autoFind(game: com.gamesbacklog.core.Game, repo: BacklogRepository, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && (tried[game.id] ?: 0L) > now - 3_600_000) return@withContext false
        tried[game.id] = now
        val ps = game.platform == "PlayStation"
        // PSN first (the real list, types and all, found through the user's or a friend's games);
        // PC keeps Steam, where its achievements live.
        if (game.platform != "PC") {
            val hit = runCatching { psn.find(game.title) }.getOrNull()
            if (hit != null && runCatching { load(game.id, PsnStore.url(hit), hit.title.name, "PSN · ${hit.title.platform}") }.isSuccess) {
                return@withContext true
            }
        }
        val appId = runCatching { repo.steamAppId(game) }.getOrNull()
        if (appId != null && runCatching { load(game.id, Trophies.steamUrl(appId), game.title, if (ps) SOURCE_STEAM_FOR_PS else SOURCE_STEAM) }.isSuccess) {
            return@withContext true
        }
        if (game.platform == "PC" && appId == null) return@withContext false
        val list = runCatching { Trophies.search(game.title, game.platform, ::http) }.getOrNull()?.firstOrNull { it.total > 0 }
            ?: return@withContext false
        runCatching { choose(game.id, list) }.isSuccess
    }

    /**
     * Background pass at app start: games in progress that still have no list, and, once signed in to
     * PSN, games whose list came from Steam or Exophase move to the PSN list when it exists.
     */
    suspend fun autoFindMissing(games: List<com.gamesbacklog.core.Game>, repo: BacklogRepository) = withContext(Dispatchers.IO) {
        val have = dao.gamesWithList().toSet()
        games.filter { it.playing && it.platform in TROPHY_PLATFORMS && it.id !in have }.forEach { runCatching { autoFind(it, repo) } }
        upgradeToPsn(games)
        syncAll(games, repo)
    }

    /** Swaps non-PSN lists of non-PC games for the PSN list when PSN has one; marks are kept by name. */
    private suspend fun upgradeToPsn(games: List<com.gamesbacklog.core.Game>) {
        if (!psn.signedIn.first()) return
        val lists = dao.allLists().associateBy { it.gameId }
        games.filter { g -> g.platform != "PC" && lists[g.id]?.let { !it.url.startsWith("psn:") } == true }.forEach { g ->
            val hit = runCatching { psn.find(g.title) }.getOrNull() ?: return@forEach
            runCatching { load(g.id, PsnStore.url(hit), hit.title.name, "PSN · ${hit.title.platform}") }
        }
    }

    /**
     * Right after signing in to PSN: PlayStation games in progress with no list, and those using the
     * Steam stand-in, get their real PSN list (marks are kept by name).
     */
    suspend fun afterPsnSignIn(games: List<com.gamesbacklog.core.Game>, repo: BacklogRepository) = withContext(Dispatchers.IO) {
        tried.clear()
        val lists = dao.allLists().associateBy { it.gameId }
        games.filter { g -> g.platform != "PC" && lists[g.id] == null && g.playing }
            .forEach { runCatching { autoFind(it, repo, force = true) } }
        upgradeToPsn(games)
    }

    /**
     * Manual search: PSN lists (yours first, marked "você jogou"). Exophase only when PSN has nothing,
     * since its pages are often blocked and would fail to load.
     */
    suspend fun search(title: String, game: com.gamesbacklog.core.Game, repo: BacklogRepository): List<TrophyList> = withContext(Dispatchers.IO) {
        val platform = game.platform
        val fromPsn = if (platform == "PC") emptyList() else runCatching { psn.search(title) }.getOrDefault(emptyList()).map {
            val mine = if (it.accountId == "me") " · você jogou" else ""
            TrophyList(it.title.name, listOf("PSN · ${it.title.platform}$mine"), "psn", PsnStore.url(it), it.title.total, it.title.iconUrl)
        }
        if (fromPsn.isNotEmpty()) return@withContext fromPsn
        // The Steam version (IGDB knows its store link) works with no key and is never blocked: offer it first.
        val steam = runCatching { repo.steamAppId(game) }.getOrNull()?.let { appId ->
            val total = runCatching { Trophies.fetchSteam(appId, ::http).size }.getOrNull() ?: return@let null
            TrophyList(game.title, listOf(if (platform == "PC") SOURCE_STEAM else SOURCE_STEAM_FOR_PS), "steam", Trophies.steamUrl(appId), total, null)
        }
        val exophase = runCatching { Trophies.search(title, platform, ::http) }
        if (steam == null) exophase.getOrThrow() else listOf(steam) + exophase.getOrDefault(emptyList())
    }

    /** Downloads [list] and makes it the game's list; marks already made on the old list are kept. */
    suspend fun choose(gameId: Long, list: TrophyList) =
        load(gameId, list.url, list.title, list.platforms.joinToString(" / ").removeSuffix(" · você jogou"))

    suspend fun refresh(current: TrophyListEntity) = load(current.gameId, current.url, current.title, current.platform)

    private suspend fun load(gameId: Long, url: String, title: String, platform: String) = withContext(Dispatchers.IO) {
        val steamApp = Regex("""steamcommunity\.com/stats/(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
        val psnHit = PsnStore.fromUrl(url)
        var defs = when {
            psnHit != null -> psn.trophies(psnHit)
            steamApp != null -> Trophies.fetchSteam(steamApp, ::http)
            else -> Trophies.fetch(url, ::http)
        }
        if (platform == SOURCE_STEAM_FOR_PS && defs.none { it.type == TrophyType.PLATINUM }) {
            defs = listOf(TrophyDef("Platina", "Conquiste todos os outros troféus", null, TrophyType.PLATINUM, null)) + defs
        }
        dao.replace(
            TrophyListEntity(gameId, url, title, platform, System.currentTimeMillis()),
            defs.mapIndexed { i, d -> d.toEntity(gameId, i) },
        )
        runCatching { syncEarned(gameId) }
    }

    /**
     * Marks what the user already earned online: PSN lists from the signed-in account, Steam lists from
     * the public Steam profile. Only adds marks; never removes one. Marks made by hand get the real,
     * earlier date from the account. Returns how many were newly marked.
     */
    suspend fun syncEarned(gameId: Long): Int = withContext(Dispatchers.IO) {
        val list = dao.allLists().firstOrNull { it.gameId == gameId } ?: return@withContext 0
        val earned: Map<String, Long> = PsnStore.fromUrl(list.url)?.let { psn.earned(it) }
            ?: Regex("""steamcommunity\.com/stats/(\d+)""").find(list.url)?.groupValues?.get(1)?.toLongOrNull()?.let { app ->
                val base = psn.steamProfile.first() ?: return@let emptyMap()
                Trophies.parseSteamEarned(Trophies.get(Trophies.steamUserUrl(base, app)))
            }
            ?: emptyMap()
        if (earned.isEmpty()) return@withContext 0
        val rows = dao.trophies(gameId)
        var n = 0
        rows.forEach { r ->
            val online = earned[r.name.lowercase()] ?: return@forEach
            when {
                r.earnedAt == null -> { dao.setEarned(r.id, online); n++ }
                // Marked by hand (or by setting the status) after it was really earned online: the
                // online date is the real one. Never moves a date later.
                online < r.earnedAt -> dao.setEarned(r.id, online)
            }
        }
        // Lists without a platinum of their own (Steam stand-in): it follows once all others are earned.
        val after = dao.trophies(gameId)
        val platinum = after.firstOrNull { it.type == TrophyType.PLATINUM.name }
        if (platinum != null && platinum.earnedAt == null && after.filter { it.id != platinum.id }.all { it.earnedAt != null }) {
            dao.setEarned(platinum.id, after.mapNotNull { it.earnedAt }.maxOrNull() ?: System.currentTimeMillis()); n++
        }
        n
    }

    /**
     * [syncEarned] for every game with a list; returns the total newly marked. With [games], PC games
     * without a list first get their Steam list when a Steam profile is set, so unlocked achievements
     * show up even for games that weren't marked as "jogando".
     */
    suspend fun syncAll(games: List<com.gamesbacklog.core.Game> = emptyList(), repo: BacklogRepository? = null): Int = withContext(Dispatchers.IO) {
        if (repo != null && psn.steamProfile.first() != null) {
            val have = dao.gamesWithList().toSet()
            games.filter { it.platform == "PC" && it.id !in have }.forEach { g ->
                val app = runCatching { repo.steamAppId(g) }.getOrNull() ?: return@forEach
                runCatching { load(g.id, Trophies.steamUrl(app), g.title, SOURCE_STEAM) }
            }
        }
        dao.gamesWithList().sumOf { runCatching { syncEarned(it) }.getOrDefault(0) }
    }

    /** Marks or unmarks; the platinum follows by itself once every other trophy is marked. */
    suspend fun setEarned(trophy: Trophy, earned: Boolean, gameId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.setEarned(trophy.id, if (earned) now else null)
        val rows = dao.trophies(gameId)
        val platinum = rows.firstOrNull { it.type == TrophyType.PLATINUM.name } ?: return@withContext
        val othersDone = rows.filter { it.id != platinum.id }.all { it.earnedAt != null }
        if (othersDone && platinum.earnedAt == null) dao.setEarned(platinum.id, now)
        if (!othersDone && platinum.earnedAt != null && !earned && trophy.id != platinum.id) dao.setEarned(platinum.id, null)
    }

    suspend fun earnAll(gameId: Long) = dao.earnAll(gameId, System.currentTimeMillis())

    suspend fun remove(gameId: Long) = dao.remove(gameId)

    private fun TrophyDef.toEntity(gameId: Long, position: Int) =
        TrophyEntity(gameId = gameId, position = position, name = name, description = description, iconUrl = iconUrl, type = type?.name, rarity = rarity)

    private fun toTrophy(e: TrophyEntity) = Trophy(
        e.id, e.name, e.description, e.iconUrl,
        e.type?.let { t -> runCatching { TrophyType.valueOf(t) }.getOrNull() },
        e.rarity, e.earnedAt, e.gameId,
    )
}
