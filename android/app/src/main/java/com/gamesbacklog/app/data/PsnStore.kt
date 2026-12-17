package com.gamesbacklog.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gamesbacklog.core.Psn
import com.gamesbacklog.core.PsnTitle
import com.gamesbacklog.core.PsnTokens
import com.gamesbacklog.core.TrophyDef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.psnData by preferencesDataStore(name = "psn")

/** Who played a trophy set: the account whose earned view gives its rarity. */
data class PsnHit(val title: PsnTitle, val accountId: String)

/**
 * PSN sign-in (tokens kept on the phone only) and an index of the trophy sets the user and their
 * friends have played, so a game's PlayStation list can be found by name, even for games the user
 * plays offline.
 */
class PsnStore(private val context: Context) {
    private val refreshKey = stringPreferencesKey("refresh")
    private val refreshExpKey = longPreferencesKey("refresh_exp")
    private val accessKey = stringPreferencesKey("access")
    private val accessExpKey = longPreferencesKey("access_exp")
    private val indexedAtKey = longPreferencesKey("indexed_at")
    private val infoKey = stringPreferencesKey("index_info")
    private val steamKey = stringPreferencesKey("steam_profile")
    private val steamApiKey = stringPreferencesKey("steam_api_key")
    /** Extra public profiles ("onlineId=accountId") whose games also feed the index. */
    private val extraKey = androidx.datastore.preferences.core.stringSetPreferencesKey("extra_profiles")
    private val lock = Mutex()
    private val indexFile get() = File(context.filesDir, "psn_titles.json")

    val signedIn: Flow<Boolean> = context.psnData.data.map { prefs ->
        !prefs[refreshKey].isNullOrBlank() && (prefs[refreshExpKey] ?: 0L) > System.currentTimeMillis()
    }

    /** How many trophy sets the index knows, and when it was built (0 = never). */
    val indexedAt: Flow<Long> = context.psnData.data.map { it[indexedAtKey] ?: 0L }

    /** What the last index read found (own games, friends, problems), shown in Ajustes. */
    val indexInfo: Flow<String?> = context.psnData.data.map { it[infoKey] }

    /** The user's public Steam profile page (base URL), to read unlocked achievements. */
    val steamProfile: Flow<String?> = context.psnData.data.map { it[steamKey] }

    suspend fun setSteamProfile(base: String?) {
        context.psnData.edit { if (base == null) it.remove(steamKey) else it[steamKey] = base }
    }

    /** One-time jobs already done. */
    suspend fun flag(name: String): Boolean = context.psnData.data.first()[androidx.datastore.preferences.core.booleanPreferencesKey("flag_$name")] == true

    suspend fun setFlag(name: String) {
        context.psnData.edit { it[androidx.datastore.preferences.core.booleanPreferencesKey("flag_$name")] = true }
    }

    /** Optional Steam Web API key: lets the import read the whole Steam library, not just recent games. */
    val steamApiKeyFlow: Flow<String?> = context.psnData.data.map { it[steamApiKey] }

    suspend fun setSteamApiKey(key: String?) {
        context.psnData.edit { if (key.isNullOrBlank()) it.remove(steamApiKey) else it[steamApiKey] = key.trim() }
    }

    /** Every trophy set of the signed-in account, read now; empty when signed out. */
    suspend fun ownTitles(): List<com.gamesbacklog.core.PsnTitle> = withContext(Dispatchers.IO) {
        val access = access() ?: return@withContext emptyList()
        Psn.titles(access)
    }

    /** Trophies the signed-in user earned in [hit]'s set (name lowercase → epoch millis). */
    suspend fun earned(hit: PsnHit): Map<String, Long> = withContext(Dispatchers.IO) {
        val access = access() ?: return@withContext emptyMap()
        Psn.earned(access, hit.title)
    }

    /** PSN IDs of the extra profiles the index also reads. */
    val extraProfiles: Flow<List<String>> = context.psnData.data.map { p -> p[extraKey].orEmpty().map { it.substringBefore('=') }.sorted() }

