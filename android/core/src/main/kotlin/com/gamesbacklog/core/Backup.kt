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
    /** Play sessions ("joguei hoje"), by game title. Missing in backups made before this existed. */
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
}

object Compare {
    fun of(mine: List<Game>, friend: List<Game>): Comparison {
        val mineByKey = mine.associateBy { key(it.title) }
        val common = mutableListOf<ComparedGame>()
        val onlyFriend = mutableListOf<Game>()
        for (g in friend.distinctBy { key(it.title) }) {
            val m = mineByKey[key(g.title)]
            if (m != null) common += ComparedGame(m, g) else onlyFriend += g
        }
        val friendKeys = friend.map { key(it.title) }.toSet()
        return Comparison(
            common.sortedByDescending { if (it.bothScored) it.mine.score + it.friend.score else -1.0 },
            onlyFriend.sortedByDescending { it.score },
            mine.count { key(it.title) !in friendKeys },
        )
    }

    private fun key(title: String) = title.trim().lowercase()
}
