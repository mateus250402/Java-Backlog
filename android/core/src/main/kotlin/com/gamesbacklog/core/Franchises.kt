package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** A series the user owns at least two games of, like "God of War" or "The Legend of Zelda". */
data class Franchise(val name: String, val gameIds: Set<Long>)

/**
 * Automatic franchises: IGDB's franchise of each game first (stored per game), the title as fallback
 * ("Dark Souls III" and "Dark Souls: Remastered" both go under "Dark Souls").
 */
object Franchises {
    /** A franchise only shows up as a filter with at least this many games. */
    const val MIN_GAMES = 3

    /** Separates the names stored in [Game.franchise]. */
    const val SEP = "|"

    private val json = Json { ignoreUnknownKeys = true }

    /** IGDB games query: franchise data of these games (up to 500 ids). */
    fun query(ids: Collection<Long>): String =
        "fields id, franchise.name, franchises.name, collections.name; where id = (${ids.joinToString(",")}); limit 500;"

    /**
     * IGDB id to the game's franchise names joined by [SEP] (main franchise first, then other franchises,
     * then series); "" when IGDB has none. All names are kept so [group] can pick the broadest one.
     */
    fun parse(body: String): Map<Long, String> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyMap()
        return root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            fun name(o: Any?) = (o as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
                ?.replace(SEP, " ")?.trim()?.takeIf { it.isNotEmpty() }
            fun names(key: String) = (obj[key] as? JsonArray)?.mapNotNull(::name).orEmpty()
            val all = (listOfNotNull(name(obj["franchise"])) + names("franchises") + names("collections"))
                .distinctBy(::key)
            id to all.joinToString(SEP)
        }.toMap()
    }

    /** Names stored for [game], main first. */
    fun names(game: Game): List<String> =
        game.franchise.orEmpty().split(SEP).map { it.trim() }.filter { it.isNotEmpty() }

    /** Franchises with at least [MIN_GAMES] of [games], biggest first. */
    fun group(games: List<Game>): List<Franchise> {
        val display = HashMap<String, String>()
        // How many games carry each name: a game goes under its most shared one ("Marvel" over
        // "Spider-Man" when more games have it).
        val reach = HashMap<String, Int>()
        for (g in games) {
            names(g).forEach { display.putIfAbsent(key(it), it) }
            names(g).map(::key).distinct().forEach { reach[it] = (reach[it] ?: 0) + 1 }
        }
        val groups = HashMap<String, MutableList<Game>>()
        for (g in games) {
            val keys = names(g).map(::key).distinct()
            val best = keys.maxByOrNull { reach[it] ?: 0 } ?: continue
            groups.getOrPut(best) { mutableListOf() }.add(g)
        }
        // "Mario Bros." goes into "Mario": a name that extends a bigger franchise's name joins it.
        for (k in groups.keys.sortedByDescending { it.length }) {
            val list = groups[k] ?: continue
            val parent = groups.keys.filter { it != k && k.startsWith("$it ") }.maxByOrNull { it.length } ?: continue
            groups.getValue(parent).addAll(list)
            groups.remove(k)
        }
        // Title keys of games already in an IGDB franchise, so a game without IGDB data still finds it.
        val byTitle = HashMap<String, String>()
        groups.forEach { (k, list) -> list.forEach { byTitle.putIfAbsent(titleKey(it.title), k) } }
        val igdbKeys = groups.keys.toList()
        // Title fallback for the rest.
        for (g in games) {
            if (names(g).isNotEmpty()) continue
            val tk = titleKey(g.title)
            if (tk.length < 3) continue
            val key = when {
                tk in groups -> tk
                tk in byTitle -> byTitle.getValue(tk)
                // "God of War Ragnarök" goes under the "God of War" franchise.
                else -> igdbKeys.filter { tk.startsWith("$it ") }.maxByOrNull { it.length } ?: "t:$tk"
            }
            groups.getOrPut(key) { mutableListOf() }.add(g)
            display.putIfAbsent(key, titleBase(g.title))
        }
        return groups.filter { it.value.size >= MIN_GAMES }
            .map { (k, list) -> Franchise(DISPLAY[k] ?: display.getValue(k), list.map { it.id }.toSet()) }
            .sortedWith(compareByDescending<Franchise> { it.gameIds.size }.thenBy { key(it.name).removePrefix("the ") })
    }

    /** Case, accents and symbols ignored. */
    fun key(name: String): String {
        val k = FormatUtil.removeAccents(name).lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
        return ALIASES[k] ?: k
    }

    /** Series that changed name and stay one franchise (FIFA became EA Sports FC in 2023). */
    private val ALIASES = mapOf("ea sports fc" to "fifa", "ea fc" to "fifa")

    /** Name shown for a franchise that joins several names. */
    private val DISPLAY = mapOf("fifa" to "FIFA")

    /** [titleBase] as a [key]. */
    fun titleKey(title: String): String = key(titleBase(title))

    /**
     * The series part of a title: before a subtitle (":" or " - "), without a trailing number,
     * roman numeral, year or edition word. "Dark Souls III" and "Dark Souls: Remastered" give "Dark Souls".
     */
    fun titleBase(title: String): String {
        var t = title.split(':', '–', '—').first().split(" - ").first().trim()
        while (true) {
            val words = t.split(' ').filter { it.isNotEmpty() }
            if (words.size < 2) break
            val last = FormatUtil.removeAccents(words.last()).lowercase().trim('.', ',', '!', '?')
            if (last.matches(TRAILING)) t = words.dropLast(1).joinToString(" ") else break
        }
        return t.ifEmpty { title.trim() }
    }

    private val TRAILING = Regex(
        "\\d{1,4}|i{1,3}|iv|v|vi{1,3}|ix|x|remastered|remaster|remake|reloaded|redux|definitive|" +
            "edition|hd|deluxe|goty|collection|trilogy|origins|zero|anniversary",
    )
}
