package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoodTest {
    private fun game(genres: String?, themes: String? = null) = Game(title = "x", genres = genres, themes = themes)

    @Test
    fun matchesByGenreAndTheme() {
        val celeste = game("Platform, Indie")
        val witcher = game("Role-playing (RPG), Adventure", "Action, Fantasy, Open world, Drama")
        val stardew = game("Simulator, Role-playing (RPG), Indie", "Sandbox")
        val re = game("Shooter, Adventure", "Action, Horror, Survival")

        assertTrue(Mood.SHORT.matches(celeste))
        assertFalse(Mood.SHORT.matches(witcher))
        assertTrue(Mood.STORY.matches(witcher))
        assertTrue(Mood.RELAXING.matches(stardew))
        assertFalse(Mood.RELAXING.matches(re))
        assertTrue(Mood.SCARY.matches(re))
        assertTrue(Mood.ACTION.matches(re))
        assertTrue(Mood.CHALLENGE.matches(celeste))
    }

    @Test
    fun relaxingExcludesActionGames() {
        val kcd2 = game("Role-playing (RPG), Adventure", "Action, Historical, Open world, Sandbox")
        val indy = game("Puzzle, Adventure", "Action, Historical, Stealth, Comedy")
        val acb = game("Adventure", "Action, Historical, Stealth, Sandbox, Open world")
        val obraDinn = game("Puzzle, Adventure, Indie", "Historical, Mystery")
        val spiritfarer = game("Simulator, Adventure, Indie", "Fantasy, Drama")
        val neva = game("Platform, Adventure, Indie", "Fantasy")
        listOf(kcd2, indy, acb).forEach { assertFalse(Mood.RELAXING.matches(it)) }
        listOf(obraDinn, spiritfarer, neva).forEach { assertTrue(Mood.RELAXING.matches(it)) }
        listOf(kcd2, indy, acb).forEach { assertTrue(Mood.ACTION.matches(it)) }
        assertTrue(Mood.STORY.matches(kcd2))
        assertTrue(Mood.STORY.matches(obraDinn))
        assertFalse(Mood.SHORT.matches(game("Platform, Adventure, Indie")))
    }

    @Test
    fun gamesWithoutTagsMatchNothing() {
        assertTrue(Mood.entries.none { it.matches(game(null)) })
    }

    @Test
    fun hoursToBeatOverridesGenreForShort() {
        val witcher = game("Role-playing (RPG)", "Open world")
        assertTrue(Mood.SHORT.matches(witcher, hoursToBeat = 8.0))
        assertFalse(Mood.SHORT.matches(game("Platform"), hoursToBeat = 40.0))
        assertEquals(2, Mood.filter(listOf(witcher, game("Puzzle")), null).size)
    }
}
