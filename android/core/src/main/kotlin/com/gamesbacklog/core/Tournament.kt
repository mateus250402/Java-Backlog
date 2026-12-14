package com.gamesbacklog.core

sealed interface TournamentState {
    data class Winner(val game: Game, val drawn: Boolean = false, val drawId: Long = 0) : TournamentState
}

/** "O que jogar?": draws one game from the (mood-filtered) queue. */
object Tournament {
    fun draw(pool: List<Game>, pick: (List<Game>) -> Game = { it.random() }): TournamentState.Winner? =
        if (pool.isEmpty()) null else TournamentState.Winner(pick(pool), drawn = true)
}
