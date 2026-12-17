package com.gamesbacklog.core

import kotlin.math.pow
import kotlin.random.Random

/** Elo rating of one game in the score duel, with how many duels it took part in. */
data class DuelRating(val rating: Double, val duels: Int)

/** A score the duel suggests for a game, next to its current one. */
data class DuelSuggestion(val game: Game, val current: Double, val suggested: Double, val duels: Int)

/**
 * "Duelo de notas": the user picks the better of two played games, an Elo rating ranks them,
 * and the ranking turns into scores spread from [MIN_SCORE] to [MAX_SCORE].
 * Ratings start from the current score, so a few duels already sort out the ties.
 * The suggestion leans on the current score while a game has few duels ([CONFIDENCE]).
 */
object ScoreDuel {
    const val MIN_SCORE = 4.0
    const val MAX_SCORE = 10.0

    /** Duels a game needs before its suggested score is shown. */
    const val MIN_DUELS = 2
    /** Duels at which the ranking and the current score weigh the same. */
    const val CONFIDENCE = 4.0
    const val BASE = 1500.0
    private const val PER_POINT = 60.0
    private const val K = 32.0

    /** Games that can duel: played ones that already have a score. */
    fun eligible(games: List<Game>): List<Game> = games.filter { it.played && it.score > 0.0 }

    fun seed(score: Double): Double = BASE + (score - 6.5) * PER_POINT

    fun rating(game: Game, ratings: Map<Long, DuelRating>): Double = ratings[game.id]?.rating ?: seed(game.score)

    /** Applies one duel. [draw] gives each game half a win. */
    fun record(ratings: Map<Long, DuelRating>, winner: Game, loser: Game, draw: Boolean = false): Map<Long, DuelRating> {
        val ra = rating(winner, ratings)
        val rb = rating(loser, ratings)
        val expected = 1.0 / (1.0 + 10.0.pow((rb - ra) / 400.0))
        val result = if (draw) 0.5 else 1.0
        val delta = K * (result - expected)
        return ratings +
            (winner.id to DuelRating(ra + delta, (ratings[winner.id]?.duels ?: 0) + 1)) +
            (loser.id to DuelRating(rb - delta, (ratings[loser.id]?.duels ?: 0) + 1))
    }

    /**
     * Picks the next pair: the game with the fewest duels, against one of the closest in rating,
     * which is where the ranking is least sure. [recent] holds pair keys to avoid repeating.
     */
    fun nextPair(
        games: List<Game>,
        ratings: Map<Long, DuelRating>,
        recent: Set<String> = emptySet(),
        random: Random = Random.Default,
    ): Pair<Game, Game>? {
        val pool = eligible(games)
        if (pool.size < 2) return null
        val fewest = pool.minOf { ratings[it.id]?.duels ?: 0 }
        val first = pool.filter { (ratings[it.id]?.duels ?: 0) == fewest }.random(random)
        val r = rating(first, ratings)
        val others = pool.filter { it.id != first.id }.sortedBy { kotlin.math.abs(rating(it, ratings) - r) }
        val fresh = others.filter { pairKey(first, it) !in recent }.ifEmpty { others }
        val second = fresh.take(NEIGHBOURS).random(random)
        return if (random.nextBoolean()) first to second else second to first
    }

    fun pairKey(a: Game, b: Game): String = listOf(a.id, b.id).sorted().joinToString("-")

    /** Spreads the ranking from [MIN_SCORE] (last) to [MAX_SCORE] (first), in half points. */
    fun scoreForRank(rank: Int, size: Int): Double {
        if (size <= 1) return MAX_SCORE
        val fraction = 1.0 - rank.toDouble() / (size - 1)
        return DetailedScore.roundHalf(MIN_SCORE + fraction * (MAX_SCORE - MIN_SCORE))
    }

    /**
     * Ranks every eligible game and returns the ones with [MIN_DUELS] or more, best first.
     * [originals] holds scores from before an accepted suggestion: the blend starts from them,
     * so accepting twice doesn't pull a score down twice.
     */
    fun suggestions(games: List<Game>, ratings: Map<Long, DuelRating>, originals: Map<Long, Double> = emptyMap()): List<DuelSuggestion> {
        val ranked = eligible(games).sortedWith(compareByDescending<Game> { rating(it, ratings) }.thenByDescending { it.score })
        return ranked.mapIndexedNotNull { i, g ->
            val duels = ratings[g.id]?.duels ?: 0
            if (duels < MIN_DUELS) null else DuelSuggestion(g, g.score, blend(originals[g.id] ?: g.score, scoreForRank(i, ranked.size), duels), duels)
        }
    }

    /** Mixes the current score with the ranking's, trusting the ranking more as duels add up. */
    fun blend(current: Double, ranked: Double, duels: Int): Double {
        val w = duels / (duels + CONFIDENCE)
        return DetailedScore.roundHalf(current * (1 - w) + ranked * w)
    }

    /**
     * Games of [games] whose score differs from the one in [backup], with the backup's score back.
     * Matches by id and title, or by title alone when the ids differ.
     */
    fun restoreScores(games: List<Game>, backup: List<Game>): List<Game> {
        val byId = backup.associateBy { it.id }
        val byTitle = backup.groupBy { it.title.trim().lowercase() }
        return games.mapNotNull { g ->
            val old = byId[g.id]?.takeIf { it.title.trim().equals(g.title.trim(), ignoreCase = true) }
                ?: byTitle[g.title.trim().lowercase()]?.singleOrNull { it.platform == g.platform }
                ?: return@mapNotNull null
            if (old.score <= 0.0 || old.score == g.score) null else g.copy(score = old.score, scoreDetails = old.scoreDetails)
        }
    }

    fun serializeScores(scores: Map<Long, Double>): String = scores.entries.joinToString(";") { "${it.key}:${it.value}" }

    fun parseScores(raw: String?): Map<Long, Double> =
        raw.orEmpty().split(";").mapNotNull { part ->
            val p = part.split(":")
            val id = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            id to (p.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null)
        }.toMap()

    fun serialize(ratings: Map<Long, DuelRating>): String =
        ratings.entries.joinToString(";") { (id, r) -> "$id:${"%.2f".format(java.util.Locale.ROOT, r.rating)}:${r.duels}" }

    fun parse(raw: String?): Map<Long, DuelRating> =
        raw.orEmpty().split(";").mapNotNull { part ->
            val p = part.split(":")
            val id = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            val rating = p.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
            id to DuelRating(rating, p.getOrNull(2)?.toIntOrNull() ?: 0)
        }.toMap()

    private const val NEIGHBOURS = 4
}
