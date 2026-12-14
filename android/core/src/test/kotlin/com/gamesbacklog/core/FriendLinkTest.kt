package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FriendLinkTest {
    private val cover = "https://images.igdb.com/igdb/image/upload/t_720p/co1abc.jpg"

    private fun backlog(n: Int) = (1..n).map { i ->
        Game(
            title = "Jogo número $i: Edição ${"x".repeat(i % 7)}",
            coverUrl = "https://images.igdb.com/igdb/image/upload/t_720p/co${i.toString(36)}zz.jpg",
            score = if (i % 3 == 0) (i % 10) + 0.5 else 0.0,
            platform = PLATFORMS[i % PLATFORMS.size],
            played = i % 3 == 0,
            playing = i % 50 == 1,
            platinumed = i % 9 == 0,
            addedAt = i.toLong(),
        )
    }

    @Test
    fun roundTripsSmallBacklog() {
        val games = listOf(
            Game(title = "Hollow Knight", coverUrl = cover, score = 9.5, platform = "Nintendo", played = true, platinumed = true),
            Game(title = "Disco Elysium", platform = "PC", playing = true),
            Game(title = "Tab\tName", platform = "Retro"),
        )
        val url = FriendLink.url("Ana", games)
        assertTrue(url.startsWith("https://mateus250402.github.io/Java-Backlog/c/#"))
        val friend = assertNotNull(FriendLink.parse("https", ShareLink.HOST, "/Java-Backlog/c/", null, url.substringAfter('#')))
        assertEquals("Ana", friend.from)
        assertEquals(3, friend.total)
        val hk = friend.games.first { it.title == "Hollow Knight" }
        assertEquals(9.5, hk.score)
        assertEquals("Nintendo", hk.platform)
        assertEquals(cover.replace(".jpg", "") + ".jpg", hk.coverUrl)
        assertTrue(hk.played && hk.platinumed && !hk.playing)
        assertTrue(friend.games.first().playing)
        assertEquals("Tab Name", friend.games.last().title)
        assertEquals("Retro", friend.games.last().platform)
    }

    @Test
    fun customSchemeAndQueryAlsoWork() {
        val p = FriendLink.payload("Bia", listOf(Game(title = "Celeste")), 1000)
        assertEquals("Celeste", FriendLink.parse("gamesbacklog", "compare", "", "d=$p", null)?.games?.single()?.title)
        assertEquals("Celeste", FriendLink.parse("https", ShareLink.HOST, "/Java-Backlog/c", "x=1&d=$p", null)?.games?.single()?.title)
        assertNull(FriendLink.parse("https", ShareLink.HOST, "/Java-Backlog/g/", null, p))
        assertNull(FriendLink.parse("https", ShareLink.HOST, "/Java-Backlog/c/", null, "lixo"))
        assertFailsWith<IllegalArgumentException> { FriendLink.decode("AAAA") }
    }

    @Test
    fun bigBacklogIsTrimmedKeepingPlayingAndFinished() {
        val games = backlog(600)
        val url = FriendLink.url("Ana", games)
        assertTrue(url.length <= FriendLink.LINK_MAX, "${url.length}")
        val friend = FriendLink.decode(url.substringAfter('#'))
        assertEquals(600, friend.total)
        assertTrue(friend.games.size > 100, "${friend.games.size}")
        val payload = FriendLink.payload("Ana", games, FriendLink.QR_MAX)
        assertTrue(payload.length <= FriendLink.QR_MAX)
        val qr = FriendLink.decode(payload)
        // Playing games first, then finished ones.
        assertTrue(qr.games.take(games.count { it.playing }).all { it.playing })
        assertTrue(qr.games.size > 20, "${qr.games.size}")
    }

    @Test
    fun compareListsFinishedByFriendInMyQueueAndGaps() {
        val mine = listOf(
            Game(title = "Hades", score = 9.0, played = true),
            Game(title = "Celeste"),
            Game(title = "Pokémon Red", score = 4.0, played = true),
        )
        val friend = listOf(
            Game(title = "hades", score = 8.5, played = true),
            Game(title = "CELESTE", score = 10.0, played = true),
            Game(title = "Pokemon Red", score = 9.0, played = true),
            Game(title = "Outer Wilds", score = 10.0, played = true),
            Game(title = "Fila dele"),
        )
        val c = Compare.of(mine, friend)
        assertEquals(3, c.common.size)
        assertEquals(listOf("Celeste"), c.friendFinishedMyQueue.map { it.mine.title })
        assertEquals(listOf("Pokémon Red"), c.scoreGaps.map { it.mine.title })
        assertEquals("Outer Wilds", c.onlyFriend.first().title)
    }

    @Test
    fun picksDeduplicateByGameAndFriend() {
        var picks = FriendPick.add(emptyList(), FriendPick("Hades", "Ana", cover, at = 1))
        picks = FriendPick.add(picks, FriendPick("Celeste", "Ana", at = 2))
        picks = FriendPick.add(picks, FriendPick("hades", "ana", at = 3))
        assertEquals(listOf("hades", "Celeste"), picks.map { it.title })
        assertEquals(cover, picks.first().coverUrl)
        assertEquals(picks, FriendPick.decodeList(FriendPick.encodeList(picks)))
        assertEquals(emptyList(), FriendPick.decodeList("{quebrado"))
    }

    @Test
    fun shareLinkCarriesSender() {
        val url = ShareLink.url(SharedGame("Hades", 1, "Ana Maria"))
        assertTrue(url.endsWith("&de=Ana%20Maria"))
        assertEquals("Ana Maria", ShareLink.parse("https", ShareLink.HOST, "/Java-Backlog/g/", url.substringAfter('?'))?.from)
    }
}
