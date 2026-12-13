package com.gamesbacklog.core

sealed interface TournamentState {
    data class Battle(
        val left: Game,
        val right: Game,
        val remaining: List<Game>,
        val total: Int,
    ) : TournamentState {
        val progress: Float get() = if (total > 0) (total - remaining.size - 1).toFloat() / total else 0f
    }

    data class Winner(val game: Game, val drawn: Boolean = false, val drawId: Long = 0) : TournamentState
}

object Tournament {

    fun start(selected: List<Game>, shuffle: (List<Game>) -> List<Game> = { it.shuffled() }): TournamentState.Battle? {
        if (selected.size < 2) return null
        val games = shuffle(selected)
        return TournamentState.Battle(games[0], games[1], games.drop(2), games.size)
    }

    fun draw(pool: List<Game>, pick: (List<Game>) -> Game = { it.random() }): TournamentState.Winner? =
        if (pool.isEmpty()) null else TournamentState.Winner(pick(pool), drawn = true)

    fun vote(battle: TournamentState.Battle, winner: Game): TournamentState {
        val next = battle.remaining.firstOrNull() ?: return TournamentState.Winner(winner)
        return TournamentState.Battle(winner, next, battle.remaining.drop(1), battle.total)
    }
}
