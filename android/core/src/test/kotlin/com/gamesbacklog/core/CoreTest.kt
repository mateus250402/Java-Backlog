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
    fun lovedGenreBeatsFrequentMediocreOne() {
        val library = List(30) { Game(title = "Shooter $it", played = true, score = 6.5, genres = "Shooter") } +
            List(4) { Game(title = "Platform $it", played = true, score = 9.5, genres = "Platform") }
        assertEquals("Platform", Recommender.profile(library).topGenres().first().name)
    }

    @Test
    fun unscoredFinishedGamesDoNotDiluteTaste() {
        val loved = List(3) { Game(title = "Loved $it", played = true, score = 9.5, genres = "Metroidvania") }
        val forgotten = List(10) { Game(title = "Old $it", played = true, score = 0.0, genres = "Metroidvania") }
        val other = List(3) { Game(title = "Ok $it", played = true, score = 8.5, genres = "Racing") }
        val withForgotten = Recommender.profile(loved + forgotten + other).genres.getValue("Metroidvania")
        val without = Recommender.profile(loved + other).genres.getValue("Metroidvania")
        assertTrue(withForgotten >= without)
    }

    @Test
    fun excludesOwnedAndDlc() {
        assertFalse(Recommender.isNewGame(listOf("The Witcher 3"), GameResult("The Witcher 3: Wild Hunt")))
        assertFalse(Recommender.isNewGame(listOf("Persona 5"), GameResult("Persona 5 Royal")))
        assertFalse(Recommender.isNewGame(listOf("Death Stranding"), GameResult("Death Stranding Director's Cut")))
        assertFalse(Recommender.isNewGame(emptyList(), GameResult("Elden Ring DLC")))
        assertTrue(Recommender.isNewGame(listOf("Halo"), GameResult("Hollow Knight")))
        assertTrue(Recommender.isAndroidOnly(GameResult("X", platforms = listOf("Android"))))
    }

    @Test
    fun retroTabUsesTasteAndSkipsOwnedAndForYouPicks() {
        val library = listOf(Game(title = "Chrono Trigger", played = true, score = 10.0, genres = "Role-playing (RPG)"))
        val retro = List(30) { GameResult("Old RPG $it", platforms = listOf("PlayStation"), genres = listOf("Role-playing (RPG)"), totalRating = 85.0) } +
            GameResult("Chrono Trigger", platforms = listOf("Super Nintendo Entertainment System")) +
            GameResult("Final Fantasy IX: Ultimate", platforms = listOf("PlayStation"))
        val similar = listOf(
            GameResult("Chrono Cross", id = 1, platforms = listOf("PlayStation"), genres = listOf("Role-playing (RPG)"), totalRating = 88.0),
            GameResult("Sea of Stars", id = 2, platforms = listOf("PC"), genres = listOf("Role-playing (RPG)"), totalRating = 88.0),
        )
        val sources = RecommendationSources(similar = similar, similarSources = mapOf(1L to listOf("Chrono Trigger"), 2L to listOf("Chrono Trigger")), retro = retro)
        val result = Recommender.buildResult(library, emptyList(), Recommender.profile(library), sources)
        val names = result.retro.map { it.name }
        assertEquals(Recommender.FOR_YOU_SIZE, names.size)
        assertFalse("Chrono Trigger" in names)
        assertFalse(names.any { "Ultimate" in it })
        assertFalse("Sea of Stars" in names) // not on a retro platform
        assertTrue(names.none { it in result.recommended.map(GameResult::name) })
        assertTrue(RetroPlatforms.isRetro("Nintendo DS"))
        assertFalse(RetroPlatforms.isRetro("Nintendo 3DS"))
        assertFalse(RetroPlatforms.isRetro("PlayStation 3"))
    }

    @Test
    fun skipsEditionsOfTheSameGame() {
        listOf("Divinity: Original Sin - Enhanced Edition", "Mortal Kombat 11 Ultimate", "Borderlands GOTY",
            "Fallout 3: Game of the Year Edition", "Death Stranding Director's Cut", "Persona 5 Royal")
            .forEach { assertTrue(Recommender.isEdition(it), it) }
        listOf("Marvel Ultimate Alliance", "Ultimate Chicken Horse", "Golden Sun", "Hollow Knight")
            .forEach { assertFalse(Recommender.isEdition(it), it) }
        val result = Recommender.buildResult(emptyList(), emptyList(), Recommender.profile(emptyList()),
            RecommendationSources(trending = listOf(GameResult("Mortal Kombat 11 Ultimate"), GameResult("Hades"))))
        assertEquals(listOf("Hades"), result.trending.map { it.name })
    }

    @Test
    fun shortOwnedTitlesNoLongerHideOtherGames() {
        assertTrue(Recommender.isNewGame(listOf("Rime"), GameResult("Metroid Prime")))
        assertTrue(Recommender.isNewGame(listOf("Ori"), GameResult("Horizon Zero Dawn")))
        assertTrue(Recommender.isNewGame(listOf("Hades"), GameResult("Shadows of Doubt")))
        assertEquals(Novelty.Series("Portal", sequel = true), Recommender.novelty(listOf("Portal"), "Portal 2"))
        assertEquals(Novelty.Series("Ori", sequel = true), Recommender.novelty(listOf("Ori"), "Ori and the Will of the Wisps"))
    }

    @Test
    fun forYouExplainsPicksAndVaries() {
        val library = listOf(
            Game(title = "Hollow Knight", played = true, score = 10.0, genres = "Platform,Adventure"),
            Game(title = "Portal", played = true, score = 9.0, genres = "Puzzle"),
            Game(title = "FIFA", played = true, score = 4.0, genres = "Sport"),
        )
        val profile = Recommender.profile(library)
        val pool = List(60) { GameResult("Platformer $it", genres = listOf("Platform"), totalRating = 85.0) } +
            List(10) { GameResult("Puzzler $it", genres = listOf("Puzzle"), totalRating = 80.0) } +
            List(5) { GameResult("Racer $it", genres = listOf("Racing"), totalRating = 88.0) } +
            GameResult("Portal 2", genres = listOf("Puzzle"), totalRating = 95.0)
        val similar = GameResult("Blasphemous", id = 7, genres = listOf("Platform"), totalRating = 82.0)
        val sources = RecommendationSources(pool = pool, similar = listOf(similar), similarSources = mapOf(7L to listOf("Hollow Knight")))

        val a = Recommender.buildResult(library, emptyList(), profile, sources, random = kotlin.random.Random(1)).recommended
        assertEquals(Recommender.FOR_YOU_SIZE, a.size)
        assertEquals("Porque você curtiu Hollow Knight", a.first { it.name == "Blasphemous" }.reason)
        assertEquals("Continuação de Portal", a.first { it.name == "Portal 2" }.reason)
        assertTrue(a.any { it.reason == "Para variar: Racing" })
        // Genre cap: the top of the list is not all platformers; extra ones only fill leftover slots at the end.
        assertTrue(a.take(8).count { it.genres == listOf("Platform") } <= 4)

        val b = Recommender.buildResult(library, emptyList(), profile, sources, recentlyShown = a.map { it.name }, random = kotlin.random.Random(2)).recommended
        assertTrue(b.map { it.name }.toSet() != a.map { it.name }.toSet())
    }

    @Test
    fun tournamentRunsToWinner() {
        var state: TournamentState = assertNotNull(Tournament.start(games) { it })
        while (state is TournamentState.Battle) state = Tournament.vote(state, state.left)
        assertIs<TournamentState.Winner>(state)
        assertEquals("Zelda", state.game.title)
    }

    @Test
    fun parsesMultiqueryWithSimilarGames() {
        val query = IgdbQueries.multi(listOf("similar" to IgdbQueries.similarOf(listOf("Hollow Knight"))))
        assertTrue(query.startsWith("query games \"similar\" { fields name, similar_games.id, similar_games.name"))
        assertTrue(query.contains("where name ~ \"Hollow Knight\"; limit 50; };"))
        val body = """[{"name":"similar","result":[{"id":1,"name":"Hollow Knight",
            "similar_games":[{"id":7,"name":"Blasphemous","genres":[{"id":8,"name":"Platform"}],"total_rating":82.5}]}]},
            {"name":"trending","result":[{"id":3,"name":"Hades"}]}]"""
        val res = IgdbQueries.parseMulti(body)
        val (name, games) = res.similar("similar").single()
        assertEquals("Hollow Knight", name)
        assertEquals(GameResult("Blasphemous", genres = listOf("Platform"), id = 7, totalRating = 82.5), games.single())
        assertEquals("Hades", res.games("trending").single().name)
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
            "fields id, name, platforms.name, first_release_date, cover.url, genres.name, themes.name, summary, aggregated_rating, aggregated_rating_count, rating, rating_count, total_rating, total_rating_count; search \"Pokemon\"; limit 20;",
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
        assertEquals(listOf(4L, 1L), GameFilter.apply(list, BacklogFilter(wantToPlay = true)).map { it.id })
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