    /** Adds a public profile (e.g. a big trophy hunter) so games no friend played can be found. Returns the index size. */
    suspend fun addProfile(onlineId: String): Int = withContext(Dispatchers.IO) {
        val access = access() ?: throw com.gamesbacklog.core.PsnException("Entre na PSN primeiro.")
        val accountId = Psn.accountIdOf(access, onlineId)
        // Fails here, before saving, when the profile hides its trophies.
        runCatching { Psn.titles(access, accountId) }.getOrElse {
            throw com.gamesbacklog.core.PsnException("Os troféus de \"${onlineId.trim()}\" não são públicos.")
        }
        context.psnData.edit { it[extraKey] = it[extraKey].orEmpty() + "${onlineId.trim()}=$accountId" }
        rebuildIndex()
    }

    suspend fun removeProfile(onlineId: String) = withContext(Dispatchers.IO) {
        context.psnData.edit { p -> p[extraKey] = p[extraKey].orEmpty().filterNot { it.substringBefore('=') == onlineId }.toSet() }
        runCatching { rebuildIndex() }
    }

    /** Signs in with the NPSSO token copied from Sony's page after logging in on the browser. */
    suspend fun signInNpsso(npsso: String) = withContext(Dispatchers.IO) {
        save(Psn.exchangeCode(Psn.codeFromNpsso(npsso)))
        runCatching { rebuildIndex() }
    }

    suspend fun signIn(code: String) = withContext(Dispatchers.IO) {
        save(Psn.exchangeCode(code))
        runCatching { rebuildIndex() }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        context.psnData.edit { p ->
            val extras = p[extraKey]
            val steam = p[steamKey]
            val steamApi = p[steamApiKey]
            p.clear()
            steamApi?.let { p[steamApiKey] = it }
            extras?.let { p[extraKey] = it }
            steam?.let { p[steamKey] = it }
        }
        indexFile.delete()
    }

    private suspend fun save(t: PsnTokens) {
        context.psnData.edit {
            it[accessKey] = t.access
            it[accessExpKey] = t.accessExpiresAt
            it[refreshKey] = t.refresh
            it[refreshExpKey] = t.refreshExpiresAt
        }
    }

    /** A valid access token, renewed with the refresh token when needed; null when signed out. */
    private suspend fun access(): String? = lock.withLock {
        val prefs = context.psnData.data.first()
        val now = System.currentTimeMillis()
        prefs[accessKey]?.takeIf { (prefs[accessExpKey] ?: 0L) > now }?.let { return@withLock it }
        val refresh = prefs[refreshKey]?.takeIf { (prefs[refreshExpKey] ?: 0L) > now } ?: return@withLock null
        val t = Psn.refresh(refresh)
        save(t)
        t.access
    }

    /** Own trophy titles plus every friend whose trophies are visible. Returns how many sets it knows. */
    suspend fun rebuildIndex(): Int = withContext(Dispatchers.IO) {
        val access = access() ?: return@withContext 0
        val hits = LinkedHashMap<String, PsnHit>()
        val problems = ArrayList<String>()
        // Each source on its own: a failing friends list must not hide the user's own games.
        val own = runCatching { Psn.titles(access) }.onFailure { problems += "seus jogos: ${it.message}" }.getOrDefault(emptyList())
        own.forEach { hits.putIfAbsent(it.npCommunicationId, PsnHit(it, "me")) }
        val friends = runCatching { Psn.friends(access) }.onFailure { problems += "amigos: ${it.message}" }.getOrDefault(emptyList())
        val extras = context.psnData.data.first()[extraKey].orEmpty().map { it.substringAfter('=') }
        var readable = 0
        (friends + extras).distinct().forEach { other ->
            runCatching { Psn.titles(access, other) }.getOrNull()?.let { list ->
                readable++
                list.forEach { hits.putIfAbsent(it.npCommunicationId, PsnHit(it, other)) }
            }
        }
        if (hits.isEmpty() && problems.isNotEmpty()) {
            context.psnData.edit { it[infoKey] = "Falhou ao ler a PSN (${problems.joinToString("; ")})." }
            throw com.gamesbacklog.core.PsnException("Falhou ao ler a PSN: ${problems.first()}")
        }
        writeIndex(hits.values)
        val info = "${own.size} jogos seus, ${friends.size} amigos ($readable com troféus visíveis), ${hits.size} listas no total." +
            if (problems.isEmpty()) "" else " Problemas: ${problems.joinToString("; ")}."
        context.psnData.edit {
            it[indexedAtKey] = System.currentTimeMillis()
            it[infoKey] = info
        }
        hits.size
    }

