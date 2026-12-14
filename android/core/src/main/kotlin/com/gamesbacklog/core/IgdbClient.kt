package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** [detail] holds the start of IGDB's response body, shown in Ajustes to explain failures. */
class IgdbException(message: String, val detail: String? = null) : Exception(message)

class IgdbClient(
    private val clientId: String,
    private val clientSecret: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var token: String? = null
    private var tokenExpiry: Long = 0

    val isConfigured: Boolean get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    @Synchronized
    fun authenticate(): String {
        token?.let { if (clock() < tokenExpiry) return it }
        if (!isConfigured) throw IgdbException("Configure as chaves da API da Twitch.")
        val body = "client_id=${enc(clientId)}&client_secret=${enc(clientSecret)}&grant_type=client_credentials"
        val response = post(OAUTH_URL, body, mapOf("Content-Type" to "application/x-www-form-urlencoded"))
        val json = Json.parseToJsonElement(response).jsonObject
        val access = json["access_token"]?.jsonPrimitive?.contentOrNull
            ?: throw IgdbException("Erro da Twitch: " + (json["message"]?.jsonPrimitive?.contentOrNull ?: "resposta inesperada"))
        val expiresIn = json["expires_in"]?.jsonPrimitive?.intOrNull ?: 3600
        token = access
        tokenExpiry = clock() + (expiresIn - 300) * 1000L
        return access
    }

    fun search(name: String): List<GameResult> = query(IgdbQueries.search(name))

    fun query(query: String): List<GameResult> = IgdbQueries.parse(raw(query))

    /** Runs up to 10 named games queries in a single request. */
    fun multi(queries: List<Pair<String, String>>) = IgdbQueries.parseMulti(raw(IgdbQueries.multi(queries), MULTI_URL))

    /** Up to 10 named queries on any endpoint, in a single request. */
    fun multiOn(queries: List<NamedQuery>) = IgdbQueries.parseMulti(raw(IgdbQueries.multiOn(queries), MULTI_URL))

    fun timeToBeat(ids: Collection<Long>): Map<Long, TimeToBeat> =
        if (ids.isEmpty()) emptyMap() else IgdbQueries.parseTimeToBeat(raw(IgdbQueries.timeToBeat(ids), TTB_URL))

    /** Runs a query and returns the raw JSON body. Retries briefly when IGDB rate limits (4 req/s). */
    fun raw(query: String, url: String = GAMES_URL): String {
        val bearer = authenticate()
        val headers = mapOf("Client-ID" to clientId, "Authorization" to "Bearer $bearer", "Content-Type" to "text/plain")
        var attempt = 0
        while (true) {
            try {
                return post(url, query, headers)
            } catch (e: IgdbException) {
                if (e.message != "Erro 429 da IGDB" || attempt >= 3) throw e
                attempt++
                Thread.sleep(350L * attempt)
            }
        }
    }

    private fun post(url: String, body: String, headers: Map<String, String>): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                if (url == OAUTH_URL) return text
                throw IgdbException("Erro $code da IGDB", text.take(300).ifBlank { null })
            }
            return text
        } catch (e: IgdbException) {
            throw e
        } catch (e: Exception) {
            throw IgdbException("Não foi possível conectar. Verifique sua internet.")
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(v: String) = URLEncoder.encode(v, "UTF-8")

    companion object {
        private const val OAUTH_URL = "https://id.twitch.tv/oauth2/token"
        private const val GAMES_URL = "https://api.igdb.com/v4/games"
        private const val TTB_URL = "https://api.igdb.com/v4/game_time_to_beats"
        private const val MULTI_URL = "https://api.igdb.com/v4/multiquery"
    }
}
