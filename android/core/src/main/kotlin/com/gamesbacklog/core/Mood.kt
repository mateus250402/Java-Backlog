package com.gamesbacklog.core

/**
 * "Com qual humor?" filter for the draw / tournament. Each mood is matched against the IGDB
 * genres and themes saved on the game. A game with no genres or themes matches no mood.
 */
enum class Mood(
    val label: String,
    val hint: String,
    private val genres: Set<String>,
    private val themes: Set<String> = emptySet(),
    private val excludedGenres: Set<String> = emptySet(),
    private val excludedThemes: Set<String> = emptySet(),
) {
    SHORT(
        "Curto", "Dá para terminar rápido",
        genres = setOf("Arcade", "Puzzle", "Platform", "Fighting", "Racing", "Sport", "Pinball", "Visual Novel", "Indie", "Quiz/Trivia", "Point-and-click"),
        excludedGenres = setOf("Role-playing (RPG)", "Strategy", "Real Time Strategy (RTS)", "Turn-based strategy (TBS)", "MOBA", "Simulator"),
        excludedThemes = setOf("Open world", "Sandbox", "4X (explore, expand, exploit, and exterminate)"),
    ),
    RELAXING(
        "Relaxante", "Sem pressão",
        genres = setOf("Puzzle", "Simulator", "Point-and-click", "Card & Board Game", "Music", "Visual Novel", "Quiz/Trivia", "Pinball"),
        themes = setOf("Sandbox", "Kids", "Party", "Comedy", "Educational"),
        excludedGenres = setOf("Shooter", "Fighting", "Hack and slash/Beat 'em up"),
        excludedThemes = setOf("Horror", "Survival", "Warfare"),
    ),
    STORY(
        "História", "Narrativa em primeiro plano",
        genres = setOf("Role-playing (RPG)", "Adventure", "Visual Novel", "Point-and-click"),
        themes = setOf("Drama", "Mystery", "Historical"),
        excludedGenres = setOf("Sport", "Racing", "Fighting", "MOBA", "Pinball"),
        excludedThemes = setOf("Party"),
    ),
    CHALLENGE(
        "Desafio", "Testar a habilidade",
        genres = setOf("Fighting", "Platform", "Strategy", "Tactical", "Real Time Strategy (RTS)", "Turn-based strategy (TBS)", "Arcade", "Hack and slash/Beat 'em up"),
        themes = setOf("Survival"),
        excludedThemes = setOf("Kids", "Educational"),
    ),
    ACTION(
        "Ação", "Adrenalina",
        genres = setOf("Shooter", "Hack and slash/Beat 'em up", "Fighting"),
        themes = setOf("Action", "Warfare"),
    ),
    SCARY(
        "Terror", "Para jogar de luz apagada",
        genres = emptySet(),
        themes = setOf("Horror"),
    ),
    ;

    /**
     * [hoursToBeat] (main story, in hours) takes priority over the genre guess for [SHORT]
     * when it is known.
     */
    fun matches(game: Game, hoursToBeat: Double? = null): Boolean {
        if (this == SHORT && hoursToBeat != null && hoursToBeat > 0) return hoursToBeat <= SHORT_HOURS
        val g = tags(game.genres)
        val t = tags(game.themes)
        if (g.any { it in excludedGenres } || t.any { it in excludedThemes }) return false
        return g.any { it in genres } || t.any { it in themes }
    }

    companion object {
        const val SHORT_HOURS = 12.0

        fun filter(games: List<Game>, mood: Mood?, hoursToBeat: (Game) -> Double? = { null }): List<Game> =
            if (mood == null) games else games.filter { mood.matches(it, hoursToBeat(it)) }

        private fun tags(value: String?): Set<String> =
            value?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
    }
}
