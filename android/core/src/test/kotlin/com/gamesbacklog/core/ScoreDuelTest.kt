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
    fun scoresSpreadFromFourToTen() {
        assertEquals(10.0, ScoreDuel.scoreForRank(0, 13))
        assertEquals(4.0, ScoreDuel.scoreForRank(12, 13))
        assertEquals(7.0, ScoreDuel.scoreForRank(6, 13))
    }

    @Test
    fun fewDuelsKeepCloseToCurrentScore() {
        assertEquals(7.5, ScoreDuel.blend(9.0, 4.0, 2))
        assertEquals(6.5, ScoreDuel.blend(9.0, 4.0, 4))
        assertTrue(ScoreDuel.blend(9.0, 4.0, 40) < 5.0)
    }

    @Test
    fun acceptedScoresBlendFromTheOriginal() {
        val games = (1L..5L).map { game(it, 9.0) }
        var r = emptyMap<Long, DuelRating>()
        repeat(3) { r = ScoreDuel.record(r, games[4], games[0]) }
        val accepted = games.map { if (it.id == 1L) it.copy(score = 4.0) else it }
        val s = ScoreDuel.suggestions(accepted, r, originals = mapOf(1L to 9.0))
        assertEquals(ScoreDuel.blend(9.0, 4.0, 3), s.last().suggested)
        assertEquals(4.0, s.last().current)
    }

    @Test
    fun restoresScoresFromBackup() {
        val now = listOf(game(1, 5.0), game(2, 8.0), Game(id = 9, title = "Other", score = 4.0, played = true))
        val backup = listOf(game(1, 9.0), game(2, 8.0), Game(id = 3, title = "Other", score = 8.5, played = true))
        val restored = ScoreDuel.restoreScores(now, backup)
        assertEquals(mapOf(1L to 9.0, 9L to 8.5), restored.associate { it.id to it.score })
    }

    @Test
    fun scoresRoundTrip() {
        val m = mapOf(1L to 8.5, 2L to 10.0)
        assertEquals(m, ScoreDuel.parseScores(ScoreDuel.serializeScores(m)))
    }

    @Test
    fun suggestionsFollowDuelsAndNeedEnoughOfThem() {
        val games = (1L..5L).map { game(it, 9.0) }
        var r = emptyMap<Long, DuelRating>()
        repeat(3) { r = ScoreDuel.record(r, games[4], games[0]) }
        val s = ScoreDuel.suggestions(games, r)
        assertEquals(listOf(5L, 1L), s.map { it.game.id })
        assertEquals(ScoreDuel.blend(9.0, 10.0, 3), s.first().suggested)
        assertEquals(ScoreDuel.blend(9.0, 4.0, 3), s.last().suggested)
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
