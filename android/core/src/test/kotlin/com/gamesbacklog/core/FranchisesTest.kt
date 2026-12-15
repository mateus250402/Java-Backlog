package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FranchisesTest {
    private fun g(id: Long, title: String, franchise: String? = null) = Game(id = id, title = title, franchise = franchise)

    @Test
    fun parsePrefersMainFranchiseThenSeries() {
        val body = """[
            {"id":1,"franchise":{"id":9,"name":"God of War"},"franchises":[{"id":9,"name":"God of War"}]},
            {"id":2,"franchises":[{"id":5,"name":"Mario"}],"collections":[{"id":3,"name":"Mario Kart"}]},
            {"id":3,"collections":[{"id":4,"name":"Dark Souls"}]},
            {"id":4}
        ]"""
        assertEquals(mapOf(1L to "God of War", 2L to "Mario", 3L to "Dark Souls", 4L to ""), Franchises.parse(body))
    }

    @Test
    fun titleBaseDropsSubtitlesNumbersAndEditions() {
        assertEquals("Dark Souls", Franchises.titleBase("Dark Souls III"))
        assertEquals("Dark Souls", Franchises.titleBase("Dark Souls: Remastered"))
        assertEquals("The Witcher", Franchises.titleBase("The Witcher 3: Wild Hunt"))
        assertEquals("Grand Theft Auto", Franchises.titleBase("Grand Theft Auto V"))
        assertEquals("Halo", Franchises.titleBase("Halo"))
        assertEquals("Hades", Franchises.titleBase("Hades II"))
    }

    @Test
    fun groupsByIgdbThenTitleAndSkipsSingles() {
        val games = listOf(
            // Same title, different games: both stay (ids differ).
            g(1, "God of War", "God of War"),
            g(2, "God of War", "God of War"),
            g(3, "God of War Ragnarök", ""), // no IGDB franchise: joins by title
            g(4, "Dark Souls"),
            g(5, "Dark Souls III"),
            g(6, "Celeste"),
            g(7, "Hollow Knight", "Hollow Knight"),
        )
        val groups = Franchises.group(games).associate { it.name to it.gameIds }
        assertEquals(setOf(4L, 5L), groups["Dark Souls"])
        assertEquals(setOf(1L, 2L, 3L), groups["God of War"])
        assertTrue("Celeste" !in groups && "Hollow Knight" !in groups)
    }

    @Test
    fun filterByFranchise() {
        val games = listOf(g(1, "Dark Souls"), g(2, "Dark Souls II"), g(3, "Celeste"))
        val fr = Franchises.group(games)
        assertEquals(listOf(2L, 1L), GameFilter.apply(games, BacklogFilter(franchise = "Dark Souls"), franchises = fr).map { it.id })
    }
}
