package com.gamesbacklog.core

import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EarnedSyncTest {
    @Test
    fun steamProfileFromWhatTheUserTypes() {
        assertEquals("https://steamcommunity.com/id/mateus", Trophies.steamProfileBase("https://steamcommunity.com/id/mateus/"))
        assertEquals("https://steamcommunity.com/profiles/76561197960287930", Trophies.steamProfileBase("76561197960287930"))
        assertEquals("https://steamcommunity.com/profiles/76561197960287930", Trophies.steamProfileBase("steamcommunity.com/profiles/76561197960287930/games"))
        assertEquals("https://steamcommunity.com/id/mateus_02", Trophies.steamProfileBase("mateus_02"))
        assertNull(Trophies.steamProfileBase("não sei"))
    }

    @Test
    fun steamUnlockedFromProfilePage() {
        val data = """{"mutations":[],"queries":[
            {"state":{"data":{"appid":440,"achievements":{"1":{"internal_key":1,"unlocked":true,"unlock_time":1382279418},"2":{"internal_key":2,"progress":5}}}},"queryKey":["achievements",440,"user_achievements","7656"]},
            {"state":{"data":{"groups":[{"achievements":[{"internal_key":1,"name":"Primeiro da Classe"},{"internal_key":2,"name":"Outra"}]}]}},"queryKey":["achievements",440,"schema_v2"]}
        ]}"""
        val html = "<script>x={\"queryData\":" + Json.encodeToString(String.serializer(), data) + "}</script>"
        assertEquals(mapOf("primeiro da classe" to 1382279418000L), Trophies.parseSteamEarned(html))
        assertEquals(emptyMap(), Trophies.parseSteamEarned("<html>privado</html>"))
    }

    @Test
    fun psnEarnedByTrophyId() {
        val defs = Json.parseToJsonElement("""{"trophies":[{"trophyId":0,"trophyName":"Platina"},{"trophyId":1,"trophyName":"Só na Gambiarra"}]}""").jsonObject
        val mine = Json.parseToJsonElement(
            """{"trophies":[{"trophyId":0,"earned":false},{"trophyId":1,"earned":true,"earnedDateTime":"2020-06-20T10:00:00Z"}]}""",
        ).jsonObject
        assertEquals(mapOf("só na gambiarra" to 1592647200000L), Psn.parseEarned(defs, mine))
    }
}
