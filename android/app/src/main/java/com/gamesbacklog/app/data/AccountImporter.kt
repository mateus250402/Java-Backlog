package com.gamesbacklog.app.data

import com.gamesbacklog.core.AccountGame
import com.gamesbacklog.core.AccountImport
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.IgdbQueries
import com.gamesbacklog.core.Trophies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What the accounts have that the backlog doesn't, plus notes on what couldn't be read. */
data class AccountScan(val games: List<AccountGame>, val notes: List<String>)

/** Finds games in the user's PSN and Steam accounts that aren't in the backlog yet, and adds the chosen ones. */
class AccountImporter(private val repo: BacklogRepository, private val psn: PsnStore, private val trophies: TrophyStore) {

    suspend fun scan(): AccountScan = withContext(Dispatchers.IO) {
        val notes = ArrayList<String>()
        val found = ArrayList<AccountGame>()
        if (psn.signedIn.first()) {
            runCatching { psn.ownTitles() }
                .onSuccess { found += AccountImport.fromPsn(it) }
                .onFailure { notes += "PSN: ${it.message}" }
        } else {
            notes += "PSN: entre na PSN para trazer seus jogos de PlayStation."
        }
        val profile = psn.steamProfile.first()
        if (profile == null) {
            notes += "Steam: salve o link do seu perfil para trazer seus jogos de PC."
        } else {
            val key = psn.steamApiKeyFlow.first()
            val ownedBody = key?.let {
                runCatching {
                    val id = AccountImport.parseSteamId64(Trophies.get("$profile/?xml=1")) ?: error("perfil não encontrado")
                    Trophies.get(AccountImport.steamOwnedUrl(it, id))
                }.onFailure { e -> notes += "Steam (chave da API): ${e.message}" }.getOrNull()
            }
            val owned = ownedBody?.let { AccountImport.parseSteamOwned(it) }.orEmpty()
            if (owned.isNotEmpty()) {
                found += AccountImport.fromSteam(owned, AccountImport.parseSteamMinutes(ownedBody!!))
            } else {
                val recent = runCatching { AccountImport.parseSteamProfileGames(Trophies.get(profile)) }
                    .onFailure { notes += "Steam: ${it.message}" }.getOrDefault(emptyList())
                if (key == null) notes += "Steam: sem chave da API, só os jogos recentes do perfil aparecem."
                found += AccountImport.fromSteam(recent)
            }
        }
        AccountScan(AccountImport.classify(found, repo.allGames()), notes)
    }

    /**
     * Once: games brought by the first import went in as "Quero jogar". Those with trophies earned
     * online (or a platinum) become "Finalizado", or "Abandonado" under [AccountImport.DROPPED_PROGRESS]%,
     * dated by their last trophy.
     */
    suspend fun fixImportedOnce(dao: TrophyDao) = withContext(Dispatchers.IO) {
        if (psn.flag("played_fix_v2")) return@withContext redoDroppedOnce(dao)
        val earned = dao.allEarned().groupBy { it.gameId }
        repo.allGames().filter { !it.played && !it.playing && !it.wishlist && (it.platinumed || earned[it.id] != null) }.forEach { g ->
            val mine = earned[g.id].orEmpty()
            val total = dao.trophies(g.id).size
            val low = !g.platinumed && total > 0 && mine.size * 100 / total < AccountImport.DROPPED_PROGRESS
            repo.update(
                g.copy(
                    played = true,
                    dropped = low,
                    finishedAt = g.finishedAt ?: mine.mapNotNull { it.earnedAt }.maxOrNull() ?: System.currentTimeMillis(),
                ),
            )
        }
        psn.setFlag("played_fix_v2")
        redoDroppedOnce(dao)
    }

