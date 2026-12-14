package com.gamesbacklog.core

/**
 * "Com qual humor?" filter for the draw / tournament. Each mood is matched against the IGDB
 * genres and themes saved on the game. A game with no genres or themes matches no mood.
 * Exclusions win over inclusions, so a mood stays strict: an action game with a puzzle tag
 * is not relaxing.
 */
enum class Mood(val label: String, val hint: String) {
    SHORT("Curto", "Dá para terminar rápido"),
    RELAXING("Relaxante", "Sem combate nem pressão"),
    STORY("História", "Narrativa em primeiro plano"),
    CHALLENGE("Desafio", "Testar a habilidade"),
    ACTION("Ação", "Adrenalina"),
    SCARY("Terror", "Para jogar de luz apagada"),
    ;

    /**
     * [hoursToBeat] (main story, in hours) takes priority over the genre guess for [SHORT]
     * when it is known.
     */
    fun matches(game: Game, hoursToBeat: Double? = null): Boolean {
        if (this == SHORT && hoursToBeat != null && hoursToBeat > 0) return hoursToBeat <= SHORT_HOURS
        val t = Tags(tags(game.genres), tags(game.themes))
        if (t.genres.isEmpty() && t.themes.isEmpty()) return false
        return when (this) {
            SHORT -> !t.g(RPG, STRATEGY, RTS, TBS, MOBA, SIMULATOR, ADVENTURE) &&
                !t.th(OPEN_WORLD, SANDBOX, FOUR_X) &&
                t.g(ARCADE, PUZZLE, PLATFORM, FIGHTING, RACING, SPORT, PINBALL, VISUAL_NOVEL, QUIZ)

            RELAXING -> !t.g(SHOOTER, FIGHTING, HACK, RTS, MOBA, SPORT, RACING) &&
                !t.th(ACTION_THEME, HORROR, SURVIVAL, WARFARE, STEALTH, THRILLER, OPEN_WORLD, EROTIC) &&
                (t.g(PUZZLE, SIMULATOR, POINT_CLICK, CARD_BOARD, MUSIC, VISUAL_NOVEL, QUIZ, PINBALL) ||
                    t.th(KIDS, PARTY, COMEDY, EDUCATIONAL) ||
                    (t.g(ADVENTURE) && t.g(INDIE)))

            STORY -> !t.g(SPORT, RACING, FIGHTING, MOBA, PINBALL, QUIZ, ARCADE, CARD_BOARD) &&
                !t.th(PARTY, KIDS, EDUCATIONAL) &&
                (t.g(VISUAL_NOVEL, POINT_CLICK) ||
                    t.th(DRAMA, MYSTERY, ROMANCE) ||
                    (t.g(RPG, ADVENTURE) && t.th(HISTORICAL, FANTASY, SCI_FI, THRILLER)))

            CHALLENGE -> !t.g(VISUAL_NOVEL, POINT_CLICK, QUIZ, CARD_BOARD) &&
                !t.th(KIDS, EDUCATIONAL, PARTY) &&
                (t.g(FIGHTING, STRATEGY, TACTICAL, RTS, TBS, HACK, ARCADE, PLATFORM) || t.th(SURVIVAL))

            ACTION -> !t.g(VISUAL_NOVEL, POINT_CLICK, QUIZ, CARD_BOARD, TBS) &&
                !t.th(KIDS, EDUCATIONAL) &&
                (t.g(SHOOTER, HACK, FIGHTING) || t.th(ACTION_THEME, WARFARE))

            SCARY -> t.th(HORROR)
        }
    }

    private class Tags(val genres: Set<String>, val themes: Set<String>) {
        fun g(vararg names: String) = names.any { it in genres }
        fun th(vararg names: String) = names.any { it in themes }
    }

    companion object {
        const val SHORT_HOURS = 12.0

        private const val POINT_CLICK = "Point-and-click"
        private const val FIGHTING = "Fighting"
        private const val SHOOTER = "Shooter"
        private const val MUSIC = "Music"
        private const val PLATFORM = "Platform"
        private const val PUZZLE = "Puzzle"
        private const val RACING = "Racing"
        private const val RTS = "Real Time Strategy (RTS)"
        private const val RPG = "Role-playing (RPG)"
        private const val SIMULATOR = "Simulator"
        private const val SPORT = "Sport"
        private const val STRATEGY = "Strategy"
        private const val TBS = "Turn-based strategy (TBS)"
        private const val TACTICAL = "Tactical"
        private const val HACK = "Hack and slash/Beat 'em up"
        private const val QUIZ = "Quiz/Trivia"
        private const val PINBALL = "Pinball"
        private const val ADVENTURE = "Adventure"
        private const val INDIE = "Indie"
        private const val ARCADE = "Arcade"
        private const val VISUAL_NOVEL = "Visual Novel"
        private const val CARD_BOARD = "Card & Board Game"
        private const val MOBA = "MOBA"

        private const val ACTION_THEME = "Action"
        private const val FANTASY = "Fantasy"
        private const val SCI_FI = "Science fiction"
        private const val HORROR = "Horror"
        private const val THRILLER = "Thriller"
        private const val SURVIVAL = "Survival"
        private const val HISTORICAL = "Historical"
        private const val STEALTH = "Stealth"
        private const val COMEDY = "Comedy"
        private const val DRAMA = "Drama"
        private const val SANDBOX = "Sandbox"
        private const val EDUCATIONAL = "Educational"
        private const val KIDS = "Kids"
        private const val OPEN_WORLD = "Open world"
        private const val WARFARE = "Warfare"
        private const val PARTY = "Party"
        private const val FOUR_X = "4X (explore, expand, exploit, and exterminate)"
        private const val EROTIC = "Erotic"
        private const val MYSTERY = "Mystery"
        private const val ROMANCE = "Romance"

        fun filter(games: List<Game>, mood: Mood?, hoursToBeat: (Game) -> Double? = { null }): List<Game> =
            if (mood == null) games else games.filter { mood.matches(it, hoursToBeat(it)) }

        private fun tags(value: String?): Set<String> =
            value?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
    }
}
