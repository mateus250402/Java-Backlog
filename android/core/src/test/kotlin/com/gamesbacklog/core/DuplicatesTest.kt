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
    fun samePlatformDuplicatesFromAccountImport() {
        val cover = "https://images.igdb.com/igdb/image/upload/t_cover_big/co1.jpg"
        val games = listOf(
            Game(id = 22, title = "Battlefield 4", platform = "PlayStation", igdbId = 1979, played = true, score = 8.5, coverUrl = cover),
            Game(id = 589, title = "Battlefield 4", platform = "PlayStation", igdbId = 1979, played = true, dropped = true, finishedAt = 5, addedAt = 100),
            // Wrong IGDB match without cover: same title still joins.
            Game(id = 23, title = "No Man's Sky", platform = "PlayStation", igdbId = 3225, coverUrl = cover, played = true),
            Game(id = 586, title = "No Man’s Sky", platform = "PlayStation", igdbId = 329714, addedAt = 100),
            Game(id = 126, title = "Arise: A Simple Story", platform = "PlayStation", igdbId = 122563, coverUrl = cover),
            Game(id = 585, title = "Arise", platform = "PlayStation", igdbId = 362992, addedAt = 100),
            // Kept apart: other platform, other game with a cover, remaster with a cover.
            Game(id = 449, title = "God of War", platform = RETRO, igdbId = 549, coverUrl = cover),
            Game(id = 501, title = "God of War", platform = "PlayStation", igdbId = 19560, coverUrl = cover),
            Game(id = 103, title = "Far Cry 3", platform = "PlayStation", igdbId = 529, coverUrl = cover),
            Game(id = 525, title = "Far Cry 3: Classic Edition", platform = "PlayStation", igdbId = 86389, coverUrl = cover, addedAt = 100),
        )
        val groups = Duplicates.samePlatform(games).associate { (keep, rest) -> keep.id to rest.map { it.id } }
        assertEquals(mapOf(22L to listOf(589L), 23L to listOf(586L), 126L to listOf(585L)), groups)
    }

    @Test
    fun mergeKeepsUserDataAndFillsGaps() {
        val mine = Game(id = 1, title = "Titanfall 2", platform = "PlayStation", played = true, score = 9.5, igdbId = 17447)
        val imported = Game(id = 2, title = "Titanfall 2", platform = "PlayStation", played = true, dropped = true, platinumed = false,
            finishedAt = 77, addedAt = 100, hours = 3.0, coverUrl = "c")
        val m = Duplicates.merge(mine, imported)
        assertEquals(1L, m.id)
        assertEquals(9.5, m.score)
        assertEquals(false, m.dropped)
        assertEquals(77L, m.finishedAt)
        assertEquals(3.0, m.hours)
        assertEquals("c", m.coverUrl)
        assertEquals(true, Duplicates.merge(Game(title = "X", wishlist = true), Game(title = "X", played = true, platinumed = true)).let { it.platinumed && it.played && !it.wishlist })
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
