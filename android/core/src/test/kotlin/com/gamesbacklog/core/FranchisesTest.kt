package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FranchisesTest {
    private fun g(id: Long, title: String, franchise: String? = null) = Game(id = id, title = title, franchise = franchise)

    @Test
    fun parseKeepsEveryNameMainFirst() {
        val body = """[
            {"id":1,"franchise":{"id":9,"name":"God of War"},"franchises":[{"id":9,"name":"God of War"}]},
            {"id":2,"franchises":[{"id":5,"name":"Mario"}],"collections":[{"id":3,"name":"Mario Kart"}]},
            {"id":3,"collections":[{"id":4,"name":"Dark Souls"}]},
            {"id":4}
        ]"""
        assertEquals(
            mapOf(1L to "God of War", 2L to "Mario|Mario Kart", 3L to "Dark Souls", 4L to ""),
            Franchises.parse(body),
        )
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
    fun groupsByIgdbThenTitleSkipsSmallAndSortsBySize() {
        val games = listOf(
            // Same title, different games: both stay (ids differ).
            g(1, "God of War", "God of War"),
            g(2, "God of War", "God of War"),
            g(3, "God of War Ragnarök", ""), // no IGDB franchise: joins by title
            g(4, "Dark Souls"),
            g(5, "Dark Souls II"),
            g(6, "Dark Souls III"),
            g(7, "Celeste"),
            g(8, "Hollow Knight", "Hollow Knight"),
            g(9, "Hollow Knight: Silksong", "Hollow Knight"),
            g(10, "Dark Souls: Remastered"),
        )
        val list = Franchises.group(games)
        assertEquals(listOf("Dark Souls", "God of War"), list.map { it.name })
        assertEquals(setOf(4L, 5L, 6L, 10L), list[0].gameIds)
        assertEquals(setOf(1L, 2L, 3L), list[1].gameIds)
    }

    @Test
    fun overlappingFranchisesBecomeOne() {
        val games = listOf(
            g(1, "Super Mario Odyssey", "Mario"),
            g(2, "Mario Kart 8", "Mario|Mario Kart"),
            g(3, "Super Mario Bros.", "Mario Bros."),
            g(4, "Mario Bros.", "Mario Bros."),
            g(5, "New Super Mario Bros.", "Mario Bros.|Mario"),
            g(6, "Marvel's Spider-Man", "Spider-Man|Marvel"),
            g(7, "Spider-Man: Miles Morales", "Spider-Man|Marvel"),
            g(8, "Marvel's Guardians of the Galaxy", "Marvel"),
            g(9, "Marvel's Midnight Suns", "Marvel"),
        )
        val groups = Franchises.group(games).associate { it.name to it.gameIds }
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), groups["Mario"])
        assertEquals(setOf(6L, 7L, 8L, 9L), groups["Marvel"])
        assertTrue("Mario Bros." !in groups && "Spider-Man" !in groups)
    }

    @Test
    fun eaSportsFcJoinsFifa() {
        val games = listOf(
            g(1, "FIFA 23", "FIFA"),
            g(2, "EA Sports FC 24", "EA Sports FC"),
            g(3, "EA SPORTS FC™ 25"),
        )
        assertEquals(listOf(Franchise("FIFA", setOf(1L, 2L, 3L))), Franchises.group(games))
    }

    @Test
    fun filterByFranchise() {
        val games = listOf(g(1, "Dark Souls"), g(2, "Dark Souls II"), g(3, "Dark Souls III"), g(4, "Celeste"))
        val fr = Franchises.group(games)
        assertEquals(listOf(3L, 2L, 1L), GameFilter.apply(games, BacklogFilter(franchise = "Dark Souls"), franchises = fr).map { it.id })
    }
}
