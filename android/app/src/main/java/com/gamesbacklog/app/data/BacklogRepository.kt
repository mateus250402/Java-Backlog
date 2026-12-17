package com.gamesbacklog.app.data

import com.gamesbacklog.core.Backup
import com.gamesbacklog.core.BackupSession
import com.gamesbacklog.core.Compare
import com.gamesbacklog.core.NO_RELEASE_DATE
import com.gamesbacklog.core.NamedQuery
import com.gamesbacklog.core.Comparison
import com.gamesbacklog.core.CollectionRules
import com.gamesbacklog.core.Franchises
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameRef
import com.gamesbacklog.core.GameIdentity
import com.gamesbacklog.core.GameCollection
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.IgdbClient
import com.gamesbacklog.core.IgdbException
import com.gamesbacklog.core.IgdbQueries
import com.gamesbacklog.core.ImportMerge
import com.gamesbacklog.core.ImportPlan
import com.gamesbacklog.core.PlaySession
import com.gamesbacklog.core.RecommendationResult
import com.gamesbacklog.core.Release
import com.gamesbacklog.core.Releases
import com.gamesbacklog.core.RecommendationSources
import com.gamesbacklog.core.Recommender
import com.gamesbacklog.core.SharedGame
import com.gamesbacklog.core.Sessions
import java.time.LocalDate
import kotlin.random.Random
import com.gamesbacklog.core.HltbClient
import com.gamesbacklog.core.HltbRateLimited
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BacklogRepository(
    private val dao: GameDao,
    private val settings: SettingsStore,
    private val sessionDao: SessionDao,
    private val collectionDao: CollectionDao,
) {
    private var client: IgdbClient? = null

    val games: Flow<List<Game>> = dao.observeAll().map { list -> list.map { it.toGame() } }

    fun game(id: Long): Flow<Game?> = dao.observe(id).map { it?.toGame() }

    val collections: Flow<List<GameCollection>> =
        combine(collectionDao.observeAll(), collectionDao.observeMembers()) { list, members ->
            val byCollection = members.groupBy({ it.collectionId }, { it.gameId })
            list.map { GameCollection(it.id, it.name, byCollection[it.id].orEmpty().toSet()) }
        }

    suspend fun createCollection(name: String, gameIds: Set<Long> = emptySet()): Long {
        val id = collectionDao.insert(CollectionEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
        if (gameIds.isNotEmpty()) collectionDao.add(gameIds.map { CollectionGameEntity(id, it) })
        return id
    }

    suspend fun renameCollection(id: Long, name: String) = collectionDao.rename(id, name.trim())

    suspend fun deleteCollection(id: Long) = collectionDao.delete(id)

    suspend fun setCollectionGames(id: Long, gameIds: Set<Long>) = collectionDao.setGames(id, gameIds)

    suspend fun setInCollection(collectionId: Long, gameId: Long, inside: Boolean) =
        if (inside) collectionDao.add(listOf(CollectionGameEntity(collectionId, gameId)))
        else collectionDao.remove(collectionId, gameId)

    private suspend fun currentCollections(): List<GameCollection> {
        val byCollection = collectionDao.members().groupBy({ it.collectionId }, { it.gameId })
        return collectionDao.all().map { GameCollection(it.id, it.name, byCollection[it.id].orEmpty().toSet()) }
    }

    val credentials: Flow<IgdbCredentials> = settings.credentials

    val themeMode: Flow<String> = settings.themeMode

    suspend fun setThemeMode(mode: String) = settings.setThemeMode(mode)

    val specialTheme: Flow<String> = settings.specialTheme

    suspend fun setSpecialTheme(id: String) = settings.setSpecialTheme(id)

    val themedCards: Flow<Boolean> = settings.themedCards

    suspend fun setThemedCards(enabled: Boolean) = settings.setThemedCards(enabled)

    val tutorialSeen: Flow<Set<String>> = settings.tutorialSeen

    val tutorialOff: Flow<Boolean> = settings.tutorialOff

    suspend fun markTutorialSeen(screen: String) = settings.markTutorialSeen(screen)

    suspend fun setTutorialOff(off: Boolean) = settings.setTutorialOff(off)

    suspend fun resetTutorial() = settings.resetTutorial()

    private suspend fun igdb(): IgdbClient {
        val creds = settings.current()
        if (!creds.isComplete) throw IgdbException("Configure as chaves da API da Twitch em ⚙️ Ajustes.")
        val cached = client
        if (cached != null && cached.isConfigured) return cached
        return IgdbClient(creds.clientId, creds.clientSecret).also { client = it }
    }

    suspend fun saveCredentials(creds: IgdbCredentials) = withContext(Dispatchers.IO) {
        val candidate = IgdbClient(creds.clientId.trim(), creds.clientSecret.trim())
        candidate.authenticate()
        settings.save(IgdbCredentials(creds.clientId.trim(), creds.clientSecret.trim()))
        client = candidate
    }

    suspend fun search(name: String): List<GameResult> = withContext(Dispatchers.IO) { igdb().search(name) }

    suspend fun info(game: Game): GameResult? = withContext(Dispatchers.IO) { matchFor(game) }

    /** The game's Steam app id, from IGDB's store links; null when it is not on Steam. */
    suspend fun steamAppId(game: Game): Long? = withContext(Dispatchers.IO) {
        val c = igdb()
        val id = game.igdbId?.takeIf { it > 0 } ?: matchFor(game, c)?.id ?: return@withContext null
        com.gamesbacklog.core.Trophies.steamAppId(
            c.raw("fields uid, url; where game = $id; limit 50;", "https://api.igdb.com/v4/external_games"),
        )
    }

    private suspend fun matchFor(game: Game, client: IgdbClient? = null): GameResult? {
        val c = client ?: igdb()
        game.igdbId?.takeIf { it > 0 }?.let { id -> c.query(IgdbQueries.byId(id)).firstOrNull()?.let { return it } }
        return IgdbQueries.bestMatch(c.search(game.title), game.title, game.coverUrl, game.platform)
    }

    /** IGDB data for a game a friend shared: exact by id when the link has one, else by name. */
    suspend fun sharedInfo(shared: SharedGame): GameResult? = withContext(Dispatchers.IO) {
        val client = igdb()
        shared.igdbId?.let { id -> client.query(IgdbQueries.byId(id)).firstOrNull()?.let { return@withContext it } }
        if (shared.name.isBlank()) null else IgdbQueries.bestMatch(client.search(shared.name), shared.name)
    }

    /** Time to beat (hours) of a game outside the backlog: IGDB, else HowLongToBeat; null when unknown. */
    /** IGDB "completionist" hours by IGDB id (platinum hunter); empty without keys or network. */
    suspend fun completionHours(igdbIds: Collection<Long>): Map<Long, Double> = withContext(Dispatchers.IO) {
        if (igdbIds.isEmpty()) return@withContext emptyMap()
        val client = runCatching { igdb() }.getOrNull() ?: return@withContext emptyMap()
        igdbIds.chunked(400).flatMap { ids ->
            runCatching { client.timeToBeat(ids) }.getOrNull().orEmpty()
                .mapNotNull { (id, t) -> (t.completely ?: t.normally)?.takeIf { it > 0 }?.let { id to it } }
        }.toMap()
    }

    suspend fun timeToBeatOf(info: GameResult): Double? = withContext(Dispatchers.IO) {
        val ttb = info.id?.let { id -> runCatching { igdb().timeToBeat(listOf(id)) }.getOrNull() }
        resolveTimeToBeat(info.id?.let { ttb?.get(it)?.main }, ttb != null, info.name).value?.takeIf { it > 0.0 }
    }

    /**
     * The game in this backlog with this IGDB id, else with any of these titles (case, accents and symbols
     * ignored) and no other IGDB id: a link to God of War (2018) must not open God of War (2005).
     */
    suspend fun findOwned(igdbId: Long?, vararg titles: String?): Game? = withContext(Dispatchers.IO) {
        val index = GameIdentity.Index(dao.all().map { it.toGame() })
        val id = igdbId?.takeIf { it > 0 }
        val refs = titles.filterNotNull().filter { it.isNotBlank() }.map { GameRef(it, id) }
            .ifEmpty { listOfNotNull(id?.let { GameRef("", it) }) }
        refs.firstNotNullOfOrNull { index.find(it).firstOrNull() }
    }

    suspend fun add(game: Game) = withContext(Dispatchers.IO) {
        val stamped = game.copy(addedAt = game.addedAt ?: System.currentTimeMillis())
        val lookup = runCatching { matchFor(game) }
        val match = lookup.getOrNull()
        val id = match?.id
        val igdbTtb = if (id != null) runCatching { igdb().timeToBeat(listOf(id)) }.getOrNull() else emptyMap()
        val enriched = stamped.copy(
            genres = match?.genres?.joinToString(","),
            themes = match?.themes?.joinToString(","),
            // null = IGDB not reached: the background update tries again later.
            igdbId = id ?: if (lookup.isSuccess) 0L else null,
            timeToBeat = resolveTimeToBeat(id?.let { igdbTtb?.get(it)?.main }, igdbTtb != null, match?.name ?: game.title).value,
            releaseDate = match?.let { it.releaseDate ?: NO_RELEASE_DATE },
            franchise = when {
                id != null -> runCatching { Franchises.parse(igdb().raw(Franchises.query(listOf(id))))[id] }.getOrNull()
                lookup.isSuccess -> ""
                else -> null
            },
        )
        dao.insert(GameEntity.from(enriched))
    }

    private val hltb = HltbClient()

    private class Resolved(val value: Double?, val error: String?)

    /**
     * IGDB first, HowLongToBeat as fallback. 0.0 = both answered and neither knows the game;
     * null = a source could not be reached, so it is tried again later.
     */
    private fun resolveTimeToBeat(igdbHours: Double?, igdbAnswered: Boolean, name: String): Resolved {
        if (igdbHours != null && igdbHours > 0) return Resolved(igdbHours, null)
        // HowLongToBeat down or changed: stop asking for the rest of this run.
        if (hltbFailures >= 3 || hltbLimited) return Resolved(null, null)
        var h = runCatching { hltb.mainHours(name) }
        if (h.exceptionOrNull() is HltbRateLimited) {
            // Too many requests: wait a bit once, then leave the rest for the next run.
            Thread.sleep(15_000)
            h = runCatching { hltb.mainHours(name) }
            if (h.exceptionOrNull() is HltbRateLimited) {
                hltbLimited = true
                return Resolved(null, null)
            }
        }
        if (h.isSuccess) hltbFailures = 0 else hltbFailures++
        h.getOrNull()?.let { return Resolved(it, null) }
        val error = h.exceptionOrNull()?.let { "HowLongToBeat: " + (it.message ?: it.javaClass.simpleName) }
        return Resolved(if (h.isSuccess && igdbAnswered) 0.0 else null, error)
    }

    @Volatile private var hltbFailures = 0
    @Volatile private var hltbLimited = false

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    /** Progress of the IGDB / HowLongToBeat update, shown in Ajustes. */
    val syncState = MutableStateFlow(SyncState())

    /** Runs [backfillIgdb] in the background, outliving the screen that asked for it. */
    fun startBackfill(force: Boolean = false) {
        syncScope.launch { runCatching { backfillIgdb(force) } }
    }

    /**
     * Fills IGDB id, release date and time to beat of games added before those existed (or while offline).
     * IGDB: exact-name lookups in one multiquery per 10 games, then search for the rest; time to beat
     * from IGDB, else HowLongToBeat. Each failure is recorded and skipped, never stops the whole run.
     * [force] also retries games where nothing was found before.
     */
    suspend fun backfillIgdb(force: Boolean = false): Int = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) return@withContext 0
        try {
            val configured = settings.current().isComplete
            // Games checked before HowLongToBeat existed here (0.0 from IGDB only) get one more look.
            val retryEmpty = force || !settings.hltbPassDone()
            // The first version searched inside a multiquery, which IGDB ignores: almost every game was
            // marked "not on IGDB" (0). Those are looked up again once.
            val retryUnmatched = force || !settings.igdbRematchDone()
            val pending = dao.all().map { it.toGame() }.filter { g ->
                (configured && (g.igdbId == null || (retryUnmatched && g.igdbId == 0L))) ||
                    g.timeToBeat == null || (retryEmpty && g.timeToBeat == 0.0)
            }
            syncState.value = SyncState(running = true, total = pending.size)
            hltbFailures = 0
            hltbLimited = false
            var igdbErrors = 0
            var hltbErrors = 0
            var igdbError: String? = null
            var hltbError: String? = null
            fun fail(e: Throwable, source: String) {
                igdbErrors++
                val detail = (e as? IgdbException)?.detail?.let { " (${it.take(120)})" }.orEmpty()
                igdbError = source + ": " + (e.message ?: e.javaClass.simpleName) + detail
            }
            var found = 0
            val client = if (configured) runCatching { igdb() }.onFailure { fail(it, "IGDB") }.getOrNull() else null
            for (batch in pending.chunked(10)) {
                // 1. IGDB match (games never looked up).
                val toMatch = if (client == null) emptyList() else batch.filter { it.igdbId == null || (retryUnmatched && it.igdbId == 0L) }
                val matches = HashMap<Long, GameResult?>()
                if (toMatch.isNotEmpty() && client != null) {
                    runCatching {
                        val res = client.multiOn(toMatch.mapIndexed { i, g -> NamedQuery("n$i", IgdbQueries.byName(g.title)) })
                        toMatch.forEachIndexed { i, g ->
                            IgdbQueries.bestMatch(res.games("n$i"), g.title, g.coverUrl, g.platform)?.let { matches[g.id] = it }
                        }
                    }.onFailure { fail(it, "IGDB") }
                    for (g in toMatch.filter { it.id !in matches }) {
                        delay(260) // IGDB allows 4 requests per second.
                        runCatching { client.search(g.title) }
                            .onSuccess { matches[g.id] = IgdbQueries.bestMatch(it, g.title, g.coverUrl, g.platform) }
                            .onFailure { fail(it, "IGDB") }
                    }
                }
                for ((gameId, m) in matches) {
                    dao.setIgdbMatch(
                        gameId, m?.id ?: 0L, m?.let { it.releaseDate ?: NO_RELEASE_DATE },
                        m?.genres?.joinToString(","), m?.themes?.joinToString(","), m?.coverUrl,
                    )
                }
                // 2. Time to beat.
                val needTtb = batch.filter { it.timeToBeat == null || (retryEmpty && it.timeToBeat == 0.0) }
                fun idOf(g: com.gamesbacklog.core.Game): Long? =
                    (if (g.id in matches) matches[g.id]?.id else g.igdbId)?.takeIf { it > 0 }
                val ids = needTtb.mapNotNull(::idOf)
                val igdbTtb = if (client == null) null else if (ids.isEmpty()) emptyMap() else {
                    delay(260)
                    runCatching { client.timeToBeat(ids) }.onFailure { fail(it, "IGDB tempo") }.getOrNull()
                }
                for (g in needTtb) {
                    val id = idOf(g)
                    val name = matches[g.id]?.name ?: g.title
                    // Not matched because IGDB failed: "no time" is not final yet.
                    val matchFailed = client != null && g.igdbId == null && g.id !in matches
                    val r = resolveTimeToBeat(id?.let { igdbTtb?.get(it)?.main }, igdbTtb != null && !matchFailed, name)
                    r.error?.let { hltbErrors++; hltbError = it }
                    if (r.value != null) dao.setTimeToBeat(g.id, r.value)
                    if ((r.value ?: 0.0) > 0) found++
                    if (id == null || igdbTtb?.get(id) == null) delay(1_500) // HowLongToBeat was asked: be gentle (it answers 429 quickly).
                }
                syncState.value = syncState.value.copy(
                    done = (syncState.value.done + batch.size).coerceAtMost(pending.size),
                    igdbError = igdbError, hltbError = hltbError,
                )
            }
            if (client != null) runCatching { syncFranchises(client) }.onFailure { fail(it, "IGDB franquias") }
            if (client != null && igdbErrors == 0) settings.setIgdbRematchDone()
            if (hltbErrors == 0 && !hltbLimited) settings.setHltbPassDone()
            syncState.value = SyncState(
                running = false, total = pending.size, done = pending.size, found = found,
                igdbError = igdbError,
                hltbError = if (hltbLimited) "o HowLongToBeat limitou as buscas por agora. O app continua na próxima vez que abrir." else hltbError,
                finishedAt = System.currentTimeMillis(),
            )
            found
        } finally {
            syncMutex.unlock()
        }
    }

    /**
     * Franchise of games matched on IGDB but not looked up yet: one request per 500 games.
     * Games IGDB doesn't know get "" and fall back to their title in [Franchises.group].
     */
    private suspend fun syncFranchises(client: IgdbClient) {
        val pending = dao.all().filter { it.franchise == null && it.igdbId != null }
        pending.filter { it.igdbId == 0L }.forEach { dao.setFranchise(it.id, "") }
        val byIgdb = pending.filter { (it.igdbId ?: 0) > 0 }.groupBy { it.igdbId!! }
        for (chunk in byIgdb.keys.chunked(500)) {
            delay(260)
            val found = Franchises.parse(client.raw(Franchises.query(chunk)))
            for (id in chunk) byIgdb.getValue(id).forEach { dao.setFranchise(it.id, found[id] ?: "") }
        }
    }

    suspend fun update(game: Game) = dao.update(GameEntity.from(game))

    suspend fun delete(id: Long) = dao.delete(id)

    /**
     * Merges games entered twice on the same platform (account import next to the user's own entry),
     * keeping the user's status and score and moving trophies, photos, sessions and collections over.
     * Returns how many entries were folded away.
     */
    suspend fun mergeDuplicates(): Int = withContext(Dispatchers.IO) {
        var merged = 0
        com.gamesbacklog.core.Duplicates.samePlatform(dao.all().map { it.toGame() }).forEach { (keep, rest) ->
            var result = keep
            rest.forEach { other ->
                result = com.gamesbacklog.core.Duplicates.merge(result, other)
                dao.mergeInto(GameEntity.from(result), other.id)
                merged++
            }
        }
        merged
    }

    /** Once per call site's flag: imported games still without a cover are matched on IGDB again. */
    suspend fun rematchImportedWithoutCover(since: Long): Int = withContext(Dispatchers.IO) { dao.rematchWithoutCover(since) }

    suspend fun restore(game: Game) = dao.insert(GameEntity.from(game))

    suspend fun ignore(title: String) = dao.ignore(IgnoredEntity(title = title))

    suspend fun unignore(title: String) = dao.unignore(title)

    suspend fun import(games: List<Game>, ignoredTitles: List<String>): ImportPlan = withContext(Dispatchers.IO) {
        val plan = ImportMerge.plan(dao.all().map { it.toGame() }, games)
        dao.insertAll(plan.toAdd.map { GameEntity.from(it) })
        val alreadyIgnored = dao.ignoredTitles().map { it.lowercase() }.toSet()
        ignoredTitles.distinct().filter { it.lowercase() !in alreadyIgnored }.forEach { dao.ignore(IgnoredEntity(title = it)) }
        plan
    }

    suspend fun exportBackup(): String = withContext(Dispatchers.IO) {
        val games = dao.all().map { it.toGame() }
        val byId = games.associateBy { it.id }
        val sessions = sessionDao.all().mapNotNull { s -> byId[s.gameId]?.let { BackupSession.of(it, s.toSession()) } }
        Backup.encode(
            Backup(
                exportedAt = System.currentTimeMillis(),
                games = games,
                ignored = dao.ignoredTitles(),
                sessions = sessions,
                collections = CollectionRules.toBackup(currentCollections(), games),
            ),
        )
    }

    suspend fun restoreBackup(text: String): ImportPlan {
        val backup = withContext(Dispatchers.Default) { Backup.decode(text) }
        val plan = import(backup.games, backup.ignored)
        // Games in the backup already carry their hours, so restored sessions don't add to them again.
        withContext(Dispatchers.IO) {
            val restored = Sessions.restore(backup.sessions, dao.all().map { it.toGame() }, sessionDao.all().map { it.toSession() })
            sessionDao.insertAll(restored.map { SessionEntity.from(it) })
            val existing = currentCollections().associateBy { CollectionRules.key(it.name) }
            CollectionRules.restorePlan(backup.collections, dao.all().map { it.toGame() }).forEach { (name, ids) ->
                val current = existing[CollectionRules.key(name)]
                if (current == null) createCollection(name, ids)
                else collectionDao.add(ids.map { CollectionGameEntity(current.id, it) })
            }
        }
        return plan
    }

    // Sessões de jogo ("joguei hoje"). Each session also adds its time to the game's hours.

    val sessions: Flow<List<PlaySession>> = sessionDao.observeAll().map { list -> list.map { it.toSession() } }

    fun sessionsFor(gameId: Long): Flow<List<PlaySession>> = sessionDao.observeFor(gameId).map { list -> list.map { it.toSession() } }

    suspend fun logSession(gameId: Long, minutes: Int, day: Long = LocalDate.now().toEpochDay()): PlaySession? = withContext(Dispatchers.IO) {
        val game = dao.all().firstOrNull { it.id == gameId } ?: return@withContext null
        val session = PlaySession(gameId = gameId, day = day, minutes = minutes)
        val id = sessionDao.insert(SessionEntity.from(session))
        // Logging play means the game is in progress (unless it was already finished).
        dao.update(game.copy(hours = Sessions.addHours(game.hours, minutes), playing = game.playing || (!game.played && !game.wishlist)))
        session.copy(id = id)
    }

    /** Several sessions at once ("Últimos 7 dias"), hours added once. */
    suspend fun logSessions(gameId: Long, sessions: List<Pair<Long, Int>>): List<PlaySession> = withContext(Dispatchers.IO) {
        val game = dao.all().firstOrNull { it.id == gameId } ?: return@withContext emptyList()
        val saved = sessions.map { (day, minutes) ->
            val s = PlaySession(gameId = gameId, day = day, minutes = minutes)
            s.copy(id = sessionDao.insert(SessionEntity.from(s)))
        }
        val total = saved.sumOf { it.minutes }
        dao.update(game.copy(hours = Sessions.addHours(game.hours, total), playing = game.playing || (!game.played && !game.wishlist)))
        saved
    }

    suspend fun deleteSession(session: PlaySession) = withContext(Dispatchers.IO) {
        sessionDao.delete(session.id)
        dao.all().firstOrNull { it.id == session.gameId }?.let { dao.update(it.copy(hours = Sessions.addHours(it.hours, -session.minutes))) }
    }

    suspend fun restoreSession(session: PlaySession) = withContext(Dispatchers.IO) {
        sessionDao.insert(SessionEntity.from(session))
        dao.all().firstOrNull { it.id == session.gameId }?.let { dao.update(it.copy(hours = Sessions.addHours(it.hours, session.minutes))) }
    }

    suspend fun playedToday(): Boolean = withContext(Dispatchers.IO) { sessionDao.countOn(LocalDate.now().toEpochDay()) > 0 }

    val timer: Flow<RunningTimer?> = settings.timer

    suspend fun setTimer(timer: RunningTimer?) = settings.setTimer(timer)

    suspend fun gameTitle(id: Long): String? = withContext(Dispatchers.IO) { dao.all().firstOrNull { it.id == id }?.title }



    suspend fun compareWith(text: String): Comparison = withContext(Dispatchers.IO) {
        compareWith(Backup.decode(text).games)
    }

    suspend fun compareWith(friend: List<Game>): Comparison = withContext(Dispatchers.IO) {
        Compare.of(dao.all().map { it.toGame() }.filter { !it.wishlist }, friend.filter { !it.wishlist })
    }

    val duelRatings: Flow<Map<Long, com.gamesbacklog.core.DuelRating>> =
        settings.duelRatings.map { com.gamesbacklog.core.ScoreDuel.parse(it) }

    suspend fun setDuelRatings(ratings: Map<Long, com.gamesbacklog.core.DuelRating>) =
        settings.setDuelRatings(com.gamesbacklog.core.ScoreDuel.serialize(ratings))

    val duelOriginals: Flow<Map<Long, Double>> =
        settings.duelOriginals.map { com.gamesbacklog.core.ScoreDuel.parseScores(it) }

    /** Applies duel scores, keeping each game's score from before its first accepted suggestion. */
    suspend fun acceptDuelScores(changes: List<Pair<Game, Double>>) = withContext(Dispatchers.IO) {
        val originals = com.gamesbacklog.core.ScoreDuel.parseScores(settings.duelOriginals.first()).toMutableMap()
        changes.forEach { (game, score) ->
            originals.putIfAbsent(game.id, game.score)
            dao.update(GameEntity.from(game.copy(score = score, scoreDetails = null)))
        }
        settings.setDuelOriginals(com.gamesbacklog.core.ScoreDuel.serializeScores(originals))
    }

    /** Puts back the scores from before the duel. Returns how many games changed. */
    suspend fun undoDuelScores(): Int = withContext(Dispatchers.IO) {
        val originals = com.gamesbacklog.core.ScoreDuel.parseScores(settings.duelOriginals.first())
        var n = 0
        dao.all().map { it.toGame() }.forEach { g ->
            val old = originals[g.id] ?: return@forEach
            if (old != g.score) { dao.update(GameEntity.from(g.copy(score = old))); n++ }
        }
        settings.setDuelOriginals("")
        n
    }

    /** Puts back the scores a backup file has for games whose score changed since. */
    suspend fun restoreScoresFromBackup(text: String): Int = withContext(Dispatchers.IO) {
        val backup = com.gamesbacklog.core.Backup.decode(text).games
        val changed = com.gamesbacklog.core.ScoreDuel.restoreScores(dao.all().map { it.toGame() }, backup)
        changed.forEach { dao.update(GameEntity.from(it)) }
        settings.setDuelOriginals("")
        changed.size
    }

    val playingOrder: Flow<List<Long>> = settings.playingOrder

    suspend fun setPlayingOrder(ids: List<Long>) = settings.setPlayingOrder(ids)

    val profileName: Flow<String> = settings.profileName

    suspend fun setProfileName(name: String) = settings.setProfileName(name)

    suspend fun currentProfileName(): String = settings.profileName.first()

    /** Link with a summary of this backlog, trimmed to [maxChars] (smaller for QR codes). */
    suspend fun friendLink(maxChars: Int): String = withContext(Dispatchers.Default) {
        com.gamesbacklog.core.FriendLink.url(currentProfileName(), dao.all().map { it.toGame() }, maxChars)
    }

    val friendPicks: Flow<List<com.gamesbacklog.core.FriendPick>> = settings.friendPicks

    suspend fun addFriendPick(pick: com.gamesbacklog.core.FriendPick) =
        settings.updateFriendPicks { com.gamesbacklog.core.FriendPick.add(it, pick.copy(at = System.currentTimeMillis())) }

    suspend fun removeFriendPick(pick: com.gamesbacklog.core.FriendPick) =
        settings.updateFriendPicks { list -> list.filterNot { it == pick } }

    suspend fun recommendations(minYear: Int?, maxYear: Int?): RecommendationResult = withContext(Dispatchers.IO) {
        val client = igdb()
        val owned = dao.all().map { it.toGame() }
        val random = Random.Default
        val profile = Recommender.profile(owned)
        val genres = profile.topGenres()
        val themes = profile.topThemes()
        // Bigger backlogs already hold the top rated games, so look deeper (random page) into the ranking.
        val depth = (owned.size * 2).coerceAtMost(400)
        fun offset(step: Int = 50) = if (depth < step) 0 else random.nextInt(depth / step + 1) * step

        val favorites = Recommender.favorites(owned, random)
        // One multiquery request instead of ~8 sequential calls (each a full round trip to IGDB).
        val queries = buildList {
            add("pool" to IgdbQueries.preferred(genres, themes, minYear, maxYear, offset(), limit = 200))
            genres.take(2).forEachIndexed { i, g -> add("g$i" to IgdbQueries.preferred(listOf(g), emptyList(), minYear, maxYear, offset(), limit = 80)) }
            themes.take(1).forEach { t -> add("t0" to IgdbQueries.preferred(emptyList(), listOf(t), minYear, maxYear, offset(), limit = 80)) }
            add("gems" to IgdbQueries.gems(genres, themes, minYear, maxYear, offset(25).coerceAtMost(100)))
            if (favorites.isNotEmpty()) add("similar" to IgdbQueries.similarOf(favorites))
            add("acclaimed" to IgdbQueries.acclaimed(minYear, maxYear))
        }
        val res = client.multi(queries)
        fun list(name: String) = res.games(name)

        val pool = list("pool") + list("g0") + list("g1") + list("t0")
        val byName = favorites.associateBy { it.lowercase() }
        val similarSources = HashMap<Long, MutableList<String>>()
        val similar = ArrayList<GameResult>()
        res.similar("similar").forEach { (name, games) ->
            val title = byName[name.lowercase()] ?: return@forEach
            games.filter { g -> val y = g.year; y == null || ((minYear == null || y >= minYear) && (maxYear == null || y <= maxYear)) }
                .forEach { g ->
                    val id = g.id ?: return@forEach
                    val sources = similarSources.getOrPut(id) { mutableListOf() }
                    if (sources.isEmpty()) similar += g
                    if (title !in sources) sources += title
                }
        }
        val gems = list("gems")
        // "Em alta" and "Retro" tabs were removed: no longer asked to IGDB.
        val trending = emptyList<GameResult>()
        val acclaimed = list("acclaimed")
        val retro = emptyList<GameResult>()

        val recent = settings.recentRecommendations()
        val result = Recommender.buildResult(
            owned, dao.ignoredTitles(), profile,
            RecommendationSources(pool, similar, similarSources, gems, trending, acclaimed, retro),
            recent, random,
        )
        settings.setRecentRecommendations((result.recommended.map { it.name } + result.retro.map { it.name } + recent).distinct().take(100))
        result
    }

    /** The most awaited unreleased games on IGDB (anyone's, not only the backlog's), most followed first. */
    suspend fun popularReleases(): List<com.gamesbacklog.core.UpcomingGame> = withContext(Dispatchers.IO) {
        val body = igdb().raw(com.gamesbacklog.core.PopularReleases.query(System.currentTimeMillis() / 1000))
        com.gamesbacklog.core.PopularReleases.parse(body, java.time.LocalDate.now())
    }

    suspend fun allGames(): List<Game> = withContext(Dispatchers.IO) { dao.all().map { it.toGame() } }

    /**
     * IGDB ids of unfinished games that may still be unreleased: release date in the future, unknown (-1)
     * or not looked up yet. Released games are skipped, so the check stays one small request.
     */
    fun releaseCandidates(games: List<Game>): Set<Long> {
        val yesterday = System.currentTimeMillis() / 1000 - 86_400
        return games.filter { !it.played }
            .filter { val d = it.releaseDate; d == null || d < 0 || d > yesterday }
            .mapNotNull { it.igdbId?.takeIf { id -> id > 0 } }
            .toSet()
    }

    /** Current IGDB release data of [releaseCandidates]; dates move (delays), so it is asked again each check. */
    suspend fun releaseInfo(): List<Release> = withContext(Dispatchers.IO) {
        val ids = releaseCandidates(dao.all().map { it.toGame() })
        if (ids.isEmpty()) return@withContext emptyList()
        val client = igdb()
        val fresh = ids.chunked(500).flatMap { chunk -> Releases.parse(client.raw(Releases.query(chunk))) }
        // Keep the backlog's own release date in step with IGDB (delays, dates announced).
        val byId = fresh.associateBy { it.igdbId }
        dao.all().forEach { e ->
            val r = e.igdbId?.let { byId[it] } ?: return@forEach
            val date = r.date ?: NO_RELEASE_DATE
            if (e.releaseDate != date) dao.setReleaseDate(e.id, date)
        }
        fresh
    }

    suspend fun refreshMetadata(): Int = withContext(Dispatchers.IO) {
        val client = igdb()
        var updated = 0
        // Few per run: each is a separate request. Empty strings (not null) mark "looked up, IGDB has none",
        // so the same games are not searched again on every "Novas sugestões".
        for (game in dao.all().map { it.toGame() }.filter { it.genres == null || it.themes == null }.take(8)) {
            val match = runCatching { matchFor(game, client) }.getOrNull() ?: continue
            dao.update(
                GameEntity.from(
                    game.copy(
                        genres = match.genres.joinToString(","),
                        themes = match.themes.joinToString(","),
                    ),
                ),
            )
            updated++
        }
        updated
    }
}

/** State of the background IGDB / HowLongToBeat update. */
data class SyncState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val found: Int = 0,
    val igdbError: String? = null,
    val hltbError: String? = null,
    val finishedAt: Long? = null,
)
