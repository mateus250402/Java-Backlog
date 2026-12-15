package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CollectionsTest {
    private fun g(id: Long, title: String) = Game(id = id, title = title)

    private val games = listOf(g(1, "Halo"), g(2, "Zelda"), g(3, "Pokémon Red"))
    private val ps2 = GameCollection(10, "Clássicos do PS2", setOf(1, 3))

    @Test
    fun filterByCollection() {
        assertEquals(listOf(3L, 1L), GameFilter.apply(games, BacklogFilter(collection = 10), listOf(ps2)).map { it.id })
        // Deleted collection: shows everything instead of an empty backlog.
        assertEquals(3, GameFilter.apply(games, BacklogFilter(collection = 99), listOf(ps2)).size)
        assertEquals(listOf(1L), GameFilter.apply(games, BacklogFilter(collection = 10, search = "ha"), listOf(ps2)).map { it.id })
    }

    @Test
    fun validateNames() {
        val existing = listOf(ps2)
        assertNotNull(CollectionRules.validate("  ", existing))
        assertNotNull(CollectionRules.validate("clássicos do ps2 ", existing))
        assertNull(CollectionRules.validate("Clássicos do PS2", existing, ignoreId = 10))
        assertNull(CollectionRules.validate("Zerar com a namorada", existing))
        assertNotNull(CollectionRules.validate("x".repeat(41), existing))
    }

    @Test
    fun backupRoundTripByTitle() {
        val exported = CollectionRules.toBackup(listOf(ps2), games)
        assertEquals(listOf("Clássicos do PS2" to listOf("Halo", "Pokémon Red")), exported.map { it.name to it.games })
        assertEquals(listOf("Halo", "Pokémon Red"), exported.single().items.map { it.title })
        val text = Backup.encode(Backup(games = games, collections = exported))
        assertEquals(exported, Backup.decode(text).collections)
        // Old backups have no collections.
        assertEquals(emptyList(), Backup.decode("""{"app":"games-backlog","games":[]}""").collections)

        val onOtherPhone = listOf(g(7, "pokemon red"), g(8, "HALO"), g(9, "Celeste"))
        val plan = CollectionRules.restorePlan(exported + BackupCollection("clássicos do ps2", listOf("Celeste")), onOtherPhone)
        assertEquals(listOf("Clássicos do PS2" to setOf(7L, 8L, 9L)), plan)
    }
}
