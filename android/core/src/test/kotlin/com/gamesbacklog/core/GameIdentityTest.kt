package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** God of War (2005) and God of War (2018) share the exact title but are different games. */
class GameIdentityTest {
    private val y2005 = GameIdentity.yearStart(2005)
    private val y2018 = GameIdentity.yearStart(2018)
    private val gow2005 = Game(id = 1, title = "God of War", platform = RETRO, igdbId = 549, releaseDate = y2005, played = true, score = 8.0)
    private val gow2018 = Game(id = 2, title = "God of War", platform = "PlayStation", igdbId = 19560, releaseDate = y2018)
    private val celeste = Game(id = 3, title = "Celeste")
    private val backlog = listOf(gow2005, gow2018, celeste)

    @Test
    fun sameTitleDifferentGame() {
        assertFalse(GameIdentity.same(gow2005, gow2018))
        assertTrue(GameIdentity.same(gow2005, gow2005.copy(id = 9)))
        // Without IGDB id, the year still tells them apart; without both, the title decides.
        assertFalse(GameIdentity.same(gow2005.copy(igdbId = null), gow2018.copy(igdbId = null)))
        assertTrue(GameIdentity.same(gow2005, Game(title = "god of war")))
    }

    @Test
    fun duplicateCheckKeepsThemApart() {
        val only2005 = listOf(gow2005)
        assertNull(Duplicates.find(only2005, "God of War", igdbId = 19560, year = 2018))
        assertNull(Duplicates.find(only2005, "God of War", year = 2018))
        assertEquals(1L, Duplicates.find(only2005, "God of War", igdbId = 549)?.id)
        assertEquals(1L, Duplicates.find(only2005, "God of War")?.id)
        assertTrue(Duplicates.groups(backlog).isEmpty())
        assertEquals(1, Duplicates.groups(backlog + gow2018.copy(id = 4)).size)
    }

    @Test
    fun backupRestoreKeepsBoth() {
        val plan = ImportMerge.plan(emptyList(), backlog)
        assertEquals(3, plan.toAdd.size)
        val again = ImportMerge.plan(backlog, backlog)
        assertEquals(0, again.toAdd.size)
        assertEquals(3, again.duplicates)
    }

    @Test
    fun collectionsAndSessionsGoToTheRightGame() {
        val backup = CollectionRules.toBackup(listOf(GameCollection(1, "PS4", setOf(2L))), backlog)
        val decoded = Backup.decode(Backup.encode(Backup(collections = backup))).collections
        assertEquals(listOf(Pair("PS4", setOf(2L))), CollectionRules.restorePlan(decoded, backlog))

        val sessions = listOf(BackupSession.of(gow2018, PlaySession(gameId = 2, day = 100, minutes = 60)))
        val restored = Sessions.restore(sessions, backlog, emptyList())
        assertEquals(2L, restored.single().gameId)
    }

    @Test
    fun oldBackupsStillImport() {
        val json = """{"app":"games-backlog","collections":[{"name":"Fila","games":["Celeste"]}],
            "sessions":[{"title":"Celeste","day":5,"minutes":30}]}"""
        val old = Backup.decode(json)
        assertEquals(setOf(3L), CollectionRules.restorePlan(old.collections, backlog).single().second)
        assertEquals(3L, Sessions.restore(old.sessions, backlog, emptyList()).single().gameId)
    }

    @Test
    fun friendCompareMatchesByYear() {
        val friend = FriendLink.decode(FriendLink.payload("Ana", listOf(gow2018.copy(score = 9.0, played = true)), FriendLink.LINK_MAX)).games
        assertEquals(2018, GameIdentity.year(friend.single()))
        val c = Compare.of(backlog, friend)
        assertEquals(2L, c.common.single().mine.id)
        assertEquals(2, c.onlyMine)
        // Friend with both: both paired, none left out.
        val both = Compare.of(backlog, listOf(gow2005, gow2018))
        assertEquals(setOf(1L, 2L), both.common.map { it.mine.id }.toSet())
        assertTrue(both.onlyFriend.isEmpty())
    }

    @Test
    fun recommendationNotHiddenBySameNamedOwnedGame() {
        val owned = listOf(gow2005)
        val other = GameResult(name = "God of War", id = 19560, year = 2018, totalRating = 95.0)
        val same = GameResult(name = "God of War", id = 549, year = 2005, totalRating = 90.0)
        val result = Recommender.buildResult(
            owned, emptyList(), TasteProfile(emptyMap(), emptyMap()),
            RecommendationSources(trending = listOf(other, same)),
        )
        assertEquals(listOf(19560L), result.trending.map { it.id })
    }
}
