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
    const val MIN_GAMES = 2

    private val json = Json { ignoreUnknownKeys = true }

    /** IGDB games query: franchise data of these games (up to 500 ids). */
    fun query(ids: Collection<Long>): String =
        "fields id, franchise.name, franchises.name, collections.name; where id = (${ids.joinToString(",")}); limit 500;"

    /** IGDB id to franchise name; "" when IGDB has none for that game. */
    fun parse(body: String): Map<Long, String> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyMap()
        return root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            fun name(o: Any?) = (o as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            fun names(key: String) = (obj[key] as? JsonArray)?.mapNotNull(::name).orEmpty()
            // Main franchise, then any franchise, then the series ("collections").
            id to (name(obj["franchise"]) ?: names("franchises").firstOrNull() ?: names("collections").firstOrNull() ?: "")
        }.toMap()
    }

    /** Franchises with at least [MIN_GAMES] of [games], sorted by name. */
    fun group(games: List<Game>): List<Franchise> {
        val groups = LinkedHashMap<String, MutableList<Game>>()
        val names = HashMap<String, String>()
        // 1. IGDB franchises.
        for (g in games) {
            val f = g.franchise?.trim().orEmpty()
            if (f.isEmpty()) continue
            val key = key(f)
            groups.getOrPut(key) { mutableListOf() }.add(g)
            names.putIfAbsent(key, f)
        }
        // Title keys of games already in an IGDB franchise, so "God of War Ragnarök" without IGDB data
        // still finds "God of War".
        val byTitle = HashMap<String, String>()
        groups.forEach { (k, list) -> list.forEach { byTitle.putIfAbsent(titleKey(it.title), k) } }
        val igdbKeys = groups.keys.toList()
        // 2. Title fallback for the rest.
        for (g in games) {
            if (!g.franchise.isNullOrBlank()) continue
            val tk = titleKey(g.title)
            if (tk.length < 3) continue
            val key = when {
                tk in groups -> tk
                tk in byTitle -> byTitle.getValue(tk)
                // "God of War Ragnarök" goes under the "God of War" franchise.
                else -> igdbKeys.filter { tk.startsWith("$it ") }.maxByOrNull { it.length } ?: "t:$tk"
            }
            groups.getOrPut(key) { mutableListOf() }.add(g)
            names.putIfAbsent(key, titleBase(g.title))
        }
        return groups.filter { it.value.size >= MIN_GAMES }
            .map { (k, list) -> Franchise(names.getValue(k), list.map { it.id }.toSet()) }
            .sortedBy { key(it.name).removePrefix("the ") }
    }

    /** Case, accents and symbols ignored. */
    fun key(name: String): String =
        FormatUtil.removeAccents(name).lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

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
