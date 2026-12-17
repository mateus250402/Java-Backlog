package com.gamesbacklog.core

/**
 * Finds a game that is already in the backlog: same IGDB id, same cover or same title (case, accents and
 * symbols ignored). Same title with another IGDB id or release year is another game (God of War 2005 vs 2018).
 */
object Duplicates {

    fun titleKey(title: String): String = ShareLink.titleKey(title)

    fun find(
        games: List<Game>,
        title: String,
        coverUrl: String? = null,
        igdbId: Long? = null,
        ignoreId: Long? = null,
        year: Int? = null,
    ): Game? {
        val key = titleKey(title)
        val cover = IgdbQueries.coverKey(coverUrl)
        val ref = GameRef(title, igdbId?.takeIf { it > 0 }, year)
        val candidates = games.filter { it.id != ignoreId }
        return candidates.firstOrNull { ref.igdbId != null && it.igdbId == ref.igdbId }
            ?: candidates.firstOrNull { cover != null && IgdbQueries.coverKey(it.coverUrl) == cover }
            ?: candidates.firstOrNull { key.isNotEmpty() && titleKey(it.title) == key && GameIdentity.compatible(ref, GameIdentity.ref(it)) }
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
        // Same title joins only entries that may be the same game (no conflicting IGDB id or year).
        games.indices.groupBy { titleKey(games[it].title) }.filterKeys { it.isNotEmpty() }.values.forEach { same ->
            for (a in same.indices) for (b in a + 1 until same.size) {
                val i = same[a]
                val j = same[b]
                if (GameIdentity.compatible(GameIdentity.ref(games[i]), GameIdentity.ref(games[j]))) parent[root(j)] = root(i)
            }
        }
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

    /**
     * The same game entered twice on the same platform (an account import next to the entry the user
     * already had): same IGDB id, or same title without a conflicting id or year. An entry without a
     * cover is a poor IGDB match, so it also joins a same-titled one (or one with the same name before
     * ":", like "Arise" and "Arise: A Simple Story") whatever its id. Each group: the entry to keep (the
     * oldest one, which carries the user's own status and score) and the ones to fold into it.
     */
    fun samePlatform(games: List<Game>): List<Pair<Game, List<Game>>> =
        games.groupBy { it.platform }.values.flatMap { onPlatform ->
            val parent = IntArray(onPlatform.size) { it }
            fun root(i: Int): Int {
                var r = i
                while (parent[r] != r) r = parent[r]
                return r
            }
            for (i in onPlatform.indices) for (j in i + 1 until onPlatform.size) {
                if (sameEntry(onPlatform[i], onPlatform[j])) parent[root(j)] = root(i)
            }
            onPlatform.indices.groupBy(::root).values.filter { it.size > 1 }.map { idx ->
                val group = idx.map { onPlatform[it] }.sortedWith(compareBy<Game>({ it.addedAt ?: 0L }, { it.id }))
                group.first() to group.drop(1)
            }
        }

    private fun sameEntry(a: Game, b: Game): Boolean {
        val ida = GameIdentity.igdbId(a)
        val idb = GameIdentity.igdbId(b)
        if (ida != null && ida == idb) return true
        val ka = titleKey(a.title)
        if (ka.isEmpty()) return false
        val sameTitle = ka == titleKey(b.title)
        if (sameTitle && GameIdentity.compatible(GameIdentity.ref(a), GameIdentity.ref(b))) return true
        val noCover = a.coverUrl.isNullOrBlank() || b.coverUrl.isNullOrBlank()
        return noCover && (sameTitle || baseKey(a.title) == baseKey(b.title))
    }

    private fun baseKey(title: String) = titleKey(title.split(':', '–', '—').first())

    /**
     * [keep] with [other] folded in: what the user set on [keep] (status, score, notes) wins; empty
     * fields are filled from [other]; a platinum or a "played" on either counts.
     */
    fun merge(keep: Game, other: Game): Game {
        val played = keep.played || other.played
        return keep.copy(
            coverUrl = keep.coverUrl?.takeIf { it.isNotBlank() } ?: other.coverUrl,
            score = if (keep.score > 0) keep.score else other.score,
            played = played,
            platinumed = keep.platinumed || other.platinumed,
            dropped = when {
                keep.platinumed || other.platinumed -> false
                keep.played -> keep.dropped
                else -> other.dropped
            },
            playing = keep.playing || other.playing,
            wishlist = keep.wishlist && other.wishlist && !played,
            genres = keep.genres ?: other.genres,
            themes = keep.themes ?: other.themes,
            scoreDetails = keep.scoreDetails ?: other.scoreDetails,
            finishedAt = keep.finishedAt ?: other.finishedAt.takeIf { played },
            hours = listOfNotNull(keep.hours, other.hours).maxOrNull(),
            igdbId = keep.igdbId?.takeIf { it > 0 } ?: other.igdbId?.takeIf { it > 0 } ?: keep.igdbId ?: other.igdbId,
            timeToBeat = keep.timeToBeat ?: other.timeToBeat,
            releaseDate = keep.releaseDate ?: other.releaseDate,
            franchise = keep.franchise ?: other.franchise,
        )
    }
}

data class QueueTime(val hours: Double, val withData: Int, val total: Int)
