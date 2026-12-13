package com.gamesbacklog.app.data

import com.gamesbacklog.core.Backup
import com.gamesbacklog.core.Compare
import com.gamesbacklog.core.Comparison
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.IgdbClient
import com.gamesbacklog.core.IgdbException
import com.gamesbacklog.core.IgdbQueries
import com.gamesbacklog.core.ImportMerge
import com.gamesbacklog.core.ImportPlan
import com.gamesbacklog.core.RecommendationResult
import com.gamesbacklog.core.Recommender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BacklogRepository(
    private val dao: GameDao,
    private val settings: SettingsStore,
) {
    private var client: IgdbClient? = null

    val games: Flow<List<Game>> = dao.observeAll().map { list -> list.map { it.toGame() } }

    fun game(id: Long): Flow<Game?> = dao.observe(id).map { it?.toGame() }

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

    suspend fun info(title: String): GameResult? = withContext(Dispatchers.IO) {
        IgdbQueries.bestMatch(igdb().search(title), title)
    }

    suspend fun add(game: Game) = withContext(Dispatchers.IO) {
        val stamped = game.copy(addedAt = game.addedAt ?: System.currentTimeMillis())
        val match = runCatching { IgdbQueries.bestMatch(igdb().search(game.title), game.title) }.getOrNull()
        val enriched = stamped.copy(
            genres = match?.genres?.joinToString(",")?.ifEmpty { null },
            themes = match?.themes?.joinToString(",")?.ifEmpty { null },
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
        Backup.encode(Backup(exportedAt = System.currentTimeMillis(), games = dao.all().map { it.toGame() }, ignored = dao.ignoredTitles()))
    }

    suspend fun restoreBackup(text: String): ImportPlan {
        val backup = withContext(Dispatchers.Default) { Backup.decode(text) }
        return import(backup.games, backup.ignored)
    }

    suspend fun compareWith(text: String): Comparison = withContext(Dispatchers.IO) {
        val friend = Backup.decode(text).games.filter { !it.wishlist }
        Compare.of(dao.all().map { it.toGame() }.filter { !it.wishlist }, friend)
    }

    suspend fun recommendations(minYear: Int?, maxYear: Int?): RecommendationResult = withContext(Dispatchers.IO) {
        val client = igdb()
        val owned = dao.all().map { it.toGame() }
        val (genres, themes) = Recommender.preferences(owned)
        val preferred = client.query(IgdbQueries.preferred(genres, themes, minYear, maxYear))
        val trending = client.query(IgdbQueries.trending(minYear, maxYear))
        val acclaimed = runCatching { client.query(IgdbQueries.acclaimed(minYear, maxYear)) }.getOrDefault(emptyList())
        Recommender.buildResult(owned, dao.ignoredTitles(), preferred, trending, genres, themes, acclaimed)
    }

    suspend fun refreshMetadata(): Int = withContext(Dispatchers.IO) {
        val client = igdb()
        var updated = 0
        for (game in dao.all().map { it.toGame() }.filter { it.genres == null || it.themes == null }) {
            val match = runCatching { IgdbQueries.bestMatch(client.search(game.title), game.title) }.getOrNull() ?: continue
            dao.update(
                GameEntity.from(
                    game.copy(
                        genres = match.genres.joinToString(",").ifEmpty { null },
                        themes = match.themes.joinToString(",").ifEmpty { null },
                    ),
                ),
            )
            updated++
        }
        updated
    }
}
