package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DuplicatesTest {
    private val backlog = listOf(
        Game(id = 1, title = "Papers, Please", coverUrl = "https://images.igdb.com/igdb/image/upload/t_720p/co1abc.jpg"),
        Game(id = 2, title = "Hollow Knight", igdbId = 14593),
        Game(id = 3, title = "Pokémon Emerald"),
    )

    @Test
    fun findsByTitleIgnoringSymbolsAndAccents() {
        assertEquals(1L, Duplicates.find(backlog, "Papers Please")?.id)
        assertEquals(3L, Duplicates.find(backlog, "pokemon emerald")?.id)
        assertNull(Duplicates.find(backlog, "Hollow Knight: Silksong"))
    }

    @Test
    fun findsByCoverAndIgdbId() {
        assertEquals(1L, Duplicates.find(backlog, "Outro nome", "//images.igdb.com/igdb/image/upload/t_thumb/co1abc.png")?.id)
        assertEquals(2L, Duplicates.find(backlog, "HK", igdbId = 14593)?.id)
        assertNull(Duplicates.find(backlog, "Hollow Knight", ignoreId = 2))
    }

    @Test
    fun groupsDuplicates() {
        val games = backlog + Game(id = 4, title = "Papers Please") + Game(id = 5, title = "Celeste")
        val groups = Duplicates.groups(games)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 4L), groups.single().map { it.id }.toSet())
    }

    @Test
    fun lengthFilterAndQueueTime() {
        val games = listOf(
            Game(title = "A", timeToBeat = 8.0),
            Game(title = "B", timeToBeat = 10.0, hours = 4.0),
            Game(title = "C", timeToBeat = 25.0),
            Game(title = "D", timeToBeat = 60.0, played = true),
            Game(title = "E", timeToBeat = 0.0),
            Game(title = "F"),
        )
        assertEquals(listOf("A", "B"), games.filter(GameLength.SHORT::matches).map { it.title })
        assertEquals(listOf("C"), games.filter(GameLength.MEDIUM::matches).map { it.title })
        val q = Backlog.hoursToBeat(games)
        assertEquals(39.0, q.hours)
        assertEquals(3, q.withData)
        assertEquals(5, q.total)
    }

    @Test
    fun parsesTimeToBeat() {
        val body = """[{"id":1,"game_id":14593,"hastily":72000,"normally":108000,"completely":180000,"count":50},{"id":2,"game_id":7,"completely":3600}]"""
        val map = IgdbQueries.parseTimeToBeat(body)
        assertEquals(30.0, map.getValue(14593).main)
        assertEquals(1.0, map.getValue(7).main)
        val multi = IgdbQueries.multiOn(listOf(NamedQuery("t", IgdbQueries.timeToBeat(listOf(1L, 2L)), "game_time_to_beats")))
        assertEquals("query game_time_to_beats \"t\" { fields game_id, hastily, normally, completely, count; where game_id = (1,2); limit 500; };", multi)
    }
}

class HltbTest {
    @Test
    fun findsSearchPathAndParses() {
        val js = """a=1;let r=await fetch("/api/seek/".concat("abc"),{method:"POST",headers:h,body:JSON.stringify(e)});"""
        assertEquals("api/seek", HltbClient.searchPathIn(js))
        val body = """{"data":[{"game_name":"Papers, Please","comp_main":18000,"comp_plus":36000,"comp_100":0},{"game_name":"Other"}]}"""
        val list = HltbClient.parse(body)
        assertEquals(5.0, list.first().main)
        assertNull(list.first().full)
        assertEquals("Papers, Please", HltbClient.pick(list, "Papers Please")?.name)
        assertNull(HltbClient.pick(list, "Hades"))
    }
}
