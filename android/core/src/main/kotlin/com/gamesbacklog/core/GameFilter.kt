package com.gamesbacklog.core

import java.time.Instant
import java.time.ZoneId

enum class SortOrder(val label: String) {
    RECENT("Mais Recentes"),
    ALPHA("Ordem Alfabética"),
    SCORE("Ordenar por Nota"),
}

enum class GroupBy(val label: String) {
    NONE("Sem grupos"),
    STATUS("Agrupar por status"),
    PLATFORM("Agrupar por plataforma"),
    YEAR("Agrupar por ano de término"),
}

data class BacklogFilter(
    val search: String = "",
    val platform: String = "",
    val sort: SortOrder = SortOrder.RECENT,
    val group: GroupBy = GroupBy.NONE,
    val wantToPlay: Boolean = false,
    val playing: Boolean = false,
    val played: Boolean = false,
    val platinumed: Boolean = false,
    val dropped: Boolean = false,
    val wishlist: Boolean = false,
    /** Id of the collection to show, or null for all games. */
    val collection: Long? = null,
    /** Name of the franchise to show, or null for all games. */
    val franchise: String? = null,
    val length: GameLength? = null,
) {
    val isDefault: Boolean get() = copy(sort = SortOrder.RECENT, group = GroupBy.NONE) == BacklogFilter()
}

data class GameGroup(val title: String, val games: List<Game>)

object GameFilter {

    fun apply(
        games: List<Game>,
        filter: BacklogFilter,
        collections: List<GameCollection> = emptyList(),
        franchises: List<Franchise> = emptyList(),
    ): List<Game> {
        var result = games
        filter.franchise?.let { name ->
            franchises.firstOrNull { it.name == name }?.let { f -> result = result.filter { it.id in f.gameIds } }
        }
        filter.collection?.let { id ->
            collections.firstOrNull { it.id == id }?.let { c -> result = result.filter { it.id in c.gameIds } }
        }
        if (filter.platform.isNotEmpty()) result = result.filter { it.platform == filter.platform }
        if (filter.search.isNotEmpty()) {
            val lower = filter.search.lowercase()
            result = result.filter { it.title.lowercase().contains(lower) }
        }
        if (filter.wantToPlay) result = result.filter { it.inQueue && !it.playing }
        if (filter.playing) result = result.filter { it.playing }
        if (filter.played) result = result.filter { it.played && !it.dropped }
        if (filter.dropped) result = result.filter { it.dropped }
        if (filter.platinumed) result = result.filter { it.platinumed }
        if (filter.wishlist) result = result.filter { it.wishlist }
        filter.length?.let { l -> result = result.filter(l::matches) }
        return sort(result, filter.sort)
    }

    fun sort(games: List<Game>, sort: SortOrder): List<Game> = when (sort) {
        SortOrder.SCORE -> games.sortedByDescending { it.score }
        SortOrder.ALPHA -> games.sortedBy { it.title.lowercase() }
        SortOrder.RECENT -> games.sortedByDescending { it.id }
    }

    fun statusLabel(game: Game): String = when {
        game.platinumed -> "Platinado"
        game.dropped -> "Abandonado"
        game.played -> "Finalizado"
        game.playing -> "Jogando agora"
        game.wishlist -> "Lista de desejos"
        else -> "Quero jogar"
    }

    private val statusOrder = listOf("Jogando agora", "Quero jogar", "Finalizado", "Abandonado", "Platinado", "Lista de desejos")

    fun group(games: List<Game>, by: GroupBy, zone: ZoneId = java.time.ZoneOffset.UTC): List<GameGroup> = when (by) {
        GroupBy.NONE -> listOf(GameGroup("", games))
        GroupBy.STATUS -> games.groupBy(::statusLabel)
            .entries.sortedBy { statusOrder.indexOf(it.key) }
            .map { GameGroup(it.key, it.value) }
        GroupBy.PLATFORM -> games.groupBy { it.platform }
            .entries.sortedBy { PLATFORMS.indexOf(it.key).let { i -> if (i < 0) 99 else i } }
            .map { GameGroup(it.key, it.value) }
        GroupBy.YEAR -> {
            val byYear = games.groupBy { g -> if (g.played) finishYear(g, zone) else null }
            val years = byYear.keys.filterNotNull().sortedDescending().map { GameGroup(it.toString(), byYear.getValue(it)) }
            val undated = games.filter { it.played && finishYear(it, zone) == null }
            val notFinished = games.filter { !it.played }
            years +
                listOfNotNull(
                    undated.takeIf { it.isNotEmpty() }?.let { GameGroup("Terminados sem data", it) },
                    notFinished.takeIf { it.isNotEmpty() }?.let { GameGroup("Ainda não terminados", it) },
                )
        }
    }.filter { it.games.isNotEmpty() || by == GroupBy.NONE }

    fun finishYear(game: Game, zone: ZoneId = java.time.ZoneOffset.UTC): Int? =
        game.finishedAt?.let { Instant.ofEpochMilli(it).atZone(zone).year }
}
