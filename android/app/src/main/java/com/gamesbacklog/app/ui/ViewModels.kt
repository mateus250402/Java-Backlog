package com.gamesbacklog.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.app.data.IgdbCredentials
import com.gamesbacklog.core.BacklogFilter
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.GameCollection
import com.gamesbacklog.core.GameFilter
import com.gamesbacklog.core.GameResult
import com.gamesbacklog.core.Mood
import com.gamesbacklog.core.RecommendationResult
import com.gamesbacklog.core.Tournament
import com.gamesbacklog.core.TournamentState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BacklogViewModel(private val repo: BacklogRepository) : ViewModel() {

    val filter = MutableStateFlow(BacklogFilter())

    val allGames: StateFlow<List<Game>?> = repo.games
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val collections: StateFlow<List<GameCollection>> = repo.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val games: StateFlow<List<Game>?> = combine(repo.games, filter, repo.collections) { games, f, c -> GameFilter.apply(games, f, c) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun updateFilter(transform: (BacklogFilter) -> BacklogFilter) = filter.update(transform)

    fun createCollection(name: String) = viewModelScope.launch {
        val id = repo.createCollection(name)
        filter.update { it.copy(collection = id) }
    }

    fun renameCollection(id: Long, name: String) = viewModelScope.launch { repo.renameCollection(id, name) }

    fun deleteCollection(id: Long) = viewModelScope.launch {
        filter.update { if (it.collection == id) it.copy(collection = null) else it }
        repo.deleteCollection(id)
    }

    fun setCollectionGames(id: Long, gameIds: Set<Long>) = viewModelScope.launch { repo.setCollectionGames(id, gameIds) }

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

    val owned: StateFlow<List<Game>> = repo.games
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var searchJob: kotlinx.coroutines.Job? = null

    fun onQueryChange(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            state.value = SearchUiState()
            return
        }
        state.update { it.copy(query = query) }
        if (query.trim().length >= 3) {
            searchJob = viewModelScope.launch {
                kotlinx.coroutines.delay(450)
                runSearch(query)
            }
        }
    }

    fun search(query: String = state.value.query) {
        if (query.isBlank()) return
        searchJob?.cancel()
        state.update { it.copy(query = query) }
        searchJob = viewModelScope.launch { runSearch(query) }
    }

    private suspend fun runSearch(query: String) {
        state.update { it.copy(loading = true, error = null) }
        val result = runCatching { repo.search(query) }
        if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) return
        if (state.value.query != query) {
            state.update { it.copy(loading = false) }
            return
        }
        state.update {
            it.copy(
                loading = false,
                results = result.getOrNull() ?: it.results,
                error = result.exceptionOrNull()?.message,
            )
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

    fun refresh(minYear: Int?, maxYear: Int?) {
        state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            runCatching { repo.refreshMetadata() }
            load(minYear, maxYear)
        }
    }

    private var beforeIgnore: RecommendationResult? = null

    fun ignore(game: GameResult) {
        beforeIgnore = state.value.result
        state.update { s -> s.copy(result = s.result?.without(game)) }
        viewModelScope.launch { repo.ignore(game.name) }
    }

    fun add(game: Game, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { repo.add(game) }
        state.update { s -> s.copy(result = s.result?.withoutTitle(game.title)) }
        onDone()
    }

    fun unignore(game: GameResult) {
        beforeIgnore?.let { previous -> state.update { it.copy(result = previous) } }
        beforeIgnore = null
        viewModelScope.launch { repo.unignore(game.name) }
    }
}

class TournamentViewModel(repo: BacklogRepository) : ViewModel() {

