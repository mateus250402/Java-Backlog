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

    private const val FIELDS = "fields name, platforms.name, first_release_date, cover.url, genres.name, themes.name, summary, aggregated_rating, aggregated_rating_count, rating, rating_count, total_rating, total_rating_count; "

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
        return FIELDS + "where total_rating >= 70 & total_rating_count > 25" +
            prefFilter(genreIds, themeIds) + minDate(minYear) + maxDate(maxYear) +
            "; limit $limit; offset $offset; sort total_rating desc;"
    }

    /** Well rated games that few people have rated: the "hidden gems". */
    fun gems(genres: List<WeightedEntry>, themes: List<WeightedEntry>, minYear: Int?, maxYear: Int?, offset: Int = 0): String {
        val genreIds = genres.mapNotNull { GENRE_MAP[it.name] }
        val themeIds = themes.mapNotNull { THEME_MAP[it.name] }
        return FIELDS + "where total_rating >= 80 & total_rating_count >= 8 & total_rating_count <= 120" +
            prefFilter(genreIds, themeIds) + minDate(minYear) + maxDate(maxYear) +
            "; limit 200; offset $offset; sort total_rating desc;"
    }

    /** Looks up the user's favorites by exact name (case ignored) to read their IGDB similar games. */
    fun similarOf(titles: List<String>): String {
        val clauses = titles.map { it.replace("\"", "").replace("\\", "") }.filter { it.isNotBlank() }
            .joinToString(" | ") { "name ~ \"$it\"" }
        return "fields name, similar_games; where $clauses; limit 100;"
    }

    fun byIds(ids: Collection<Long>, minYear: Int?, maxYear: Int?): String {
        val min = if (minYear != null) " & first_release_date >= ${timestamp(minYear)}" else ""
        return FIELDS + "where id = (${ids.joinToString(",")})" + min + maxDate(maxYear) + "; limit 500;"
    }

    fun trending(minYear: Int?, maxYear: Int?): String =
        FIELDS + "where first_release_date > 1640995200 & total_rating_count > 10" +
            minDate(minYear) + maxDate(maxYear) + "; limit 200; sort total_rating_count desc;"

    fun acclaimed(minYear: Int?, maxYear: Int?): String =
        FIELDS + "where total_rating >= 85 & total_rating_count > 300" +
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

    fun parse(body: String): List<GameResult> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyList()
        return root.mapNotNull { node -> runCatching { parseGame(node.jsonObject) }.getOrNull() }
    }

    /** Parses a [similarOf] response into (name, similar game ids). */
    fun parseSimilar(body: String): List<Pair<String, List<Long>>> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyList()
        return root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val ids = (obj["similar_games"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.longOrNull }.orEmpty()
            name to ids
        }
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

    fun bestMatch(results: List<GameResult>, title: String): GameResult? =
        results.firstOrNull { it.name.equals(title, ignoreCase = true) } ?: results.firstOrNull()
}