    /** The game's trophy set by name; rebuilds a day-old index first, and once more on a miss. */
    suspend fun find(gameTitle: String): PsnHit? = withContext(Dispatchers.IO) {
        if (access() == null) return@withContext null
        val age = System.currentTimeMillis() - (context.psnData.data.first()[indexedAtKey] ?: 0L)
        var index = if (age > 86_400_000) null else readIndex()
        if (index == null) { runCatching { rebuildIndex() }; index = readIndex() }
        // The version the user played (own titles) wins over a friend's PS5 or remaster.
        fun pick(list: List<PsnHit>) = list.filter { it.accountId == "me" }.let { own ->
            Psn.bestTitle(own.map { it.title }, gameTitle)?.let { t -> own.first { it.title == t } }
        } ?: Psn.bestTitle(list.map { it.title }, gameTitle)?.let { t -> list.first { it.title == t } }
        pick(index.orEmpty()) ?: if (age > 3_600_000) {
            runCatching { rebuildIndex() }
            pick(readIndex().orEmpty())
        } else null
    }

    /** Index entries matching [query], for the manual "Escolher" search. */
    suspend fun search(query: String): List<PsnHit> = withContext(Dispatchers.IO) {
        val access = access() ?: return@withContext emptyList()
        val index = readIndex() ?: run { runCatching { rebuildIndex() }; readIndex() }.orEmpty()
        // The user's own games are read fresh, so a game just synced shows up without waiting for the index.
        val own = runCatching { Psn.titles(access) }.getOrNull()?.map { PsnHit(it, "me") }
            ?: index.filter { it.accountId == "me" }
        val ownIds = own.map { it.title.npCommunicationId }.toSet()
        val all = own + index.filter { it.title.npCommunicationId !in ownIds }
        Psn.searchTitles(all.map { it.title }, query, limit = 30)
            .map { t -> all.first { it.title == t } }
            .sortedBy { if (it.accountId == "me") 0 else 1 }
    }

    suspend fun trophies(hit: PsnHit): List<TrophyDef> = withContext(Dispatchers.IO) {
        val access = access() ?: throw com.gamesbacklog.core.PsnException("Entre na PSN em Ajustes para baixar esta lista.")
        Psn.trophies(access, hit.title, hit.accountId)
    }

    private fun writeIndex(hits: Collection<PsnHit>) {
        val arr = JSONArray()
        hits.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.title.npCommunicationId).put("svc", h.title.service).put("name", h.title.name)
                    .put("platform", h.title.platform).put("icon", h.title.iconUrl ?: "").put("total", h.title.total)
                    .put("account", h.accountId),
            )
        }
        indexFile.writeText(arr.toString())
    }

    private fun readIndex(): List<PsnHit>? = runCatching {
        val arr = JSONArray(indexFile.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PsnHit(
                PsnTitle(o.getString("id"), o.getString("svc"), o.getString("name"), o.getString("platform"), o.optString("icon").ifBlank { null }, o.optInt("total")),
                o.getString("account"),
            )
        }
    }.getOrNull()

    companion object {
        /** Saved in [TrophyListEntity.url] for a PSN list. */
        fun url(hit: PsnHit) = "psn:${hit.title.npCommunicationId}:${hit.title.service}:${hit.accountId}"

        fun fromUrl(url: String): PsnHit? {
            val p = url.removePrefix("psn:").split(':')
            if (!url.startsWith("psn:") || p.size < 3) return null
            return PsnHit(PsnTitle(p[0], p[1], "", "", null, 0), p[2])
        }
    }
}
