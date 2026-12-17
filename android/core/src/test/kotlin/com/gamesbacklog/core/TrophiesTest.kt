package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrophiesTest {

    private val page = """
        <ul class="list-unordered-base">
          <li class="award platinum" data-type="platinum">
            <img src="https://m.exophase.com/psn/awards/s/6ddj101g.png?x" alt="">
            <div class="award-details">
              <div class="award-title"><a href="https://www.exophase.com/trophy/octopath-traveler-psn/738567-a-story-all-your-own">A Story All Your Own</a></div>
              <div class="award-description"><p>Unlocked all trophies.</p></div>
            </div>
            <div class="award-rarity"><span>26.92%</span> (164.00)</div>
          </li>
          <li class="award bronze" data-type="bronze">
            <img src="https://m.exophase.com/psn/awards/s/b885171e.png?x" alt="">
            <div class="award-title"><a href="https://www.exophase.com/trophy/octopath-traveler-psn/738568-the-journey-begins">The Journey Begins</a></div>
            <div class="award-description"><p>Embarked on a journey &amp; more.</p></div>
            <div class="award-rarity"><span>91.30%</span> (2.00)</div>
          </li>
          <li class="award">
            <img src="https://m.exophase.com/steam/awards/s/abc.png" alt="">
            <a href="https://www.exophase.com/achievement/foo-steam/1-first-break">First Break</a>
            <p>Broke an enemy.</p>
            <span>100.00%</span>
          </li>
        </ul>
    """.trimIndent()

    @Test
    fun parsesTrophyPage() {
        val defs = Trophies.parsePage(page)
        assertEquals(listOf("A Story All Your Own", "The Journey Begins", "First Break"), defs.map { it.name })
        assertEquals("Unlocked all trophies.", defs[0].description)
        assertEquals(TrophyType.PLATINUM, defs[0].type)
        assertEquals(26.92, defs[0].rarity)
        assertEquals("https://m.exophase.com/psn/awards/s/6ddj101g.png?x", defs[0].iconUrl)
        assertEquals("Embarked on a journey & more.", defs[1].description)
        assertEquals(TrophyType.BRONZE, defs[1].type)
        assertEquals(91.30, defs[1].rarity)
        assertNull(defs[2].type)
        assertEquals("https://m.exophase.com/steam/awards/s/abc.png", defs[2].iconUrl)
    }

    @Test
    fun parsesSearch() {
        val body = """
            {"success":true,"games":{"list":[
              {"master_id":1,"title":"Soccer Story","environment_slug":"psn","platforms":[{"name":"PS5","slug":"ps5"}],
               "endpoint_awards":"https://www.exophase.com/game/soccer-story-psn/trophies/","total_awards":21,
               "images":{"s":"s.png","m":"m.png","l":"l.png"}},
              {"master_id":2,"title":"Soccer Story","environment_slug":"nintendo","platforms":[{"name":"Switch"}],
               "endpoint_awards":"https://www.exophase.com/game/soccer-story-nintendo/","total_awards":0}
            ]}}
        """.trimIndent()
        val lists = Trophies.parseSearch(body)
        assertEquals(2, lists.size)
        assertEquals(listOf("PS5"), lists[0].platforms)
        assertEquals("psn", lists[0].environment)
        assertEquals(21, lists[0].total)
        assertEquals("m.png", lists[0].iconUrl)
    }

    @Test
    fun oddSearchAnswersMeanNothingFound() {
        assertEquals(0, Trophies.parseSearch("\"blocked\"").size)
        assertEquals(0, Trophies.parseSearch("<html>Cloudflare</html>").size)
        assertEquals(0, Trophies.parseSearch("""{"success":true,"games":null}""").size)
        val lists = Trophies.parseSearch(
            """{"games":{"list":[{"title":"Project Zomboid","endpoint_awards":"u","images":null,"platforms":null,"total_awards":null}]}}""",
        )
        assertEquals(1, lists.size)
        assertEquals(null, lists[0].iconUrl)
    }
}

class SteamTrophiesTest {
    @Test
    fun parsesSteamCommunityPage() {
        val html = javaClass.getResource("/steam_achievements.html")!!.readText()
        val defs = Trophies.parseSteam(html, 1245620)
        assertEquals(42, defs.size)
        assertEquals("Anel Prístino", defs[0].name)
        assertEquals("Obteve todas as conquistas", defs[0].description)
        assertEquals(10.5, defs[0].rarity)
        assertEquals(Trophies.steamIcon(1245620, "1cb1fe89084e822bd7d9ad4df66bc7f917995b38.jpg"), defs[0].iconUrl)
        assertEquals("Conquistou o final \"Lorde Prístino\"", defs[1].description)
    }

    @Test
    fun steamAppIdFromIgdb() {
        val body = """[{"id":1,"uid":"x","url":"https://www.gog.com/game/x"},{"id":2,"uid":"1245620","url":"https://store.steampowered.com/app/1245620"}]"""
        assertEquals(1245620L, Trophies.steamAppId(body))
        assertEquals(null, Trophies.steamAppId("[]"))
    }
}
