package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CoreTest {

    private val games = listOf(
        Game(id = 1, title = "Zelda", platform = "Nintendo", played = true, score = 9.0, genres = "Adventure,RPG"),
        Game(id = 2, title = "Halo", platform = "Xbox", played = false, genres = "Shooter"),
        Game(id = 3, title = "Bloodborne", platform = "PlayStation", played = true, platinumed = true, score = 10.0, genres = "RPG"),
    )

    @Test
    fun filtersAndSorts() {
        assertEquals(listOf(3L, 2L, 1L), GameFilter.apply(games, BacklogFilter()).map { it.id })
        assertEquals(listOf("Halo"), GameFilter.apply(games, BacklogFilter(wantToPlay = true)).map { it.title })
        assertEquals(listOf("Bloodborne"), GameFilter.apply(games, BacklogFilter(platinumed = true)).map { it.title })
        assertEquals(listOf("Zelda"), GameFilter.apply(games, BacklogFilter(search = "zel")).map { it.title })
        assertEquals(listOf(3L, 1L, 2L), GameFilter.apply(games, BacklogFilter(sort = SortOrder.SCORE)).map { it.id })
        assertEquals(listOf("Bloodborne", "Halo", "Zelda"), GameFilter.apply(games, BacklogFilter(sort = SortOrder.ALPHA)).map { it.title })
    }

    @Test
    fun ranksPreferences() {
        val (genres, _) = Recommender.preferences(games)
        assertEquals("RPG", genres.first().name)
    }

    @Test
    fun excludesOwnedAndDlc() {
        assertFalse(Recommender.isNewGame(listOf("The Witcher 3"), GameResult("The Witcher 3: Wild Hunt")))
        assertFalse(Recommender.isNewGame(emptyList(), GameResult("Elden Ring DLC")))
        assertTrue(Recommender.isNewGame(listOf("Halo"), GameResult("Hollow Knight")))
        assertTrue(Recommender.isAndroidOnly(GameResult("X", platforms = listOf("Android"))))
    }

    @Test
    fun tournamentRunsToWinner() {
        var state: TournamentState = assertNotNull(Tournament.start(games) { it })
        while (state is TournamentState.Battle) state = Tournament.vote(state, state.left)
        assertIs<TournamentState.Winner>(state)
        assertEquals("Zelda", state.game.title)
    }

    @Test
    fun parsesIgdbResponse() {
        val body = """[{"id":1,"name":"Hades","first_release_date":1600300800,
            "cover":{"id":2,"url":"//images.igdb.com/igdb/image/upload/t_thumb/co1.jpg"},
            "platforms":[{"id":6,"name":"PC"}],"genres":[{"id":32,"name":"Indie"}]}]"""
        val result = IgdbQueries.parse(body).single()
        assertEquals("Hades", result.name)
        assertEquals(2020, result.year)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_720p/co1.jpg", result.coverUrl)
        assertEquals(listOf("Indie"), result.genres)
    }

    @Test
    fun buildsQueries() {
        assertEquals(
            "fields name, platforms.name, first_release_date, cover.url, genres.name, themes.name; search \"Pokemon\"; limit 20;",
            IgdbQueries.search("Pokémon"),
        )
        val q = IgdbQueries.preferred(listOf(WeightedEntry("Indie", 1.0)), emptyList(), 2010, null)
        assertTrue(q.contains("& genres = (32)"))
        assertTrue(q.contains("first_release_date >= 1261526400"))
    }
}

class ImportMergeTest {
    @Test
    fun skipsDuplicatesCaseInsensitive() {
        val existing = listOf(Game(id = 1, title = "Hades"))
        val incoming = listOf(
            Game(id = 7, title = "hades "),
            Game(id = 8, title = "Celeste"),
            Game(id = 9, title = "Celeste"),
            Game(id = 10, title = " "),
        )
        val plan = ImportMerge.plan(existing, incoming)
        assertEquals(listOf("Celeste"), plan.toAdd.map { it.title })
        assertEquals(0L, plan.toAdd.single().id)
        assertEquals(2, plan.duplicates)
    }
}

class DetailedScoreTest {
    @Test
    fun weightedAverageWithPenalty() {
        var s = DetailedScore()
        DetailedScore.CRITERIA.forEach { s = s.answer(it.id, 9.0) }
        assertEquals(9.0, s.final)
        assertEquals(6.0, s.copy(performance = Performance.SEVERE).final)
        assertEquals(8.5, s.copy(performance = Performance.MINOR).final)
    }

    @Test
    fun notApplicableRedistributesWeight() {
        val s = DetailedScore()
            .answer("gameplay", 10.0)
            .answer("fun", 6.0)
            .answer("story", null)
        assertEquals(8.0, s.final)
        assertTrue(!s.isComplete)
    }

    @Test
    fun roundTripsSerialization() {
        val s = DetailedScore().answer("gameplay", 7.5).answer("story", null).copy(performance = Performance.FREQUENT)
        assertEquals(s, DetailedScore.parse(s.serialize()))
        assertEquals(null, DetailedScore.parse(""))
    }
}

class DrawTest {
    @Test
    fun drawPicksFromPool() {
        val pool = listOf(Game(id = 1, title = "A"), Game(id = 2, title = "B"))
        val winner = assertNotNull(Tournament.draw(pool) { it.last() })
        assertEquals("B", winner.game.title)
        assertTrue(winner.drawn)
        assertEquals(null, Tournament.draw(emptyList()))
    }
}
