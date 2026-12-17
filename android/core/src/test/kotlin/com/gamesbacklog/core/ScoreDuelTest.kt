package com.gamesbacklog.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScoreDuelTest {
    private fun game(id: Long, score: Double, played: Boolean = true) = Game(id = id, title = "G$id", score = score, played = played)

    @Test
    fun onlyPlayedGamesWithScoreDuel() {
        val games = listOf(game(1, 8.0), game(2, 0.0), game(3, 9.0, played = false))
        assertEquals(listOf(1L), ScoreDuel.eligible(games).map { it.id })
    }

    @Test
    fun winnerGainsWhatLoserLoses() {
        val a = game(1, 8.0)
        val b = game(2, 8.0)
        val r = ScoreDuel.record(emptyMap(), b, a)
        assertTrue(r.getValue(2).rating > r.getValue(1).rating)
        assertEquals(2 * ScoreDuel.seed(8.0), r.getValue(1).rating + r.getValue(2).rating, 1e-9)
        assertEquals(1, r.getValue(1).duels)
        val draw = ScoreDuel.record(emptyMap(), a, b, draw = true)
        assertEquals(draw.getValue(1).rating, draw.getValue(2).rating, 1e-9)
    }

    @Test
    fun scoresSpreadFromThreeToTen() {
        assertEquals(10.0, ScoreDuel.scoreForRank(0, 15))
        assertEquals(3.0, ScoreDuel.scoreForRank(14, 15))
        assertEquals(6.5, ScoreDuel.scoreForRank(7, 15))
    }

    @Test
    fun suggestionsFollowDuelsAndNeedEnoughOfThem() {
        val games = (1L..5L).map { game(it, 9.0) }
        var r = emptyMap<Long, DuelRating>()
        repeat(3) { r = ScoreDuel.record(r, games[4], games[0]) }
        val s = ScoreDuel.suggestions(games, r)
        assertEquals(listOf(5L, 1L), s.map { it.game.id })
        assertEquals(10.0, s.first().suggested)
        assertEquals(3.0, s.last().suggested)
    }

    @Test
    fun nextPairStartsWithLeastDuelledGame() {
        val games = (1L..6L).map { game(it, it.toDouble() + 3) }
        val r = ScoreDuel.record(emptyMap(), games[0], games[1])
        val pair = assertNotNull(ScoreDuel.nextPair(games, r, random = Random(1)))
        assertNotEquals(pair.first.id, pair.second.id)
        assertTrue(listOf(pair.first, pair.second).any { it.id !in r })
    }

    @Test
    fun ratingsRoundTrip() {
        val r = mapOf(1L to DuelRating(1523.456, 3), 7L to DuelRating(1400.0, 1))
        val back = ScoreDuel.parse(ScoreDuel.serialize(r))
        assertEquals(1523.46, back.getValue(1).rating, 1e-9)
        assertEquals(3, back.getValue(1).duels)
        assertEquals(emptyMap(), ScoreDuel.parse(""))
    }
}