    val queue: StateFlow<List<Game>?> = repo.games
        .map { list -> list.filter { it.inQueue && !it.playing } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val mood = MutableStateFlow<Mood?>(null)

    val candidates: StateFlow<List<Game>?> = combine(queue, mood) { games, m -> games?.let { Mood.filter(it, m) { g -> g.timeToBeat } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val selected = MutableStateFlow<Set<Long>>(emptySet())
    val state = MutableStateFlow<TournamentState?>(null)

    fun toggle(id: Long) = selected.update { if (id in it) it - id else it + id }

    fun selectMood(m: Mood?) {
        mood.value = m
        val visible = Mood.filter(queue.value.orEmpty(), m) { it.timeToBeat }.map { it.id }.toSet()
        selected.update { it intersect visible }
    }

    fun selectAll(all: Boolean) = selected.update { if (all) candidates.value.orEmpty().map { it.id }.toSet() else emptySet() }

    fun start() {
        val games = candidates.value.orEmpty().filter { it.id in selected.value }
        state.value = Tournament.start(games)
    }

    fun drawPool(): List<Game> {
        val all = candidates.value.orEmpty()
        return all.filter { it.id in selected.value }.ifEmpty { all }
    }

    fun draw() {
        state.value = Tournament.draw(drawPool())?.copy(drawId = System.nanoTime())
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
            if (result.isSuccess) runCatching { repo.backfillIgdb() }
        }
    }
}

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data object Loading : ImportUiState
    data class ChooseUser(val users: List<com.gamesbacklog.core.LegacyUser>) : ImportUiState
    data class Done(val added: Int, val duplicates: Int) : ImportUiState
    data class Error(val message: String) : ImportUiState
}

class ImportViewModel(
    private val repo: BacklogRepository,
    private val context: android.content.Context,
) : ViewModel() {

    val state = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    private var source: com.gamesbacklog.app.data.LegacyBacklog? = null

    fun open(uri: android.net.Uri) {
        state.value = ImportUiState.Loading
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            source?.close()
            val result = runCatching {
                val backlog = com.gamesbacklog.app.data.LegacyBacklog.open(context, uri)
                source = backlog
                backlog.users()
            }
            state.value = result.fold(
                onSuccess = { users ->
                    if (users.size == 1) {
                        importUser(users.single().id)
                        state.value
                    } else ImportUiState.ChooseUser(users)
                },
                onFailure = { ImportUiState.Error(it.message ?: "Não foi possível ler o arquivo.") },
            )
        }
    }

    fun choose(userId: Long) {
        state.value = ImportUiState.Loading
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { importUser(userId) }
    }

    private suspend fun importUser(userId: Long) {
        val backlog = source ?: return
        state.value = runCatching {
            val plan = repo.import(backlog.games(userId), backlog.ignoredTitles(userId))
            ImportUiState.Done(plan.toAdd.size, plan.duplicates)
        }.getOrElse { ImportUiState.Error(it.message ?: "Falha ao importar.") }
        backlog.close()
        source = null
    }

    fun reset() {
        state.value = ImportUiState.Idle
    }

    override fun onCleared() {
        source?.close()
    }
}

class GameDetailViewModel(private val repo: BacklogRepository, id: Long) : ViewModel() {

    val game: StateFlow<Game?> = repo.game(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val info = MutableStateFlow<GameResult?>(null)

    val collections: StateFlow<List<GameCollection>> = repo.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setInCollection(collectionId: Long, gameId: Long, inside: Boolean) =
        viewModelScope.launch { repo.setInCollection(collectionId, gameId, inside) }

    fun createCollection(name: String, gameId: Long) = viewModelScope.launch { repo.createCollection(name, setOf(gameId)) }

    init {
        viewModelScope.launch {
            val game = repo.game(id).first() ?: return@launch
            info.value = runCatching { repo.info(game) }.getOrNull()
        }
    }

    fun save(game: Game, onDone: () -> Unit) = viewModelScope.launch {
        repo.update(game)
        onDone()
    }
}

sealed interface SharedState {
    data object Loading : SharedState
    /** Already in this backlog: the screen jumps to its details. */
    data class Owned(val id: Long) : SharedState
    data class NotOwned(val info: GameResult?, val error: String?) : SharedState
}

class SharedGameViewModel(private val repo: BacklogRepository, private val shared: com.gamesbacklog.core.SharedGame) : ViewModel() {
    val state = MutableStateFlow<SharedState>(SharedState.Loading)

