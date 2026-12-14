package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShareLinkTest {
    @Test
    fun urlRoundTrips() {
        val game = SharedGame("Ori & the Blind Forest: Édition", 1234)
        val url = ShareLink.url(game)
        assertEquals("https://mateus250402.github.io/Java-Backlog/g/?id=1234&n=Ori%20%26%20the%20Blind%20Forest%3A%20%C3%89dition", url)
        val q = url.substringAfter('?')
        assertEquals(game, ShareLink.parse("https", "mateus250402.github.io", "/Java-Backlog/g/", q))
        assertEquals(game, ShareLink.parse("https", "mateus250402.github.io", "/Java-Backlog/g", q))
        assertEquals(game, ShareLink.parse("gamesbacklog", "game", "", q))
    }

    @Test
    fun rejectsOtherLinks() {
        assertNull(ShareLink.parse("https", "example.com", "/Java-Backlog/g/", "n=X"))
        assertNull(ShareLink.parse("https", "mateus250402.github.io", "/Java-Backlog/", "n=X"))
        assertNull(ShareLink.parse("https", "mateus250402.github.io", "/Java-Backlog/g/", "foo=1"))
        assertEquals(SharedGame("", 7), ShareLink.parse("gamesbacklog", "game", null, "id=7"))
    }

    @Test
    fun titleKeyIgnoresCaseAccentsAndSymbols() {
        assertEquals(ShareLink.titleKey("Pokémon: Red"), ShareLink.titleKey("pokemon red"))
        assertEquals("hollowknight", ShareLink.titleKey("Hollow Knight®"))
    }
}
