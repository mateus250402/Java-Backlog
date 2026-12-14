package com.gamesbacklog.app.data

import com.gamesbacklog.core.Backup
import com.gamesbacklog.core.Compare
import com.gamesbacklog.core.Comparison
import com.gamesbacklog.core.CollectionRules
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameCollection
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.IgdbClient
import com.gamesbacklog.core.IgdbException
import com.gamesbacklog.core.IgdbQueries
import com.gamesbacklog.core.ImportMerge
import com.gamesbacklog.core.ImportPlan
import com.gamesbacklog.core.RecommendationResult
import com.gamesbacklog.core.RecommendationSources
import com.gamesbacklog.core.Recommender
import com.gamesbacklog.core.ShareLink
import com.gamesbacklog.core.SharedGame
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BacklogRepository(
    private val dao: GameDao,
    private val settings: SettingsStore,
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

    private suspend fun matchFor(game: Game, client: IgdbClient? = null): GameResult? =
        IgdbQueries.bestMatch((client ?: igdb()).search(game.title), game.title, game.coverUrl, game.platform)

    /** IGDB data for a game a friend shared: exact by id when the link has one, else by name. */
    suspend fun sharedInfo(shared: SharedGame): GameResult? = withContext(Dispatchers.IO) {
        val client = igdb()
        shared.igdbId?.let { id -> client.query(IgdbQueries.byId(id)).firstOrNull()?.let { return@withContext it } }
        if (shared.name.isBlank()) null else IgdbQueries.bestMatch(client.search(shared.name), shared.name)
    }

    /** The game in this backlog with any of these titles (case, accents and symbols ignored). */
    suspend fun findByTitle(vararg titles: String?): Game? = withContext(Dispatchers.IO) {
        val keys = titles.filterNotNull().map(ShareLink::titleKey).filter { it.isNotEmpty() }.toSet()
        if (keys.isEmpty()) null else dao.all().firstOrNull { ShareLink.titleKey(it.title) in keys }?.toGame()
    }

    suspend fun add(game: Game) = withContext(Dispatchers.IO) {
        val stamped = game.copy(addedAt = game.addedAt ?: System.currentTimeMillis())
        val match = runCatching { matchFor(game) }.getOrNull()
        val enriched = stamped.copy(
            genres = match?.genres?.joinToString(","),
            themes = match?.themes?.joinToString(","),
        )
        dao.insert(GameEntity.from(enriched))
    }

    suspend fun update(game: Game) = dao.update(GameEntity.from(game))

    suspend fun delete(id: Long) = dao.delete(id)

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
        Backup.encode(
            Backup(
                exportedAt = System.currentTimeMillis(),
                games = games,
                ignored = dao.ignoredTitles(),
                collections = CollectionRules.toBackup(currentCollections(), games),
            ),
        )
    }

    suspend fun restoreBackup(text: String): ImportPlan {
        val backup = withContext(Dispatchers.Default) { Backup.decode(text) }
        val plan = import(backup.games, backup.ignored)
        withContext(Dispatchers.IO) {
            val existing = currentCollections().associateBy { CollectionRules.key(it.name) }
            CollectionRules.restorePlan(backup.collections, dao.all().map { it.toGame() }).forEach { (name, ids) ->
                val current = existing[CollectionRules.key(name)]
                if (current == null) createCollection(name, ids)
                else collectionDao.add(ids.map { CollectionGameEntity(current.id, it) })
            }
        }
        return plan
    }

    suspend fun compareWith(text: String): Comparison = withContext(Dispatchers.IO) {
        val friend = Backup.decode(text).games.filter { !it.wishlist }
        Compare.of(dao.all().map { it.toGame() }.filter { !it.wishlist }, friend)
    }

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
            add("trending" to IgdbQueries.trending(minYear, maxYear))
            add("acclaimed" to IgdbQueries.acclaimed(minYear, maxYear))
            add("retro" to IgdbQueries.retro(genres, themes, offset()))
            add("retroTop" to IgdbQueries.retroClassics(offset().coerceAtMost(200)))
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
        val trending = list("trending")
        val acclaimed = list("acclaimed")
        val retro = list("retro") + list("retroTop")

        val recent = settings.recentRecommendations()
        val result = Recommender.buildResult(
            owned, dao.ignoredTitles(), profile,
            RecommendationSources(pool, similar, similarSources, gems, trending, acclaimed, retro),
            recent, random,
        )
        settings.setRecentRecommendations((result.recommended.map { it.name } + result.retro.map { it.name } + recent).distinct().take(100))
        result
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
