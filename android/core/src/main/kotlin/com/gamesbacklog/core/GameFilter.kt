package com.gamesbacklog.core

enum class SortOrder(val label: String) {
    RECENT("Mais Recentes"),
    ALPHA("Ordem Alfabética"),
    SCORE("Ordenar por Nota"),
}

data class BacklogFilter(
    val search: String = "",
    val platform: String = "",
    val sort: SortOrder = SortOrder.RECENT,
    val wantToPlay: Boolean = false,
    val played: Boolean = false,
    val platinumed: Boolean = false,
)

object GameFilter {

    fun apply(games: List<Game>, filter: BacklogFilter): List<Game> {
        var result = games
        if (filter.platform.isNotEmpty()) result = result.filter { it.platform == filter.platform }
        if (filter.search.isNotEmpty()) {
            val lower = filter.search.lowercase()
            result = result.filter { it.title.lowercase().contains(lower) }
        }
        if (filter.wantToPlay) result = result.filter { !it.played }
        if (filter.played) result = result.filter { it.played }
        if (filter.platinumed) result = result.filter { it.platinumed }
        return sort(result, filter.sort)
    }

    fun sort(games: List<Game>, sort: SortOrder): List<Game> = when (sort) {
        SortOrder.SCORE -> games.sortedByDescending { it.score }
        SortOrder.ALPHA -> games.sortedBy { it.title.lowercase() }
        SortOrder.RECENT -> games.sortedByDescending { it.id }
    }
}
