package com.gamesbacklog.core

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A game named in a backup or a link. The title alone is not enough: God of War (2005) and
 * God of War (2018) have exactly the same name, so the IGDB id and the release year go along when known.
 */
@Serializable
data class GameRef(val title: String, val igdbId: Long? = null, val year: Int? = null)

/** Tells games apart by IGDB id first, then by title (case, accents and symbols ignored) and release year. */
object GameIdentity {

    fun igdbId(game: Game): Long? = game.igdbId?.takeIf { it > 0 }

    fun year(game: Game): Int? = yearOf(game.releaseDate)

    fun yearOf(epochSeconds: Long?): Int? =
        epochSeconds?.takeIf { it != NO_RELEASE_DATE }?.let { Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC).year }

    /** Epoch seconds of Jan 1st of [year], for games that only carry the year (friend links). */
    fun yearStart(year: Int): Long = LocalDate.of(year, 1, 1).atStartOfDay(ZoneOffset.UTC).toEpochSecond()

    fun ref(game: Game) = GameRef(game.title.trim(), igdbId(game), year(game))

    fun key(title: String): String = ShareLink.titleKey(title).ifEmpty { title.trim().lowercase() }

    /** Same game: same IGDB id when both have one; otherwise same title, unless the release years differ. */
    fun same(a: GameRef, b: GameRef): Boolean = key(a.title) == key(b.title) && compatible(a, b) ||
        a.igdbId != null && a.igdbId == b.igdbId

    fun same(a: Game, b: Game): Boolean = same(ref(a), ref(b))

    /** Two same-titled entries that may be the same game: nothing (id or year) says they are different. */
    internal fun compatible(a: GameRef, b: GameRef): Boolean {
        if (a.igdbId != null && b.igdbId != null) return a.igdbId == b.igdbId
        return a.year == null || b.year == null || a.year == b.year
    }

    /** Games looked up by [GameRef]; titles are normalized once, so big backups stay fast. */
    class Index(games: List<Game> = emptyList()) {
        private val byKey = HashMap<String, MutableList<Pair<Game, GameRef>>>()
        private val byId = HashMap<Long, MutableList<Game>>()

        init { games.forEach(::add) }

        fun add(game: Game) {
            val ref = ref(game)
            byKey.getOrPut(key(game.title)) { mutableListOf() } += game to ref
            ref.igdbId?.let { byId.getOrPut(it) { mutableListOf() } += game }
        }

        /** Every game that may be [ref]: the one with its IGDB id, else same title without a conflicting id or year. */
        fun find(ref: GameRef): List<Game> {
            ref.igdbId?.let { byId[it] }?.let { return it.toList() }
            return byKey[key(ref.title)].orEmpty().filter { compatible(ref, it.second) }.map { it.first }
        }

        fun find(game: Game): List<Game> = find(ref(game))
    }
}
