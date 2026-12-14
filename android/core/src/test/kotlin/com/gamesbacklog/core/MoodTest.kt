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
