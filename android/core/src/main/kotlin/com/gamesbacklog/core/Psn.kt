package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** PSN sign-in result. [refreshExpiresAt] in epoch millis. */
data class PsnTokens(val access: String, val accessExpiresAt: Long, val refresh: String, val refreshExpiresAt: Long)

/** A trophy set some account has played: the only way PSN tells a game's npCommunicationId. */
data class PsnTitle(
    val npCommunicationId: String,
    val service: String,
    val name: String,
    val platform: String,
    val iconUrl: String?,
    val total: Int,
    /** Whether the account read has this set's platinum (own titles only). */
    val earnedPlatinum: Boolean = false,
    /** Trophies the account read has earned in this set (own titles only). */
    val earnedCount: Int = 0,
    /** Completion 0–100 of the account read. */
    val progress: Int = 0,
    /** Last trophy activity of the account read, epoch millis. */
    val lastPlayedAt: Long? = null,
)

class PsnException(message: String, val status: Int? = null) : Exception(message)

/**
 * The PlayStation app's own API (unofficial). Sign-in is the official Sony page in a WebView; the
 * redirect carries a code that becomes tokens here. Trophy lists of any game can be read with any
 * account, but PSN only says which list belongs to a game through someone who played it, so titles
 * are looked up in the user's own trophy titles and in their friends'.
 */
object Psn {
    private const val AUTH = "https://ca.account.sony.com/api/authz/v3/oauth"
    private const val CLIENT_ID = "09515159-7237-4370-9b40-3806e67c0891"
    private const val BASIC = "Basic MDk1MTUxNTktNzIzNy00MzcwLTliNDAtMzgwNmU2N2MwODkxOnVjUGprYTV0bnRCMktxc1A="
    const val REDIRECT = "com.scee.psxandroid.scecompcall://redirect"
    private const val SCOPE = "psn:mobile.v2.core psn:clientapp"
    private const val TROPHY = "https://m.np.playstation.com/api/trophy/v1"
    private const val USERS = "https://m.np.playstation.com/api/userProfile/v1/internal/users"

    private val json = Json { ignoreUnknownKeys = true }

    /** Sony's sign-in page; after login it redirects to [REDIRECT]?code=… */
    val loginUrl: String =
        "$AUTH/authorize?access_type=offline&client_id=$CLIENT_ID&redirect_uri=${enc(REDIRECT)}" +
            "&response_type=code&scope=${enc(SCOPE)}"

    /** Page that shows the NPSSO token once signed in at playstation.com in a normal browser. */
    const val NPSSO_URL = "https://ca.account.sony.com/api/v1/ssocookie"
    const val SIGNIN_URL = "https://www.playstation.com/"

    /** Accepts the raw 64-char token or the whole {"npsso":"…"} the page shows. */
    fun npssoFrom(text: String): String? {
        val t = text.trim()
        Regex("\"npsso\"\\s*:\\s*\"([A-Za-z0-9]+)\"").find(t)?.let { return it.groupValues[1] }
        return Regex("\\b[A-Za-z0-9]{64}\\b").find(t)?.value
    }

    /** NPSSO → authorization code: Sony's authorize answers with a redirect that carries it. */
    fun codeFromNpsso(npsso: String): String {
        val c = (java.net.URI(loginUrl).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            setRequestProperty("Cookie", "npsso=$npsso")
            connectTimeout = 20_000
            readTimeout = 20_000
        }
        try {
            val location = c.getHeaderField("Location") ?: throw PsnException("A Sony não respondeu ao código (${c.responseCode}).")
            return codeFrom(location)
                ?: throw PsnException("Código inválido ou expirado. Entre de novo no site e copie um código novo.")
        } finally {
            c.disconnect()
        }
    }

    fun codeFrom(redirectUrl: String): String? =
        Regex("[?&]code=([^&#]+)").find(redirectUrl)?.groupValues?.get(1)

    fun exchangeCode(code: String, now: Long = System.currentTimeMillis()): PsnTokens =
        tokens(form("code" to code, "redirect_uri" to REDIRECT, "grant_type" to "authorization_code", "token_format" to "jwt"), now)

    fun refresh(refreshToken: String, now: Long = System.currentTimeMillis()): PsnTokens =
        tokens(form("refresh_token" to refreshToken, "grant_type" to "refresh_token", "token_format" to "jwt", "scope" to SCOPE), now)

