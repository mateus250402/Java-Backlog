package com.gamesbacklog.core

data class LegacyUser(val id: Long, val email: String, val gameCount: Int)

data class ImportPlan(val toAdd: List<Game>, val duplicates: Int)

object ImportMerge {

    fun plan(existing: List<Game>, incoming: List<Game>): ImportPlan {
        val seen = existing.map { key(it.title) }.toMutableSet()
        val toAdd = mutableListOf<Game>()
        var duplicates = 0
        for (game in incoming) {
            if (game.title.isBlank()) continue
            if (seen.add(key(game.title))) toAdd += game.copy(id = 0, title = game.title.trim()) else duplicates++
        }
        return ImportPlan(toAdd, duplicates)
    }

    private fun key(title: String) = title.trim().lowercase()
}
