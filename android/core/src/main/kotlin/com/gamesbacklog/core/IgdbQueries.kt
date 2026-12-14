package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

object IgdbQueries {

    private val FIELD_LIST = listOf(
        "id", "name", "platforms.name", "first_release_date", "cover.url", "genres.name", "themes.name", "summary",
        "aggregated_rating", "aggregated_rating_count", "rating", "rating_count", "total_rating", "total_rating_count",
    )
    private val FIELDS = "fields " + FIELD_LIST.joinToString(", ") + "; "

    private val GENRE_MAP = mapOf(
        "Point-and-click" to "2", "Fighting" to "4", "Shooter" to "5", "Music" to "7",
        "Platform" to "8", "Puzzle" to "9", "Racing" to "10", "Real Time Strategy (RTS)" to "11",
        "Role-playing (RPG)" to "12", "Simulator" to "13", "Sport" to "14", "Strategy" to "15",
        "Turn-based strategy (TBS)" to "16", "Tactical" to "24", "Hack and slash/Beat 'em up" to "25",
        "Quiz/Trivia" to "26", "Pinball" to "30", "Adventure" to "31", "Indie" to "32",
        "Arcade" to "33", "Visual Novel" to "34", "Card & Board Game" to "35", "MOBA" to "36",
    )

    private val THEME_MAP = mapOf(
        "Fantasy" to "17", "Science fiction" to "18", "Horror" to "19", "Comedy" to "20",
        "Survival" to "21", "Historical" to "22", "Business" to "23", "Stealth" to "27",
        "Drama" to "31", "Non-fiction" to "32", "Sandbox" to "33", "Educational" to "34",
        "Kids" to "35", "Open world" to "38", "Warfare" to "39", "Party" to "40",
        "4X (explore, expand, exploit, and exterminate)" to "41", "Erotic" to "42", "Mystery" to "43",
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun search(name: String): String {
        val clean = FormatUtil.removeAccents(name).replace("\"", "")
        return FIELDS + "search \"" + clean + "\"; limit 20;"
    }

    fun byId(id: Long): String = FIELDS + "where id = $id; limit 1;"

    /** Games named exactly [title] (case ignored). Works inside multiquery, unlike some search forms. */
    fun byName(title: String): String {
        val clean = title.replace("\\", "").replace("\"", "")
        return FIELDS + "where name ~ \"$clean\"; limit 10;"
    }

    fun preferred(
        genres: List<WeightedEntry>,
        themes: List<WeightedEntry>,
        minYear: Int?,
        maxYear: Int?,
        offset: Int = 0,
        limit: Int = 500,
    ): String {
        val genreIds = genres.mapNotNull { GENRE_MAP[it.name] }
        val themeIds = themes.mapNotNull { THEME_MAP[it.name] }
        return FIELDS + "where total_rating >= 70 & total_rating_count > 25 & version_parent = null" +
            prefFilter(genreIds, themeIds) + minDate(minYear) + maxDate(maxYear) +
            "; limit $limit; offset $offset; sort total_rating desc;"
    }

    /** Well rated games that few people have rated: the "hidden gems". */
    fun gems(genres: List<WeightedEntry>, themes: List<WeightedEntry>, minYear: Int?, maxYear: Int?, offset: Int = 0): String {
        val genreIds = genres.mapNotNull { GENRE_MAP[it.name] }
        val themeIds = themes.mapNotNull { THEME_MAP[it.name] }
        return FIELDS + "where total_rating >= 80 & total_rating_count >= 8 & total_rating_count <= 120 & version_parent = null" +
            prefFilter(genreIds, themeIds) + minDate(minYear) + maxDate(maxYear) +
            "; limit 200; offset $offset; sort total_rating desc;"
    }

    /** Looks up the user's favorites by exact name (case ignored), with their IGDB similar games expanded. */
    fun similarOf(titles: List<String>): String {
        val clauses = titles.map { it.replace("\"", "").replace("\\", "") }.filter { it.isNotBlank() }
            .joinToString(" | ") { "name ~ \"$it\"" }
        val nested = (listOf("id") + FIELD_LIST).distinct().joinToString(", ") { "similar_games.$it" }
        return "fields name, $nested; where $clauses; limit 50;"
    }

    /** Several games queries in one request (IGDB allows up to 10). */
    fun multi(queries: List<Pair<String, String>>): String =
        queries.joinToString("\n") { (name, query) -> "query games \"$name\" { $query };" }

    /** Like [multi], for queries on any endpoint (games, game_time_to_beats...). */
    fun multiOn(queries: List<NamedQuery>): String =
        queries.joinToString("\n") { q -> "query ${q.endpoint} \"${q.name}\" { ${q.query} };" }

    /** Time to beat of these games (endpoint game_time_to_beats). */
    fun timeToBeat(ids: Collection<Long>): String =
        "fields game_id, hastily, normally, completely, count; where game_id = (${ids.joinToString(",")}); limit 500;"

    fun parseTimeToBeat(body: String): Map<Long, TimeToBeat> =
        (runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray)?.let { parseTimeToBeat(it) }.orEmpty()

    internal fun parseTimeToBeat(root: JsonArray): Map<Long, TimeToBeat> = root.mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        val id = obj["game_id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        fun hours(key: String) = obj[key]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 }?.let { it / 3600.0 }
        id to TimeToBeat(hours("hastily"), hours("normally"), hours("completely"), obj["count"]?.jsonPrimitive?.intOrNull ?: 0)
    }.toMap()

    /** Parses a [multi] response into name → result array. */
    fun parseMulti(body: String): MultiResult = MultiResult(parseMultiRaw(body))

    private fun parseMultiRaw(body: String): Map<String, JsonArray> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyMap()
        return root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            name to (obj["result"] as? JsonArray ?: JsonArray(emptyList()))
        }.toMap()
    }

    /** Retro games matching the user's top genres/themes, at a random depth of the ranking. */
    fun retro(genres: List<WeightedEntry>, themes: List<WeightedEntry>, offset: Int = 0): String {
        val genreIds = genres.mapNotNull { GENRE_MAP[it.name] }
        val themeIds = themes.mapNotNull { THEME_MAP[it.name] }
        return FIELDS + "where platforms = (${RetroPlatforms.IDS.joinToString(",")}) & total_rating >= 70" +
            " & total_rating_count > 10 & version_parent = null" + prefFilter(genreIds, themeIds) +
            "; limit 200; offset $offset; sort total_rating desc;"
    }

    /** Best rated retro classics regardless of taste, for variety. */
    fun retroClassics(offset: Int = 0): String =
        FIELDS + "where platforms = (${RetroPlatforms.IDS.joinToString(",")}) & total_rating >= 80" +
            " & total_rating_count > 40 & version_parent = null; limit 100; offset $offset; sort total_rating desc;"

    fun trending(minYear: Int?, maxYear: Int?): String =
        FIELDS + "where first_release_date > 1640995200 & total_rating_count > 10 & version_parent = null" +
            minDate(minYear) + maxDate(maxYear) + "; limit 200; sort total_rating_count desc;"

    fun acclaimed(minYear: Int?, maxYear: Int?): String =
        FIELDS + "where total_rating >= 85 & total_rating_count > 300 & version_parent = null" +
            minDate(minYear) + maxDate(maxYear) + "; limit 300; sort total_rating desc;"

    private fun prefFilter(genreIds: List<String>, themeIds: List<String>): String = when {
        genreIds.isNotEmpty() && themeIds.isNotEmpty() ->
            " & (genres = (${genreIds.joinToString(",")}) | themes = (${themeIds.joinToString(",")}))"
        genreIds.isNotEmpty() -> " & genres = (${genreIds.joinToString(",")})"
        themeIds.isNotEmpty() -> " & themes = (${themeIds.joinToString(",")})"
        else -> ""
    }

    private fun minDate(minYear: Int?) =
        if (minYear != null) " & first_release_date >= ${timestamp(minYear)}" else " & first_release_date >= 1104537600"

    private fun maxDate(maxYear: Int?) =
        if (maxYear != null) " & first_release_date <= ${timestamp(maxYear) + 31535999}" else ""

    private fun timestamp(year: Int): Long = (year - 1970).toLong() * 31536000 + 86400

    fun parse(body: String): List<GameResult> =
        (runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray)?.let { parse(it) }.orEmpty()

    internal fun parse(root: JsonArray): List<GameResult> =
        root.mapNotNull { node -> runCatching { parseGame(node.jsonObject) }.getOrNull() }

    /** Parses a [similarOf] result into (favorite name, its similar games). */
    internal fun parseSimilar(root: JsonArray): List<Pair<String, List<GameResult>>> = root.mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        name to parse((obj["similar_games"] as? JsonArray) ?: JsonArray(emptyList()))
    }

    private fun parseGame(node: JsonObject): GameResult {
        fun names(key: String) = (node[key] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
            ?: emptyList()

        val cover = (node["cover"] as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
        return GameResult(
            name = node["name"]!!.jsonPrimitive.content,
            platforms = names("platforms"),
            year = node["first_release_date"]?.jsonPrimitive?.longOrNull?.let(FormatUtil::timestampToYear),
            coverUrl = cover?.let { "https:" + it.replace("t_thumb", "t_720p") },
            genres = names("genres"),
            themes = names("themes"),
            summary = node["summary"]?.jsonPrimitive?.contentOrNull,
            releaseDate = node["first_release_date"]?.jsonPrimitive?.longOrNull,
            criticRating = node["aggregated_rating"]?.jsonPrimitive?.doubleOrNull,
            criticCount = node["aggregated_rating_count"]?.jsonPrimitive?.intOrNull,
            userRating = node["rating"]?.jsonPrimitive?.doubleOrNull,
            userCount = node["rating_count"]?.jsonPrimitive?.intOrNull,
            id = node["id"]?.jsonPrimitive?.longOrNull,
            totalRating = node["total_rating"]?.jsonPrimitive?.doubleOrNull,
            totalRatingCount = node["total_rating_count"]?.jsonPrimitive?.intOrNull,
        )
    }

    /**
     * The search result that is this game. Same-name games (God of War 2005 vs 2018) are told apart by
     * the cover saved when the game was added, then by platform (Retro = released up to [RETRO_LAST_YEAR]).
     */
    fun bestMatch(results: List<GameResult>, title: String, coverUrl: String? = null, platform: String? = null): GameResult? {
        coverKey(coverUrl)?.let { key -> results.firstOrNull { coverKey(it.coverUrl) == key }?.let { return it } }
        val named = results.filter { it.name.equals(title, ignoreCase = true) }.ifEmpty { return results.firstOrNull() }
        val byPlatform = when (platform) {
            null -> null
            RETRO -> named.firstOrNull { it.year != null && it.year <= RETRO_LAST_YEAR }
            else -> named.firstOrNull { r -> r.platforms.any { it.contains(platform, ignoreCase = true) } }
        }
        return byPlatform ?: named.first()
    }

    /** IGDB image id from a cover URL, ignoring size (t_thumb, t_cover_big...) and extension. */
    fun coverKey(url: String?): String? =
        url?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }

    const val RETRO_LAST_YEAR = 2006
}

/** One named query of a multiquery request. */
data class NamedQuery(val name: String, val query: String, val endpoint: String = "games")

/** IGDB time to beat, in hours (null when nobody reported it). */
data class TimeToBeat(val hastily: Double?, val normally: Double?, val completely: Double?, val count: Int = 0) {
    /** Main story at a normal pace; falls back to the rushed time, then the 100% time. */
    val main: Double? get() = normally ?: hastily ?: completely
}

/** A parsed multiquery response; keeps the JSON types inside core. */
class MultiResult internal constructor(private val results: Map<String, JsonArray>) {
    fun games(name: String): List<GameResult> = results[name]?.let { IgdbQueries.parse(it) }.orEmpty()

    fun timeToBeat(name: String): Map<Long, TimeToBeat> = results[name]?.let { IgdbQueries.parseTimeToBeat(it) }.orEmpty()

    /** For a [IgdbQueries.similarOf] query: (favorite name, its similar games). */
    fun similar(name: String): List<Pair<String, List<GameResult>>> =
        results[name]?.let { IgdbQueries.parseSimilar(it) }.orEmpty()
}
