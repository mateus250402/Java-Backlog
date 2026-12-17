package com.gamesbacklog.core

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChronicleTest {
    private val utc = ZoneOffset.UTC
    private fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(utc).toInstant().toEpochMilli()

    private val games = listOf(
        Game(id = 1, title = "Bloodborne", played = true, platform = "PlayStation", score = 9.5, genres = "RPG, Ação"),
        Game(id = 2, title = "Hades", played = true, platform = "PC", score = 9.0, genres = "Roguelike", finishedAt = at(2024, 3, 10)),
        Game(id = 3, title = "Celeste", played = true),
        Game(id = 4, title = "Fila", played = false),
    )
    private val trophies = listOf(
        TrophyEvent(1, at(2023, 5, 1), TrophyType.BRONZE, "Primeiro", 80.0),
        TrophyEvent(1, at(2023, 6, 2), TrophyType.GOLD, "Raro", 2.5),
        TrophyEvent(1, at(2023, 6, 3), TrophyType.PLATINUM, "Platina", 1.0),
        TrophyEvent(2, at(2024, 2, 1), TrophyType.BRONZE, "Hades 1", 40.0),
    )

    @Test
    fun timelineGroupsByLastYear() {
        val t = Chronicle.timeline(games, trophies, listOf(PlaySession(gameId = 1, day = LocalDate.of(2024, 1, 5).toEpochDay(), minutes = 60)), zone = utc)
        assertEquals(listOf(2024), t.years.map { it.year })
        assertEquals(listOf("Hades", "Bloodborne"), t.years[0].entries.map { it.game.title })
        val bb = t.years[0].entries.first { it.game.id == 1L }
        assertEquals(LocalDate.of(2023, 5, 1), bb.start)
        assertEquals(LocalDate.of(2023, 6, 3), bb.platinumAt)
        assertEquals(listOf("Celeste"), t.undated.map { it.title })
    }

    @Test
    fun finishDateOnlyWithoutTrophies() {
        // Marked as finished "today" in the app, but the trophies say 2023.
        val marked = games.map { if (it.id == 1L) it.copy(finishedAt = at(2026, 12, 16)) else it } +
            Game(id = 5, title = "Sem troféus", played = true, finishedAt = at(2022, 1, 2))
        val t = Chronicle.timeline(marked, trophies, zone = utc)
        assertEquals(listOf(2024, 2023, 2022), t.years.map { it.year })
        assertEquals(LocalDate.of(2023, 6, 3), t.years[1].entries.single().end)
    }

    @Test
    fun wrappedOfAYear() {
        val w = Chronicle.wrapped(2023, games, trophies, zone = utc)
        assertEquals(3, w.trophies)
        assertEquals(listOf("Bloodborne"), w.platinums.map { it.first.title })
        assertEquals("Raro", w.rarest?.first?.name)
        assertEquals("Bloodborne", w.topGame?.title)
        assertEquals(6, w.busiestMonth)
        assertEquals("RPG", w.topGenre)
        assertEquals(listOf("Bloodborne"), w.finished.map { it.title })
        assertEquals(listOf("Hades"), Chronicle.wrapped(2024, games, trophies, zone = utc).finished.map { it.title })
        assertTrue(Chronicle.wrapped(2020, games, trophies, zone = utc).empty)
        assertEquals(listOf(2024, 2023), Chronicle.years(games, trophies, zone = utc))
    }

    @Test
    fun platinumDifficultyAndSort() {
        assertEquals(PlatinumDifficulty.EASY, PlatinumDifficulty.of(45.0))
        assertEquals(PlatinumDifficulty.VERY_HARD, PlatinumDifficulty.of(0.8))
        assertNull(PlatinumDifficulty.of(null))
        val a = PlatinumCandidate(games[0], 1.0, 10, 40, 100.0)
        val b = PlatinumCandidate(games[1], 50.0, 0, 40, 20.0)
        val c = PlatinumCandidate(games[2], 20.0, 36, 40, 300.0)
        assertEquals(listOf(b, c, a), PlatinumHunt.sort(listOf(a, b, c), PlatinumSort.EASIEST))
        assertEquals(listOf(b, c, a), PlatinumHunt.sort(listOf(a, b, c), PlatinumSort.FASTEST))
        assertEquals(listOf(c, a, b), PlatinumHunt.sort(listOf(a, b, c), PlatinumSort.CLOSEST))
        assertEquals(75.0, a.hoursLeft)
    }
}
