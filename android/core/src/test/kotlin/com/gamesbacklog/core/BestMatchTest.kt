package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals

class BestMatchTest {
    private val gow2018 = GameResult("God of War", listOf("PlayStation 4", "PC (Microsoft Windows)"), 2018, "//images.igdb.com/igdb/image/upload/t_thumb/co1tmu.jpg")
    private val gow2005 = GameResult("God of War", listOf("PlayStation 2"), 2005, "//images.igdb.com/igdb/image/upload/t_thumb/co2gvu.jpg")
    private val results = listOf(gow2018, gow2005)

    @Test
    fun savedCoverPicksTheRightGame() {
        val saved = "https://images.igdb.com/igdb/image/upload/t_cover_big/co2gvu.jpg"
        assertEquals(gow2005, IgdbQueries.bestMatch(results, "God of War", saved, "PlayStation"))
    }

    @Test
    fun retroPlatformPrefersOldRelease() {
        assertEquals(gow2005, IgdbQueries.bestMatch(results, "God of War", null, RETRO))
    }

    @Test
    fun fallsBackToFirstExactName() {
        assertEquals(gow2018, IgdbQueries.bestMatch(results, "god of war"))
        assertEquals(gow2018, IgdbQueries.bestMatch(results, "God of War", "//x/unknown.jpg", "PC"))
    }
}