    /**
     * Once, after the threshold went from 15% to 30%: games imported from the accounts (added since
     * 2026-12-16) that went in as "Finalizado" with under 30% of their trophies become "Abandonado".
     */
    private suspend fun redoDroppedOnce(dao: TrophyDao) {
        if (psn.flag("dropped_30")) return
        val since = java.time.LocalDate.of(2026, 12, 16).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val earned = dao.allEarned().groupBy { it.gameId }
        repo.allGames().filter { it.played && !it.dropped && !it.platinumed && (it.addedAt ?: 0L) >= since && earned[it.id] != null }.forEach { g ->
            val total = dao.trophies(g.id).size
            if (total > 0 && earned[g.id].orEmpty().size * 100 / total < AccountImport.DROPPED_PROGRESS) repo.update(g.copy(dropped = true))
        }
        psn.setFlag("dropped_30")
    }

    /**
     * Once: the first imports kept PSN's Portuguese set names ("Troféus do Battlefield 4"). Those games
     * get the plain name, then the IGDB match (name and cover) when it can be reached.
     */
    suspend fun fixTrophyNamesOnce() = withContext(Dispatchers.IO) {
        if (psn.flag("trophy_names")) return@withContext
        val bad = Regex("(?i)^\\s*(trof[eé]us?|trophies)\\s")
        repo.allGames().filter { bad.containsMatchIn(it.title) }.forEach { g ->
            val name = AccountImport.cleanTitle(g.title)
            val match = runCatching { IgdbQueries.bestMatch(repo.search(name), name, null, g.platform) }.getOrNull()
            repo.update(
                g.copy(
                    title = match?.name ?: name,
                    coverUrl = match?.coverUrl ?: g.coverUrl,
                    // null = look it up again: the background update fills genres, length and franchise.
                    igdbId = null,
                ),
            )
        }
        psn.setFlag("trophy_names")
        repo.startBackfill()
    }

    /**
     * Every start: games entered twice on the same platform (the import next to the user's own entry,
     * or a renamed "Troféus do X") become one. Once: imported games still without a cover are matched
     * on IGDB again, so the background update brings the cover.
     */
    suspend fun cleanUpImported() = withContext(Dispatchers.IO) {
        var renamed = 0
        if (!psn.flag("igdb_names")) {
            // Portuguese PSN names IGDB doesn't find: the IGDB name, looked up again (a DLC cover goes too).
            repo.allGames().forEach { g ->
                val name = AccountImport.igdbName(g.title) ?: return@forEach
                val dlc = g.title.contains("McLaren", ignoreCase = true)
                repo.update(g.copy(title = name, igdbId = null, coverUrl = if (dlc) null else g.coverUrl))
                renamed++
            }
            psn.setFlag("igdb_names")
        }
        val merged = repo.mergeDuplicates()
        var rematch = 0
        if (!psn.flag("cover_rematch")) {
            val since = java.time.LocalDate.of(2026, 12, 16).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            rematch = repo.rematchImportedWithoutCover(since)
            psn.setFlag("cover_rematch")
        }
        if (renamed > 0 || merged > 0 || rematch > 0) repo.startBackfill()
    }

    /** Adds each game matched on IGDB (skipping ones the backlog already has), then finds and syncs its trophies. */
    suspend fun add(games: List<AccountGame>, onProgress: (Int) -> Unit = {}): Int = withContext(Dispatchers.IO) {
        var added = 0
        games.forEachIndexed { i, g ->
            onProgress(i)
            val match = runCatching { IgdbQueries.bestMatch(repo.search(g.name), g.name, null, g.platform) }.getOrNull()
            // A game picked from "parecidos" is added even if IGDB names it like the one already in the app.
            val existing = repo.findOwned(match?.id, match?.name, g.name)
            if (existing != null && (existing.platform == g.platform || g.group != com.gamesbacklog.core.ImportGroup.SIMILAR)) return@forEachIndexed
            runCatching {
                repo.add(AccountImport.toGame(g, match?.name ?: g.name, match?.coverUrl, match?.id))
            }.onSuccess { added++ } .onFailure { return@forEachIndexed }
            val game = repo.allGames().filter { it.platform == g.platform }
                .lastOrNull { com.gamesbacklog.core.GameIdentity.key(it.title) == com.gamesbacklog.core.GameIdentity.key(match?.name ?: g.name) }
                ?: return@forEachIndexed
            runCatching { trophies.autoFind(game, repo, force = true) }
        }
        added
    }
}
