package com.gamesbacklog.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Backup(
    val app: String = APP,
    val version: Int = 1,
    val exportedAt: Long = 0,
    val games: List<Game> = emptyList(),
    val ignored: List<String> = emptyList(),
    val collections: List<BackupCollection> = emptyList(),
    /** Play sessions ("joguei hoje"), by game (IGDB id, title, year). Missing in backups made before this existed. */
    val sessions: List<BackupSession> = emptyList(),
) {
    companion object {
        const val APP = "games-backlog"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }

        fun encode(backup: Backup): String = json.encodeToString(serializer(), backup)

        fun decode(text: String): Backup {
            val backup = runCatching { json.decodeFromString(serializer(), text) }
                .getOrElse { throw IllegalArgumentException("Arquivo inválido: não é um backup do Games Backlog.") }
            require(backup.app == APP) { "Arquivo inválido: não é um backup do Games Backlog." }
            return backup
        }
    }
}

data class ComparedGame(val mine: Game, val friend: Game) {
    val bothScored: Boolean get() = mine.score > 0 && friend.score > 0
    val difference: Double get() = kotlin.math.abs(mine.score - friend.score)
}

data class Comparison(
    val common: List<ComparedGame>,
    val onlyFriend: List<Game>,
    val onlyMine: Int,
) {
    /** 0–100: how close the scores are on games both rated. Null without overlap. */
    val affinity: Int?
        get() {
            val scored = common.filter { it.bothScored }
            if (scored.isEmpty()) return null
            return (100 - scored.sumOf { it.difference } / scored.size * 10).toInt().coerceIn(0, 100)
        }

    /** Games the friend finished that are still in my queue, best rated by the friend first. */
    val friendFinishedMyQueue: List<ComparedGame>
        get() = common.filter { it.friend.played && !it.mine.played }
            .sortedByDescending { it.friend.score }

    /** Games both rated with scores at least [Compare.GAP] apart, biggest gap first. */
    val scoreGaps: List<ComparedGame>
        get() = common.filter { it.bothScored && it.difference >= Compare.GAP }
            .sortedByDescending { it.difference }
}

object Compare {
    const val GAP = 2.0

    /** Pairs each friend game with one of mine: IGDB id, else title and year (God of War 2005 ≠ 2018). */
    fun of(mine: List<Game>, friend: List<Game>): Comparison {
        val index = GameIdentity.Index(mine)
        val used = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Game, Boolean>())
        val common = mutableListOf<ComparedGame>()
        val onlyFriend = mutableListOf<Game>()
        val friendSeen = GameIdentity.Index()
        for (g in friend) {
            // The same entry twice in the friend's list counts once.
            if (friendSeen.find(g).isNotEmpty()) continue
            friendSeen.add(g)
            val m = index.find(g).firstOrNull { it !in used }
            if (m != null) {
                used += m
                common += ComparedGame(m, g)
            } else {
                onlyFriend += g
            }
        }
        return Comparison(
            common.sortedByDescending { if (it.bothScored) it.mine.score + it.friend.score else -1.0 },
            onlyFriend.sortedWith(compareByDescending<Game> { it.played }.thenByDescending { it.score }),
            mine.count { it !in used },
        )
    }
}

/** A game a friend recommended (single-game link or "Quero jogar" in a comparison). */
@Serializable
data class FriendPick(
    val title: String,
    val from: String = "",
    val coverUrl: String? = null,
    val igdbId: Long? = null,
    val at: Long = 0,
) {
    val ref: GameRef get() = GameRef(title, igdbId?.takeIf { it > 0 })

    companion object {
        private const val MAX = 300
        private val json = Json { ignoreUnknownKeys = true }

        fun decodeList(text: String?): List<FriendPick> =
            if (text.isNullOrBlank()) emptyList()
            else runCatching { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(serializer()), text) }.getOrDefault(emptyList())

        fun encodeList(picks: List<FriendPick>): String =
            json.encodeToString(kotlinx.serialization.builtins.ListSerializer(serializer()), picks)

        /** Newest first; the same game from the same friend replaces the older entry. */
        fun add(picks: List<FriendPick>, pick: FriendPick): List<FriendPick> {
            val from = pick.from.trim().lowercase()
            val old = picks.firstOrNull { it.from.trim().lowercase() == from && GameIdentity.same(it.ref, pick.ref) }
            val merged = pick.copy(coverUrl = pick.coverUrl ?: old?.coverUrl, igdbId = pick.igdbId ?: old?.igdbId)
            return (listOf(merged) + picks.filter { it !== old }).take(MAX)
        }
    }
}
