package com.gamesbacklog.core

sealed interface TournamentState {
    /**
     * One match of a single-elimination bracket.
     * [queue] holds the games of this round still waiting to play, [advanced] the ones already through.
     */
    data class Battle(
        val left: Game,
        val right: Game,
        val queue: List<Game>,
        val advanced: List<Game>,
        val round: Int,
        val roundSize: Int,
        val total: Int,
        val decided: Int,
    ) : TournamentState {
        val totalMatches: Int get() = (total - 1).coerceAtLeast(1)
        val progress: Float get() = decided.toFloat() / totalMatches
        val matchInRound: Int get() = advanced.size + 1
        val matchesInRound: Int get() = roundSize / 2
        val roundName: String get() = when {
            roundSize <= 2 -> "Final"
            roundSize <= 4 -> "Semifinal"
            roundSize <= 8 -> "Quartas de final"
            roundSize <= 16 -> "Oitavas de final"
            else -> "Rodada $round"
        }
    }

    data class Winner(val game: Game, val drawn: Boolean = false, val drawId: Long = 0) : TournamentState
}

object Tournament {

    fun start(selected: List<Game>, shuffle: (List<Game>) -> List<Game> = { it.shuffled() }): TournamentState.Battle? {
        if (selected.size < 2) return null
        val games = shuffle(selected)
        return next(games, emptyList(), 1, games.size, games.size, 0) as TournamentState.Battle
    }

    fun draw(pool: List<Game>, pick: (List<Game>) -> Game = { it.random() }): TournamentState.Winner? =
        if (pool.isEmpty()) null else TournamentState.Winner(pick(pool), drawn = true)

    fun vote(battle: TournamentState.Battle, winner: Game): TournamentState =
        next(battle.queue, battle.advanced + winner, battle.round, battle.roundSize, battle.total, battle.decided + 1)

    private fun next(
        queue: List<Game>,
        advanced: List<Game>,
        round: Int,
        roundSize: Int,
        total: Int,
        decided: Int,
    ): TournamentState {
        if (queue.size >= 2) {
            return TournamentState.Battle(queue[0], queue[1], queue.drop(2), advanced, round, roundSize, total, decided)
        }
        // A leftover game gets a bye into the next round.
        val through = advanced + queue
        if (through.size == 1) return TournamentState.Winner(through.single())
        return next(through, emptyList(), round + 1, through.size, total, decided)
    }
}
