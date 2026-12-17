package com.gamesbacklog.core

data class LegacyUser(val id: Long, val email: String, val gameCount: Int)

data class ImportPlan(val toAdd: List<Game>, val duplicates: Int)

object ImportMerge {

    /**
     * Games of [incoming] not in [existing]; same-titled games with another IGDB id or release year are
     * kept apart, and so is the same game on another platform (played on PS, wanted on PC).
     */
    fun plan(existing: List<Game>, incoming: List<Game>): ImportPlan {
        val seen = GameIdentity.Index(existing)
        val toAdd = mutableListOf<Game>()
        var duplicates = 0
        for (game in incoming) {
            if (game.title.isBlank()) continue
            val clean = game.copy(id = 0, title = game.title.trim())
            if (seen.find(clean).none { it.platform == clean.platform }) {
                toAdd += clean
                seen.add(clean)
            } else {
                duplicates++
            }
        }
        return ImportPlan(toAdd, duplicates)
    }
}
