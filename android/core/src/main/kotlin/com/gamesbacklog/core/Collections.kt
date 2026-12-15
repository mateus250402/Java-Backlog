package com.gamesbacklog.core

import kotlinx.serialization.Serializable

/** A list the user made, like "Zerar com a namorada" or "Clássicos do PS2". */
data class GameCollection(
    val id: Long,
    val name: String,
    val gameIds: Set<Long> = emptySet(),
)

/**
 * A collection in a backup, since ids differ between devices. [items] tells same-titled games apart
 * (IGDB id, year); [games] keeps the titles, for backups made before [items] existed and older app versions.
 */
@Serializable
data class BackupCollection(
    val name: String,
    val games: List<String> = emptyList(),
    val items: List<GameRef> = emptyList(),
) {
    val refs: List<GameRef> get() = items.ifEmpty { games.map { GameRef(it) } }
}

object CollectionRules {
    const val MAX_NAME = 40

    /** Error to show for this name, or null when it can be used. [ignoreId] is the collection being renamed. */
    fun validate(name: String, existing: List<GameCollection>, ignoreId: Long? = null): String? {
        val clean = name.trim()
        return when {
            clean.isEmpty() -> "Dê um nome à coleção."
            clean.length > MAX_NAME -> "Use até $MAX_NAME caracteres."
            existing.any { it.id != ignoreId && key(it.name) == key(clean) } -> "Já existe uma coleção com esse nome."
            else -> null
        }
    }

    fun key(name: String) = name.trim().lowercase()

    fun toBackup(collections: List<GameCollection>, games: List<Game>): List<BackupCollection> {
        val byId = games.associateBy { it.id }
        return collections.map { c ->
            val refs = c.gameIds.mapNotNull(byId::get).map(GameIdentity::ref).sortedWith(compareBy({ it.title }, { it.year ?: 0 }))
            BackupCollection(c.name, refs.map { it.title }, refs)
        }
    }

    /**
     * Ids of [games] for each backup collection, matched by IGDB id, else title (case, accents and symbols ignored)
     * and release year.
     * Collections with the same name as an existing one are merged into it.
     */
    fun restorePlan(backup: List<BackupCollection>, games: List<Game>): List<Pair<String, Set<Long>>> {
        val index = GameIdentity.Index(games)
        return backup
            .filter { it.name.isNotBlank() }
            .groupBy { key(it.name) }
            .map { (_, same) ->
                val ids = same.flatMap { it.refs }.flatMap(index::find).map { it.id }.toSet()
                same.first().name.trim().take(MAX_NAME) to ids
            }
    }
}
