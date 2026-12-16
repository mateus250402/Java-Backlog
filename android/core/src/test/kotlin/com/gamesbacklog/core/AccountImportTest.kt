package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AccountImportTest {
    @Test
    fun cleansStoreNames() {
        assertEquals("The Last of Us Part II", AccountImport.cleanTitle("The Last of Us™ Part II"))
        assertEquals("Marvel's Spider-Man", AccountImport.cleanTitle("Marvel's Spider-Man Trophies"))
        assertEquals("Hades", AccountImport.cleanTitle("Hades (PS5)"))
    }

    @Test
    fun psnVersionsBecomeOneGame() {
        val list = AccountImport.fromPsn(
            listOf(
                PsnTitle("A", "trophy", "Hades", "PS4", null, 49, earnedPlatinum = true),
                PsnTitle("B", "trophy2", "Hades™", "PS5", null, 49),
                PsnTitle("C", "trophy2", "Astro Bot Demo", "PS5", null, 5),
            ),
        )
        assertEquals(2, list.size)
        assert(list.first { it.name == "Hades" }.platinum)
        assertFalse(list.first { it.name.startsWith("Astro") }.suggested)
    }

    @Test
    fun steamProfileGames() {
        val html = """<div class="game_name"><a class="whiteLink" href="https://steamcommunity.com/app/3321460">Crimson Desert Enhanced</a></div>
            <div class="game_name"><a class="whiteLink" href="https://steamcommunity.com/app/431960">Wallpaper Engine</a></div>"""
        assertEquals(listOf(3321460L to "Crimson Desert Enhanced", 431960L to "Wallpaper Engine"), AccountImport.parseSteamProfileGames(html))
        assertFalse(AccountImport.fromSteam(AccountImport.parseSteamProfileGames(html)).last().suggested)
        assertEquals("76561198979190832", AccountImport.parseSteamId64("<profile><steamID64>76561198979190832</steamID64>"))
        assertEquals(listOf(10L to "Counter-Strike"), AccountImport.parseSteamOwned("""{"response":{"game_count":1,"games":[{"appid":10,"name":"Counter-Strike","playtime_forever":5}]}}"""))
    }
}
