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
        if (psn.flag("played_fix_v2")) return@withContext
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
