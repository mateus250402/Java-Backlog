package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PsnTest {
    @Test
    fun parsesTitlesAndTrophies() {
        val page = Json.parseToJsonElement(
            """{"trophyTitles":[{"npServiceName":"trophy2","npCommunicationId":"NPWR11111_00","trophyTitleName":"Grand Theft Auto VI",
            "trophyTitlePlatform":"PS5","trophyTitleIconUrl":"https://x/i.png","definedTrophies":{"bronze":40,"silver":10,"gold":4,"platinum":1}}],
            "nextOffset":null,"totalItemCount":1}""",
        ).jsonObject
        val titles = Psn.parseTitles(page)
        assertEquals("NPWR11111_00", titles[0].npCommunicationId)
        assertEquals(55, titles[0].total)

        val defs = Json.parseToJsonElement(
            """{"trophies":[{"trophyId":0,"trophyType":"platinum","trophyName":"Lenda","trophyDetail":"Todos","trophyIconUrl":"https://x/0.png"},
            {"trophyId":1,"trophyType":"bronze","trophyName":"Bem-vindo","trophyDetail":"Comece","trophyIconUrl":"https://x/1.png"}]}""",
        ).jsonObject
        val trophies = Psn.parseTrophies(defs, mapOf(1 to 87.5))
        assertEquals(TrophyType.PLATINUM, trophies[0].type)
        assertEquals(87.5, trophies[1].rarity)
        assertNull(trophies[0].rarity)
    }

    @Test
    fun picksTheGamesSet() {
        val t = { id: String, name: String, platform: String, total: Int -> PsnTitle(id, "trophy2", name, platform, null, total) }
        val list = listOf(
            t("A", "Grand Theft Auto V", "PS4", 77),
            t("B", "Grand Theft Auto VI", "PS5", 55),
            t("C", "Ghost of Tsushima", "PS4", 52),
            t("D", "Ghost of Tsushima", "PS5", 52),
        )
        assertEquals("B", Psn.bestTitle(list, "Grand Theft Auto VI")?.npCommunicationId)
        assertEquals("D", Psn.bestTitle(list, "Ghost of Tsushima")?.npCommunicationId)
        assertNull(Psn.bestTitle(list, "Hades"))
        assertEquals("Grand Theft Auto VI", Psn.bestTitle(list, "Grand Theft Auto VI: Edição Especial")?.name)
        assertEquals("com.scee.psxandroid.scecompcall://redirect/?code=v3.abc&cid=1".let { Psn.codeFrom(it) }, "v3.abc")
    }

    @Test
    fun npssoFromPastedText() {
        val t = "a".repeat(30) + "B9".repeat(17)
        assertEquals(t, Psn.npssoFrom("{\"npsso\":\"$t\"}"))
        assertEquals(t, Psn.npssoFrom("  $t \n"))
        assertNull(Psn.npssoFrom("{\"error\":\"invalid_grant\",\"error_description\":\"Invalid login\"}"))
        assertNull(Psn.codeFrom("https://my.account.sony.com/sonyacct/signin/?a=1&error=login_required&error_code=4165"))
    }

    @Test
    fun searchTitlesMatchesAllWords() {
        val t = listOf(
            PsnTitle("A", "trophy2", "Grand Theft Auto VI", "PS5", null, 50),
            PsnTitle("B", "trophy", "Grand Theft Auto V", "PS4", null, 70),
            PsnTitle("C", "trophy2", "Hades II", "PS5", null, 40),
        )
        assertEquals(listOf("A", "B"), Psn.searchTitles(t, "grand theft").map { it.npCommunicationId })
        assertEquals("A", Psn.searchTitles(t, "Grand Theft Auto VI").first().npCommunicationId)
        assertEquals(emptyList(), Psn.searchTitles(t, "zelda"))
    }
}
