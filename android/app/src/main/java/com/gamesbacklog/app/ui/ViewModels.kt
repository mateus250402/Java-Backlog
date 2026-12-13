package com.gamesbacklog.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.app.data.IgdbCredentials
import com.gamesbacklog.core.BacklogFilter
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameFilter
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.RecommendationResult
import com.gamesbacklog.core.Tournament
import com.gamesbacklog.core.TournamentState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BacklogViewModel(private val repo: BacklogRepository) : ViewModel() {

    val filter = MutableStateFlow(BacklogFilter())

    val allGames: StateFlow<List<Game>?> = repo.games
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val games: StateFlow<List<Game>?> = combine(repo.games, filter) { games, f -> GameFilter.apply(games, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun updateFilter(transform: (BacklogFilter) -> BacklogFilter) = filter.update(transform)

    fun save(game: Game) = viewModelScope.launch { repo.update(game) }

    fun delete(game: Game) = viewModelScope.launch { repo.delete(game.id) }

    fun restore(game: Game) = viewModelScope.launch { repo.restore(game) }
}

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<GameResult>? = null,
    val error: String? = null,
)

class AddGameViewModel(private val repo: BacklogRepository) : ViewModel() {

    val state = MutableStateFlow(SearchUiState())

    val ownedTitles: StateFlow<Set<String>> = repo.games
        .map { list -> list.map { it.title.lowercase() }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun onQueryChange(query: String) = state.update { it.copy(query = query) }

    fun search(query: String = state.value.query) {
        if (query.isBlank()) return
        state.update { it.copy(query = query, loading = true, error = null) }
        viewModelScope.launch {
            val result = runCatching { repo.search(query) }
            state.update {
                it.copy(
                    loading = false,
                    results = result.getOrNull() ?: it.results,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun add(game: Game, onDone: () -> Unit) = viewModelScope.launch {
        repo.add(game)
        onDone()
    }
}

data class RecommendationUiState(
    val loading: Boolean = false,
    val result: RecommendationResult? = null,
    val error: String? = null,
    val info: String? = null,
)

class RecommendationViewModel(private val repo: BacklogRepository) : ViewModel() {

    val state = MutableStateFlow(RecommendationUiState())

    fun load(minYear: Int?, maxYear: Int?) {
        state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            val result = runCatching { repo.recommendations(minYear, maxYear) }
            state.update {
                it.copy(loading = false, result = result.getOrNull() ?: it.result, error = result.exceptionOrNull()?.message)
            }
        }
    }

    fun refreshMetadata(minYear: Int?, maxYear: Int?) {
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = runCatching { repo.refreshMetadata() }
            result.exceptionOrNull()?.let { e -> state.update { it.copy(loading = false, error = e.message) }; return@launch }
            state.update { it.copy(info = "${result.getOrNull()} jogo(s) atualizados com gêneros e temas.") }
            load(minYear, maxYear)
        }
    }

    fun ignore(game: GameResult) {
        state.update { s ->
            s.copy(result = s.result?.let { r -> r.copy(trending = r.trending - game, recommended = r.recommended - game) })
        }
        viewModelScope.launch { repo.ignore(game.name) }
    }

    fun unignore(game: GameResult, trending: Boolean) {
        state.update { s ->
            s.copy(
                result = s.result?.let { r ->
                    if (trending) r.copy(trending = listOf(game) + r.trending) else r.copy(recommended = listOf(game) + r.recommended)
                },
            )
        }
        viewModelScope.launch { repo.unignore(game.name) }
    }
}

class TournamentViewModel(repo: BacklogRepository) : ViewModel() {

    val candidates: StateFlow<List<Game>?> = repo.games
        .map { list -> list.filter { !it.played } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val selected = MutableStateFlow<Set<Long>>(emptySet())
    val state = MutableStateFlow<TournamentState?>(null)

    fun toggle(id: Long) = selected.update { if (id in it) it - id else it + id }

    fun selectAll(all: Boolean) = selected.update { if (all) candidates.value.orEmpty().map { it.id }.toSet() else emptySet() }

    fun start() {
        val games = candidates.value.orEmpty().filter { it.id in selected.value }
        state.value = Tournament.start(games)
    }

    fun vote(winner: Game) {
        val battle = state.value as? TournamentState.Battle ?: return
        state.value = Tournament.vote(battle, winner)
    }

    fun reset() {
        state.value = null
    }
}

data class ConfigUiState(val saving: Boolean = false, val error: String? = null, val success: Boolean = false)

class ConfigViewModel(private val repo: BacklogRepository) : ViewModel() {

    val credentials: StateFlow<IgdbCredentials?> = repo.credentials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state = MutableStateFlow(ConfigUiState())

    fun save(clientId: String, clientSecret: String) {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            state.value = ConfigUiState(error = "Preencha o Client ID e o Client Secret.")
            return
        }
        state.value = ConfigUiState(saving = true)
        viewModelScope.launch {
            val result = runCatching { repo.saveCredentials(IgdbCredentials(clientId, clientSecret)) }
            state.value = ConfigUiState(error = result.exceptionOrNull()?.message, success = result.isSuccess)
        }
    }
}
