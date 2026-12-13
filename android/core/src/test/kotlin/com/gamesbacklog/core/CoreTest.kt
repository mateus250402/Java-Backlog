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
            "platforms":[{"id":6,"name":"PC"}],"genres":[{"id":32,"name":"Indie"}],
            "summary":"Roguelike.","aggregated_rating":93.4,"aggregated_rating_count":40,"rating":91.2,"rating_count":1200}]"""
        val result = IgdbQueries.parse(body).single()
        assertEquals("Hades", result.name)
        assertEquals(2020, result.year)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_720p/co1.jpg", result.coverUrl)
        assertEquals(listOf("Indie"), result.genres)
        assertEquals("Roguelike.", result.summary)
        assertEquals(93.4, result.criticRating)
        assertEquals(1200, result.userCount)
        assertEquals(1600300800L, result.releaseDate)
    }

    @Test
    fun buildsQueries() {
        assertEquals(
            "fields name, platforms.name, first_release_date, cover.url, genres.name, themes.name, summary, aggregated_rating, aggregated_rating_count, rating, rating_count; search \"Pokemon\"; limit 20;",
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

class ExpansionTest {
    private fun g(id: Long, title: String = "G$id") = Game(id = id, title = title)

    @Test
    fun bracketPlaysNMinusOneMatchesWithByes() {
        val five = (1L..5L).map { g(it) }
        var state: TournamentState = assertNotNull(Tournament.start(five) { it })
        var matches = 0
        val rounds = mutableListOf<String>()
        while (state is TournamentState.Battle) {
            rounds += state.roundName
            matches++
            state = Tournament.vote(state, state.right)
        }
        assertEquals(4, matches)
        assertEquals("Final", rounds.last())
        assertIs<TournamentState.Winner>(state)
    }

    @Test
    fun queueExcludesWishlistAndGroupsByStatus() {
        val list = listOf(
            g(1).copy(wishlist = true),
            g(2).copy(playing = true),
            g(3).copy(played = true, finishedAt = 1_700_000_000_000),
            g(4),
        )
        assertEquals(listOf(4L, 2L, 1L), GameFilter.apply(list, BacklogFilter(wantToPlay = true)).map { it.id })
        val groups = GameFilter.group(list, GroupBy.STATUS)
        assertEquals(listOf("Jogando agora", "Quero jogar", "Finalizado", "Lista de desejos"), groups.map { it.title })
        val years = GameFilter.group(list, GroupBy.YEAR, java.time.ZoneOffset.UTC)
        assertEquals("2023", years.first().title)
    }

    @Test
    fun backupRoundTripsAndCompares() {
        val mine = listOf(g(1, "Halo").copy(score = 8.0, played = true), g(2, "Zelda"))
        val text = Backup.encode(Backup(exportedAt = 1, games = mine, ignored = listOf("X")))
        val back = Backup.decode(text)
        assertEquals(mine, back.games)
        val friend = listOf(g(9, "halo").copy(score = 6.0, played = true), g(10, "Celeste"))
        val c = Compare.of(mine, friend)
        assertEquals(1, c.common.size)
        assertEquals(listOf("Celeste"), c.onlyFriend.map { it.title })
        assertEquals(1, c.onlyMine)
        assertEquals(80, c.affinity)
    }

    @Test
    fun statsCountHoursAndScores() {
        val list = listOf(
            g(1).copy(played = true, score = 9.5, hours = 10.0, genres = "RPG", platform = "PC"),
            g(2).copy(played = true, score = 7.0, hours = 2.5, genres = "RPG,Indie", platform = "Xbox"),
            g(3).copy(wishlist = true),
        )
        val s = Stats.compute(list)
        assertEquals(12.5, s.totalHours)
        assertEquals(8.25, s.averageScore)
        assertEquals("RPG", s.topGenres.first().label)
        assertEquals(100, s.completionRate)
        assertEquals(1.0, s.scoreDistribution[9].value)
    }
}
