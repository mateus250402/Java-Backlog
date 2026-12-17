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
        assertEquals("Battlefield 4", AccountImport.cleanTitle("Troféus do Battlefield 4"))
        assertEquals("Arise", AccountImport.cleanTitle("Troféus de Arise"))
        assertEquals("Apex Legends", AccountImport.cleanTitle("Troféus Apex Legends"))
        assertEquals("STAR WARS: Squadrons", AccountImport.cleanTitle("Troféus de STAR WARS: Squadrons"))
        assertEquals("Trophy Hunter", AccountImport.cleanTitle("Trophy Hunter"))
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

    @Test
    fun groupsPlayedSimilarAndUnplayed() {
        val found = AccountImport.fromPsn(
            listOf(
                PsnTitle("1", "trophy", "Bad North", "PS4", null, 30, earnedCount = 5, progress = 20),
                PsnTitle("2", "trophy", "Absolver", "PS4", null, 30),
                PsnTitle("3", "trophy", "BioShock 2 Remastered", "PS4", null, 50, earnedCount = 3),
                PsnTitle("4", "trophy", "Hades", "PS4", null, 49, earnedCount = 49),
                PsnTitle("5", "trophy", "Celeste", "PS4", null, 30, earnedCount = 2),
            ),
        )
        val owned = listOf(Game(title = "BioShock 2", platform = "PC"), Game(title = "Hades", platform = "PlayStation"), Game(title = "Celeste", platform = "PC"))
        val out = AccountImport.classify(found, owned).associateBy { it.name }
        assertEquals(null, out["Hades"])
        assertEquals(ImportGroup.NEW, out["Bad North"]?.group)
        assertEquals("5 troféus · 20%", out["Bad North"]?.playedInfo)
        assertEquals(ImportGroup.UNPLAYED, out["Absolver"]?.group)
        assertEquals(ImportGroup.SIMILAR, out["BioShock 2 Remastered"]?.group)
        assertEquals("BioShock 2 · PC", out["BioShock 2 Remastered"]?.similarTo)
        assertEquals(ImportGroup.SIMILAR, out["Celeste"]?.group)
    }

    @Test
    fun playedGamesEnterAsFinished() {
        val played = AccountGame("Bad North", "PlayStation", "PSN", null, played = true, lastPlayedAt = 1_000L)
        assertEquals(true, AccountImport.toGame(played, "Bad North", null, 1).played)
        assertEquals(1_000L, AccountImport.toGame(played, "Bad North", null, 1).finishedAt)
        val plat = AccountImport.toGame(AccountGame("Hades", "PlayStation", "PSN", null, platinum = true), "Hades", null, 2, now = 5L)
        assertEquals(true, plat.played && plat.platinumed)
        val want = AccountImport.toGame(AccountGame("Absolver", "PlayStation", "PSN", null, played = false), "Absolver", null, 3)
        assertEquals(false, want.played)
        assertEquals(null, want.finishedAt)
        val low = AccountImport.fromPsn(listOf(PsnTitle("9", "trophy", "Absolver", "PS4", null, 40, earnedCount = 2, progress = 5))).single()
        assertEquals(true, AccountImport.toGame(low, "Absolver", null, 4).dropped)
        val deep = AccountImport.fromPsn(listOf(PsnTitle("8", "trophy", "Bad North", "PS4", null, 40, earnedCount = 20, progress = 35))).single()
        assertEquals(false, AccountImport.toGame(deep, "Bad North", null, 5).dropped)
    }

    @Test
    fun portugueseNamesGetTheIgdbName() {
        kotlin.test.assertEquals("Middle-earth: Shadow of Mordor", AccountImport.igdbName("Terra-média: Sombras de Mordor"))
        kotlin.test.assertEquals("Saint Seiya: Soldiers' Soul", AccountImport.igdbName("Os Cavaleiros do Zodíaco: Alma dos Soldados"))
        kotlin.test.assertNull(AccountImport.igdbName("Battlefield 4"))
    }
}