    private fun tokens(body: String, now: Long): PsnTokens {
        val o = json.parseToJsonElement(request("$AUTH/token", null, body)).jsonObject
        val access = o.str("access_token") ?: throw PsnException("A PSN não aceitou o login.")
        return PsnTokens(
            access = access,
            accessExpiresAt = now + ((o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600) - 120) * 1000,
            refresh = o.str("refresh_token") ?: throw PsnException("A PSN não devolveu o token de renovação."),
            refreshExpiresAt = now + (o["refresh_token_expires_in"]?.jsonPrimitive?.longOrNull ?: 5_184_000) * 1000,
        )
    }

    /** Account ids of the user's friends. */
    fun friends(access: String): List<String> {
        val o = json.parseToJsonElement(request("$USERS/me/friends?limit=1000", access)).jsonObject
        return o["friends"]?.jsonArray?.mapNotNull { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
    }

    /** Account id of a public PSN ID (online id), to read that player's trophy titles. */
    fun accountIdOf(access: String, onlineId: String): String {
        val id = onlineId.trim()
        if (!Regex("[A-Za-z0-9_-]{3,16}").matches(id)) throw PsnException("ID da PSN inválido: \"$id\".")
        val o = runCatching {
            json.parseToJsonElement(
                request("https://us-prof.np.community.playstation.net/userProfile/v1/users/$id/profile2?fields=accountId,onlineId", access),
            ).jsonObject
        }.getOrElse { throw PsnException("Não achei o jogador \"$id\" na PSN.") }
        return o["profile"]?.jsonObject?.str("accountId") ?: throw PsnException("Não achei o jogador \"$id\" na PSN.")
    }

    /** Every trophy set an account has (paged by 800). A private profile throws. */
    fun titles(access: String, accountId: String = "me"): List<PsnTitle> {
        val out = ArrayList<PsnTitle>()
        var offset = 0
        while (true) {
            val page = json.parseToJsonElement(request("$TROPHY/users/$accountId/trophyTitles?limit=800&offset=$offset", access)).jsonObject
            out += parseTitles(page)
            val next = page["nextOffset"]?.jsonPrimitive?.intOrNull ?: break
            if (next <= offset) break
            offset = next
        }
        return out
    }

    fun parseTitles(page: JsonObject): List<PsnTitle> =
        page["trophyTitles"]?.jsonArray.orEmpty().mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            val defined = t["definedTrophies"] as? JsonObject
            PsnTitle(
                npCommunicationId = t.str("npCommunicationId") ?: return@mapNotNull null,
                service = t.str("npServiceName") ?: "trophy2",
                name = t.str("trophyTitleName") ?: return@mapNotNull null,
                platform = t.str("trophyTitlePlatform").orEmpty(),
                iconUrl = t.str("trophyTitleIconUrl"),
                total = defined?.values?.sumOf { runCatching { it.jsonPrimitive.intOrNull ?: 0 }.getOrDefault(0) } ?: 0,
                earnedPlatinum = ((t["earnedTrophies"] as? JsonObject)?.get("platinum")?.jsonPrimitive?.intOrNull ?: 0) > 0,
                earnedCount = (t["earnedTrophies"] as? JsonObject)?.values?.sumOf { runCatching { it.jsonPrimitive.intOrNull ?: 0 }.getOrDefault(0) } ?: 0,
                progress = t["progress"]?.jsonPrimitive?.intOrNull ?: 0,
                lastPlayedAt = t.str("lastUpdatedDateTime")?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() },
            )
        }

    /**
     * The list of a trophy set, in Portuguese when PSN has it. Rarity comes from [rarityFrom]'s
     * earned view of the same set (any account that played it), when given.
     */
    fun trophies(access: String, title: PsnTitle, rarityFrom: String? = null): List<TrophyDef> {
        val q = "npServiceName=${title.service}"
        val defs = json.parseToJsonElement(request("$TROPHY/npCommunicationIds/${title.npCommunicationId}/trophyGroups/all/trophies?$q", access)).jsonObject
        val rates = rarityFrom?.let { acc ->
            runCatching {
                val o = json.parseToJsonElement(
                    request("$TROPHY/users/$acc/npCommunicationIds/${title.npCommunicationId}/trophyGroups/all/trophies?$q", access),
                ).jsonObject
                o["trophies"]?.jsonArray.orEmpty().mapNotNull { el ->
                    val t = el as? JsonObject ?: return@mapNotNull null
                    val id = t["trophyId"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                    val rate = t.str("trophyEarnedRate")?.replace(',', '.')?.toDoubleOrNull() ?: return@mapNotNull null
                    id to rate
                }.toMap()
            }.getOrNull()
        }.orEmpty()
        return parseTrophies(defs, rates)
    }

    /**
     * Trophies the signed-in user earned in a set: name (lowercase) to earned time in epoch millis.
     * Empty when the user never played that set.
     */
    fun earned(access: String, title: PsnTitle): Map<String, Long> {
        val q = "npServiceName=${title.service}"
        val mine = try {
            json.parseToJsonElement(request("$TROPHY/users/me/npCommunicationIds/${title.npCommunicationId}/trophyGroups/all/trophies?$q", access)).jsonObject
        } catch (e: PsnException) {
            if (e.status == 404) return emptyMap() else throw e
        }
        val defs = json.parseToJsonElement(request("$TROPHY/npCommunicationIds/${title.npCommunicationId}/trophyGroups/all/trophies?$q", access)).jsonObject
        return parseEarned(defs, mine)
    }

    fun parseEarned(defs: JsonObject, mine: JsonObject): Map<String, Long> {
        val names = defs["trophies"]?.jsonArray.orEmpty().mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            val id = t["trophyId"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            t.str("trophyName")?.let { id to it }
        }.toMap()
        return mine["trophies"]?.jsonArray.orEmpty().mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            if (t["earned"]?.jsonPrimitive?.booleanOrNull != true) return@mapNotNull null
            val name = names[t["trophyId"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null] ?: return@mapNotNull null
            val time = t.str("earnedDateTime")?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
                ?: System.currentTimeMillis()
            name.lowercase() to time
        }.toMap()
    }

    fun parseTrophies(defs: JsonObject, rates: Map<Int, Double> = emptyMap()): List<TrophyDef> =
        defs["trophies"]?.jsonArray.orEmpty().mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            val id = t["trophyId"]?.jsonPrimitive?.intOrNull
            TrophyDef(
                name = t.str("trophyName") ?: return@mapNotNull null,
                description = t.str("trophyDetail").orEmpty(),
                iconUrl = t.str("trophyIconUrl"),
                type = when (t.str("trophyType")?.lowercase()) {
                    "platinum" -> TrophyType.PLATINUM
                    "gold" -> TrophyType.GOLD
                    "silver" -> TrophyType.SILVER
                    "bronze" -> TrophyType.BRONZE
                    else -> null
                },
                rarity = id?.let { rates[it] },
            )
        }

    /** Best set for a game among known titles: same name, PS5 before PS4, then the biggest. */
    fun bestTitle(titles: Collection<PsnTitle>, gameTitle: String): PsnTitle? {
        val key = GameIdentity.key(gameTitle)
        val base = GameIdentity.key(gameTitle.split(':', '–', '—').first().split(" - ").first())
        val clean = { s: String -> GameIdentity.key(s.replace(Regex("(?i)\\b(trophies|trophy|ps4|ps5)\\b"), "")) }
        return titles.filter { clean(it.name) == key || GameIdentity.key(it.name) == key }
            .ifEmpty { titles.filter { clean(it.name) == base && base.length >= 4 } }
            .sortedWith(compareBy<PsnTitle> { if ("PS5" in it.platform) 0 else 1 }.thenByDescending { it.total })
            .firstOrNull()
    }

    /** Manual search: titles whose name holds every word of [query]; best match first. */
    fun searchTitles(titles: Collection<PsnTitle>, query: String, limit: Int = 15): List<PsnTitle> {
        val words = GameIdentity.key(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val best = bestTitle(titles, query)
        return titles.filter { t -> val k = GameIdentity.key(t.name); words.all { it in k } }
            .sortedWith(compareBy<PsnTitle> { if (it == best) 0 else 1 }.thenBy { if ("PS5" in it.platform) 0 else 1 }.thenBy { it.name.length })
            .take(limit)
    }

    private fun JsonObject.str(key: String): String? = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun form(vararg pairs: Pair<String, String>) = pairs.joinToString("&") { (k, v) -> "$k=${enc(v)}" }

    private fun request(url: String, access: String?, formBody: String? = null): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Accept-Language", "pt-BR")
            if (access != null) conn.setRequestProperty("Authorization", "Bearer $access")
            if (formBody != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.setRequestProperty("Authorization", BASIC)
                conn.outputStream.use { it.write(formBody.toByteArray()) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw PsnException("A PSN respondeu com erro $code.", code)
            return text
        } catch (e: PsnException) {
            throw e
        } catch (e: Exception) {
            throw PsnException("Não foi possível falar com a PSN. Verifique sua internet.")
        } finally {
            conn.disconnect()
        }
    }
}
