package com.gamesbacklog.core

/** Finds a game that is already in the backlog: same IGDB id, same cover or same title (case, accents and symbols ignored). */
object Duplicates {

    fun titleKey(title: String): String = ShareLink.titleKey(title)

    fun find(games: List<Game>, title: String, coverUrl: String? = null, igdbId: Long? = null, ignoreId: Long? = null): Game? {
        val key = titleKey(title)
        val cover = IgdbQueries.coverKey(coverUrl)
        val candidates = games.filter { it.id != ignoreId }
        return candidates.firstOrNull { igdbId != null && igdbId > 0 && it.igdbId == igdbId }
            ?: candidates.firstOrNull { cover != null && IgdbQueries.coverKey(it.coverUrl) == cover }
            ?: candidates.firstOrNull { key.isNotEmpty() && titleKey(it.title) == key }
    }

    /** Groups of two or more games that look like the same entry. */
    fun groups(games: List<Game>): List<List<Game>> {
        val parent = IntArray(games.size) { it }
        fun root(i: Int): Int {
            var r = i
            while (parent[r] != r) r = parent[r]
            return r
        }
        fun join(keyOf: (Game) -> String?) {
            val first = HashMap<String, Int>()
            games.forEachIndexed { i, g ->
                val k = keyOf(g) ?: return@forEachIndexed
                val j = first.getOrPut(k) { i }
                if (j != i) parent[root(i)] = root(j)
            }
        }
        join { g -> titleKey(g.title).takeIf { it.isNotEmpty() } }
        join { g -> IgdbQueries.coverKey(g.coverUrl) }
        join { g -> g.igdbId?.takeIf { it > 0 }?.toString() }
        return games.indices.groupBy(::root).values.filter { it.size > 1 }.map { idx -> idx.map { games[it] } }
    }
}

/** Length filter, by IGDB time to beat (main story). */
enum class GameLength(val label: String, val chip: String) {
    SHORT("Curtos (até 10 h)", "Curtos"),
    MEDIUM("Médios (10 a 30 h)", "Médios"),
    LONG("Longos (mais de 30 h)", "Longos"),
    ;

    fun matches(game: Game): Boolean {
        val h = game.timeToBeat ?: return false
        if (h <= 0.0) return false
        // Ranges touch at 10 h and 30 h: the boundary belongs to the shorter one.
        return when (this) {
            SHORT -> h <= 10.0
            MEDIUM -> h > 10.0 && h <= 30.0
            LONG -> h > 30.0
        }
    }
}

object Backlog {
    /** Hours left to beat the queue: time to beat minus hours already played, for games with data. */
    fun hoursToBeat(games: List<Game>): QueueTime {
        val queue = games.filter { !it.played && !it.wishlist }
        val known = queue.filter { (it.timeToBeat ?: 0.0) > 0.0 }
        val hours = known.sumOf { g -> (g.timeToBeat!! - (g.hours ?: 0.0)).coerceAtLeast(0.0) }
        return QueueTime(hours, known.size, queue.size)
    }
}

data class QueueTime(val hours: Double, val withData: Int, val total: Int)
