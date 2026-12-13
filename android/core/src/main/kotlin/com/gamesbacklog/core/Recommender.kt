package com.gamesbacklog.core

import kotlin.math.ln
import kotlin.random.Random

data class RecommendationResult(
    val trending: List<GameResult>,
    val recommended: List<GameResult>,
    val acclaimed: List<GameResult> = emptyList(),
) {
    val isEmpty: Boolean get() = trending.isEmpty() && recommended.isEmpty() && acclaimed.isEmpty()

    fun without(game: GameResult) = RecommendationResult(trending - game, recommended - game, acclaimed - game)

    fun withoutTitle(title: String): RecommendationResult {
        val keep: (GameResult) -> Boolean = { !it.name.equals(title, ignoreCase = true) }
        return RecommendationResult(trending.filter(keep), recommended.filter(keep), acclaimed.filter(keep))
    }
}

object Recommender {

    private val SECONDARY_CONTENT = listOf(
        " dlc", " bundle", " expansion", " season pass",
        " soundtrack", " artbook", " skin pack", " pass ", " pack",
    )

    fun preferences(games: List<Game>): Pair<List<WeightedEntry>, List<WeightedEntry>> {
        val processed = games.map { if (it.played) it else it.copy(score = 7.5) }
        val genres = rankByPreference(processStats(processed) { it.genres }).take(5)
        val themes = rankByPreference(processStats(processed) { it.themes }).take(5)
        return genres to themes
    }

    fun buildResult(
        owned: List<Game>,
        ignoredTitles: List<String>,
        rawPreferred: List<GameResult>,
        rawTrending: List<GameResult>,
        genres: List<WeightedEntry>,
        themes: List<WeightedEntry>,
        rawAcclaimed: List<GameResult> = emptyList(),
        random: Random = Random.Default,
    ): RecommendationResult {
        val exclude = owned.map { it.title } + ignoredTitles
        val visible = { g: GameResult -> isNewGame(exclude, g) && !isAndroidOnly(g) }

        val recommended = rawPreferred.filter(visible)
            .sortedByDescending { matchScore(it, genres, themes) }
            .take(30)
            .shuffled(random)
            .take(21)
        val trending = rawTrending.filter(visible).shuffled(random).take(18)
        val shown = (recommended + trending).map { it.name }.toSet()
        val acclaimed = rawAcclaimed.filter(visible).filter { it.name !in shown }.take(40).shuffled(random).take(12)
        return RecommendationResult(trending, recommended, acclaimed)
    }

    fun processStats(games: List<Game>, field: (Game) -> String?): List<StatEntry> {
        val stats = LinkedHashMap<String, DoubleArray>()
        for (game in games) {
            val value = field(game)
            if (value.isNullOrBlank()) continue
            for (item in value.split(",")) {
                val name = item.trim()
                if (name.isEmpty()) continue
                val entry = stats.getOrPut(name) { DoubleArray(2) }
                entry[0] += 1.0
                entry[1] += game.score
            }
        }
        return stats.map { (k, v) -> StatEntry(k, v[0].toInt(), v[1]) }.sortedByDescending { it.count }
    }

    fun rankByPreference(stats: List<StatEntry>): List<WeightedEntry> = stats.map { s ->
        val avg = if (s.count > 0) s.scoreSum / s.count else 0.0
        val volume = ln(s.count + 1.0) / ln(2.0) * 3.0
        val weight = if (s.name.trim().equals("action", ignoreCase = true)) 0.0 else volume + avg * 1.2
        WeightedEntry(s.name, weight)
    }.sortedByDescending { it.weight }

    fun matchScore(game: GameResult, genres: List<WeightedEntry>, themes: List<WeightedEntry>): Double {
        fun score(values: List<String>, weights: List<WeightedEntry>) = values.sumOf { v ->
            weights.filter { it.name.equals(v.trim(), ignoreCase = true) }.sumOf { it.weight }
        }
        return score(game.genres, genres) + score(game.themes, themes)
    }

    fun isNewGame(excludeTitles: List<String>, candidate: GameResult): Boolean {
        val recName = candidate.name.lowercase()
        if (SECONDARY_CONTENT.any { recName.contains(it) }) return false
        val recBase = cleanName(recName)
        for (owned in excludeTitles) {
            val ownedLower = owned.lowercase()
            val ownedBase = cleanName(ownedLower)
            if (recName == ownedLower) return false
            if (recBase.length > 5 && recBase == ownedBase) return false
            if (ownedBase.length > 5 && ownedBase.contains(recBase)) return false
            if (recBase.length > 5 && recBase.contains(ownedBase)) return false
        }
        return true
    }

    fun isAndroidOnly(game: GameResult): Boolean {
        val platforms = game.platforms.map { it.lowercase() }
        return platforms.isNotEmpty() && platforms.all { it == "android" }
    }

    private fun cleanName(name: String): String = name
        .replace(": wild hunt", "").replace("wild hunt", "")
        .replace(" edition", "").replace(" definitive", "")
        .replace(" remastered", "").replace(" remaster", "")
        .replace(" anthology", "").replace(" special", "")
        .replace(" deluxe", "").replace(" gold", "")
        .replace(" complete", "").replace(" game of the year", "")
        .replace(" - ", " ").replace(":", "")
        .replace(" goty", "")
        .trim()
}
