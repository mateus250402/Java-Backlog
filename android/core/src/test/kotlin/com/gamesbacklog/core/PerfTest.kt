package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertTrue

class PerfTest {
    @Test
    fun bigBacklogBuildsQuickly() {
        val owned = List(500) { Game(title = "Owned Game Number $it: The Definitive Edition", played = it % 2 == 0, score = (it % 10).toDouble(), genres = "RPG,Adventure", themes = "Fantasy") }
        val pool = List(1500) { GameResult("Candidate Title $it Remastered", genres = listOf("RPG", "Shooter"), themes = listOf("Fantasy"), totalRating = 80.0 + it % 15, id = it.toLong()) }
        val start = System.nanoTime()
        val profile = Recommender.profile(owned)
        Recommender.buildResult(owned, List(100) { "Ignored $it" }, profile,
            RecommendationSources(pool = pool, gems = pool.take(200), trending = pool.take(200), acclaimed = pool.take(200)))
        val ms = (System.nanoTime() - start) / 1_000_000
        println("PERF buildResult ms=$ms")
        assertTrue(ms < 1500, "took $ms ms")
    }
}
