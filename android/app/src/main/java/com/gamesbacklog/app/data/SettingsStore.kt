package com.gamesbacklog.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class IgdbCredentials(val clientId: String = "", val clientSecret: String = "") {
    val isComplete: Boolean get() = clientId.isNotBlank() && clientSecret.isNotBlank()
}

data class RunningTimer(val gameId: Long, val startedAt: Long)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    private val clientIdKey = stringPreferencesKey("igdb_client_id")
    private val clientSecretKey = stringPreferencesKey("igdb_client_secret")

    val credentials: Flow<IgdbCredentials> = context.dataStore.data.map {
        IgdbCredentials(it[clientIdKey].orEmpty(), it[clientSecretKey].orEmpty())
    }

    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<String> = context.dataStore.data.map { it[themeKey] ?: "SYSTEM" }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[themeKey] = mode }
    }

    private val specialKey = stringPreferencesKey("special_theme")

    val specialTheme: Flow<String> = context.dataStore.data.map { it[specialKey].orEmpty() }

    suspend fun setSpecialTheme(id: String) {
        context.dataStore.edit { it[specialKey] = id }
    }

    private val themedCardsKey = androidx.datastore.preferences.core.booleanPreferencesKey("themed_cards")

    val themedCards: Flow<Boolean> = context.dataStore.data.map { it[themedCardsKey] ?: false }

    suspend fun setThemedCards(enabled: Boolean) {
        context.dataStore.edit { it[themedCardsKey] = enabled }
    }

    private val recentKey = stringPreferencesKey("recent_recommendations")

    /** Titles shown in "Para você" recently, newest first, so the next batch avoids repeating them. */
    suspend fun recentRecommendations(): List<String> =
        context.dataStore.data.first()[recentKey].orEmpty().split("\n").filter { it.isNotBlank() }

    suspend fun setRecentRecommendations(titles: List<String>) {
        context.dataStore.edit { it[recentKey] = titles.joinToString("\n") }
    }

    private val duelRatingsKey = stringPreferencesKey("duel_ratings")

    /** "Duelo de notas" Elo ratings, as [com.gamesbacklog.core.ScoreDuel.serialize] writes them. */
    val duelRatings: Flow<String> = context.dataStore.data.map { it[duelRatingsKey].orEmpty() }

    suspend fun setDuelRatings(raw: String) {
        context.dataStore.edit { it[duelRatingsKey] = raw }
    }

    private val duelOriginalsKey = stringPreferencesKey("duel_originals")

    /** Scores games had before a "Duelo de notas" suggestion was accepted, to undo it. */
    val duelOriginals: Flow<String> = context.dataStore.data.map { it[duelOriginalsKey].orEmpty() }

    suspend fun setDuelOriginals(raw: String) {
        context.dataStore.edit { it[duelOriginalsKey] = raw }
    }

    private val playingOrderKey = stringPreferencesKey("playing_order")

    /** Order the user chose for the "Jogando agora" cards (game ids, first = top). */
    val playingOrder: Flow<List<Long>> = context.dataStore.data.map { prefs ->
        prefs[playingOrderKey].orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }
    }

    suspend fun setPlayingOrder(ids: List<Long>) {
        context.dataStore.edit { it[playingOrderKey] = ids.joinToString(",") }
    }

    private val profileNameKey = stringPreferencesKey("profile_name")

    /** Name sent along with shared links, so the friend knows who it came from. */
    val profileName: Flow<String> = context.dataStore.data.map { it[profileNameKey].orEmpty() }

    suspend fun setProfileName(name: String) {
        context.dataStore.edit { it[profileNameKey] = name.trim().take(40) }
    }

    private val picksKey = stringPreferencesKey("friend_picks")

    /** Games friends recommended, newest first (JSON list of FriendPick). */
    val friendPicks: Flow<List<com.gamesbacklog.core.FriendPick>> =
        context.dataStore.data.map { com.gamesbacklog.core.FriendPick.decodeList(it[picksKey]) }

    suspend fun updateFriendPicks(change: (List<com.gamesbacklog.core.FriendPick>) -> List<com.gamesbacklog.core.FriendPick>) {
        context.dataStore.edit {
            it[picksKey] = com.gamesbacklog.core.FriendPick.encodeList(change(com.gamesbacklog.core.FriendPick.decodeList(it[picksKey])))
        }
    }

    private val hltbPassKey = androidx.datastore.preferences.core.booleanPreferencesKey("hltb_pass_done")

    /** True once every game without a time to beat was also looked up on HowLongToBeat. */
    suspend fun hltbPassDone(): Boolean = context.dataStore.data.first()[hltbPassKey] ?: false

    suspend fun setHltbPassDone() {
        context.dataStore.edit { it[hltbPassKey] = true }
    }

    private val igdbRematchKey = androidx.datastore.preferences.core.booleanPreferencesKey("igdb_rematch_done")

    /** True once games marked "not on IGDB" by the first (broken) lookup were searched again. */
    suspend fun igdbRematchDone(): Boolean = context.dataStore.data.first()[igdbRematchKey] ?: false

    suspend fun setIgdbRematchDone() {
        context.dataStore.edit { it[igdbRematchKey] = true }
    }

    private val timerGameKey = androidx.datastore.preferences.core.longPreferencesKey("timer_game_id")
    private val timerStartKey = androidx.datastore.preferences.core.longPreferencesKey("timer_started_at")

    /** Running stopwatch ("Começar a jogar agora"), or null. Kept here so it survives the app being closed. */
    val timer: Flow<RunningTimer?> = context.dataStore.data.map { prefs ->
        val game = prefs[timerGameKey]
        val start = prefs[timerStartKey]
        if (game != null && start != null) RunningTimer(game, start) else null
    }

    suspend fun setTimer(timer: RunningTimer?) {
        context.dataStore.edit {
            if (timer == null) {
                it.remove(timerGameKey)
                it.remove(timerStartKey)
            } else {
                it[timerGameKey] = timer.gameId
                it[timerStartKey] = timer.startedAt
            }
        }
    }

    private val tutorialSeenKey = stringPreferencesKey("tutorial_seen")
    private val tutorialOffKey = androidx.datastore.preferences.core.booleanPreferencesKey("tutorial_off")

    /** Screens whose tutorial tips were already shown. */
    val tutorialSeen: Flow<Set<String>> = context.dataStore.data.map {
        it[tutorialSeenKey].orEmpty().split(",").filter { s -> s.isNotBlank() }.toSet()
    }

    /** True once the user chose "Pular tutorial": no tips show up on their own anymore. */
    val tutorialOff: Flow<Boolean> = context.dataStore.data.map { it[tutorialOffKey] ?: false }

    suspend fun markTutorialSeen(screen: String) {
        context.dataStore.edit {
            val seen = it[tutorialSeenKey].orEmpty().split(",").filter { s -> s.isNotBlank() }.toSet()
            it[tutorialSeenKey] = (seen + screen).joinToString(",")
        }
    }

    suspend fun setTutorialOff(off: Boolean) {
        context.dataStore.edit { it[tutorialOffKey] = off }
    }

    suspend fun resetTutorial() {
        context.dataStore.edit {
            it.remove(tutorialSeenKey)
            it[tutorialOffKey] = false
        }
    }

    suspend fun current(): IgdbCredentials = credentials.first()

    suspend fun save(credentials: IgdbCredentials) {
        context.dataStore.edit {
            it[clientIdKey] = credentials.clientId
            it[clientSecretKey] = credentials.clientSecret
        }
    }
}