    init { load() }

    fun load() = viewModelScope.launch {
        state.value = SharedState.Loading
        repo.findByTitle(shared.name)?.let { state.value = SharedState.Owned(it.id); return@launch }
        val result = runCatching { repo.sharedInfo(shared) }
        val info = result.getOrNull()
        // The friend's IGDB name may differ a bit from the one in the link (accents, subtitles).
        repo.findByTitle(info?.name)?.let { state.value = SharedState.Owned(it.id); return@launch }
        state.value = SharedState.NotOwned(info, result.exceptionOrNull()?.message)
    }

    fun add(game: Game, onDone: (Long) -> Unit) = viewModelScope.launch {
        onDone(repo.add(game))
    }
}

sealed interface FileOpState {
    data object Idle : FileOpState
    data object Working : FileOpState
    data class Done(val message: String) : FileOpState
    data class Error(val message: String) : FileOpState
}

class BackupViewModel(
    private val repo: BacklogRepository,
    private val context: android.content.Context,
) : ViewModel() {

    val state = MutableStateFlow<FileOpState>(FileOpState.Idle)

    fun export(uri: android.net.Uri) = launchOp {
        val text = repo.exportBackup()
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
            ?: error("Não foi possível criar o arquivo.")
        val backup = com.gamesbacklog.core.Backup.decode(text)
        "Backup salvo com ${backup.games.size} jogo(s)" +
            if (backup.collections.isNotEmpty()) " e ${backup.collections.size} coleção(ões)." else "."
    }

    fun restore(uri: android.net.Uri) = launchOp {
        val plan = repo.restoreBackup(readText(context, uri))
        "${plan.toAdd.size} jogo(s) restaurado(s)" + if (plan.duplicates > 0) ", ${plan.duplicates} já estavam no app." else "."
    }

    private fun launchOp(block: suspend () -> String) {
        state.value = FileOpState.Working
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            state.value = runCatching { block() }.fold(
                onSuccess = { FileOpState.Done(it) },
                onFailure = { FileOpState.Error(it.message ?: "Falha ao processar o arquivo.") },
            )
        }
    }
}

fun readText(context: android.content.Context, uri: android.net.Uri): String =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        ?: error("Não foi possível abrir o arquivo.")

sealed interface CompareUiState {
    data object Idle : CompareUiState
    data object Loading : CompareUiState
    data class Ready(val comparison: com.gamesbacklog.core.Comparison) : CompareUiState
    data class Error(val message: String) : CompareUiState
}

class CompareViewModel(
    private val repo: BacklogRepository,
    private val context: android.content.Context,
) : ViewModel() {

    val state = MutableStateFlow<CompareUiState>(CompareUiState.Idle)
    val added = MutableStateFlow<Set<String>>(emptySet())

    fun open(uri: android.net.Uri) {
        state.value = CompareUiState.Loading
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            state.value = runCatching { repo.compareWith(readText(context, uri)) }.fold(
                onSuccess = { CompareUiState.Ready(it) },
                onFailure = { CompareUiState.Error(it.message ?: "Não foi possível ler o arquivo.") },
            )
        }
    }

    fun add(game: Game) {
        added.update { it + game.title }
        viewModelScope.launch {
            repo.add(
                Game(title = game.title, coverUrl = game.coverUrl, platform = game.platform, genres = game.genres, themes = game.themes),
            )
        }
    }

    fun reset() {
        state.value = CompareUiState.Idle
        added.value = emptySet()
    }
}

class StatsViewModel(repo: BacklogRepository) : ViewModel() {
    val stats: StateFlow<com.gamesbacklog.core.BacklogStats?> = repo.games
        .map { com.gamesbacklog.core.Stats.compute(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
