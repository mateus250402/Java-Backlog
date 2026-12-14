package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionsTest {
    private fun s(day: Long, minutes: Int, game: Long = 1) = PlaySession(gameId = game, day = day, minutes = minutes)

    @Test
    fun summaryCountsStreaksAndTotals() {
        val today = 100L
        val list = listOf(s(90, 60), s(91, 30), s(92, 30), s(98, 60), s(99, 45), s(99, 15, game = 2))
        val sum = Sessions.summary(list, today)
        assertEquals(240, sum.totalMinutes)
        assertEquals(5, sum.daysPlayed)
        assertEquals(60, sum.minutesByDay[99])
        // Nothing today yet: the streak still counts up to yesterday.
        assertEquals(2, sum.currentStreak)
        assertEquals(3, sum.longestStreak)
        assertEquals(240, sum.last30Minutes)
        assertEquals(3, Sessions.summary(list + s(100, 30), today).currentStreak)
        assertEquals(0, Sessions.summary(list, 105).currentStreak)
        assertEquals(0, Sessions.summary(emptyList(), today).longestStreak)
    }

    @Test
    fun levelsScaleToBusiestDay() {
        assertEquals(0, Sessions.level(0, 120))
        assertEquals(1, Sessions.level(10, 120))
        assertEquals(4, Sessions.level(120, 120))
        assertEquals(4, Sessions.level(1, 1))
    }

    @Test
    fun hoursAddAndSubtract() {
        assertEquals(1.5, Sessions.addHours(null, 90))
        assertEquals(10.5, Sessions.addHours(10.0, 30))
        assertEquals(0.0, Sessions.addHours(0.5, -60))
        assertNull(Sessions.addHours(null, -30))
        assertEquals(0.33, Sessions.addHours(null, 20))
    }

    @Test
    fun formatsMinutes() {
        assertEquals("30 min", Sessions.formatMinutes(30))
        assertEquals("2 h", Sessions.formatMinutes(120))
        assertEquals("1 h 30", Sessions.formatMinutes(90))
    }

    @Test
    fun restoreMatchesByTitleAndSkipsDuplicates() {
        val games = listOf(Game(id = 7, title = "Hollow Knight"), Game(id = 8, title = "Celeste"))
        val backup = listOf(
            BackupSession("hollow knight", 10, 60),
            BackupSession("Celeste", 11, 30),
            BackupSession("Unknown", 12, 30),
        )
        val restored = Sessions.restore(backup, games, existing = listOf(PlaySession(gameId = 8, day = 11, minutes = 30)))
        assertEquals(listOf(PlaySession(gameId = 7, day = 10, minutes = 60)), restored)
    }

    @Test
    fun oldBackupsWithoutSessionsStillDecode() {
        val text = """{"app":"games-backlog","version":1,"games":[{"title":"Celeste"}],"ignored":[]}"""
        assertEquals(emptyList(), Backup.decode(text).sessions)
        val withSessions = Backup(games = listOf(Game(title = "Celeste")), sessions = listOf(BackupSession("Celeste", 5, 45)))
        assertEquals(withSessions.sessions, Backup.decode(Backup.encode(withSessions)).sessions)
    }

    @Test
    fun spreadsWeekOverDays() {
        val spread = Sessions.spread(300, today = 100)
        assertEquals(300, spread.sumOf { it.second })
        assertEquals((94L..100L).toList(), spread.map { it.first })
        // 60 units of 5 min over 7 days: 8 each, the last 4 days get one more.
        assertEquals(listOf(40, 40, 40, 45, 45, 45, 45), spread.map { it.second })
        assertEquals(listOf(99L to 5, 100L to 5), Sessions.spread(10, 100))
        assertEquals(emptyList(), Sessions.spread(0, 100))
    }

    @Test
    fun timerRoundsToMinutes() {
        assertEquals(0, Sessions.timerMinutes(0, 20_000))
        assertEquals(1, Sessions.timerMinutes(0, 45_000))
        assertEquals(65, Sessions.timerMinutes(0, 65 * 60_000L + 10_000))
        assertEquals(24 * 60, Sessions.timerMinutes(0, 3 * 86_400_000L))
    }
}
