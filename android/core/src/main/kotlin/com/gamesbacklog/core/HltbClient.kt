package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL

/** HowLongToBeat answered 429: too many requests for now. */
class HltbRateLimited : Exception("HowLongToBeat limitou as buscas (429)")

/** One HowLongToBeat search result, times in hours. */
data class HltbEntry(val name: String, val main: Double?, val plus: Double?, val full: Double?)

/**
 * HowLongToBeat has no public API: the site's own search endpoint is used, found in its JavaScript
 * (the path and an auth handshake change from time to time). Any failure throws; callers ignore it.
 */
class HltbClient(private val clock: () -> Long = System::currentTimeMillis) {
    private var searchPath: String? = null
    private var auth: Auth? = null

    private data class Auth(val token: String?, val key: String?, val value: String?, val cookie: String?, val at: Long)

    /** Main story hours of the game named [title]: null when HowLongToBeat does not know it. */
    @Synchronized
    fun mainHours(title: String): Double? {
        val results = search(title)
        return pick(results, title)?.let { it.main ?: it.plus ?: it.full }
    }

    @Synchronized
    fun search(title: String): List<HltbEntry> {
        val terms = FormatUtil.removeAccents(title).replace(Regex("[^A-Za-z0-9 ]+"), " ").trim()
        if (terms.isEmpty()) return emptyList()
        var attempt = 0
        while (true) {
            val path = searchPath ?: findSearchPath().also { searchPath = it }
            val a = auth?.takeIf { clock() - it.at < 30 * 60_000 } ?: handshake(path).also { auth = it }
            val headers = buildMap {
                putAll(BASE_HEADERS)
                put("Content-Type", "application/json")
                a.token?.let { put("x-auth-token", it) }
                a.key?.let { put("x-hp-key", it) }
                a.value?.let { put("x-hp-val", it) }
                a.cookie?.let { put("Cookie", it) }
            }
            val (code, body) = request("$BASE$path", "POST", headers, payload(terms, a))
            if (code == 200) return parse(body)
            if (code == 429) throw HltbRateLimited()
            // Expired token or a new endpoint: look everything up again, once.
            if (attempt++ >= 1) throw IllegalStateException("HowLongToBeat respondeu $code")
            auth = null
            searchPath = null
        }
    }

    private fun findSearchPath(): String {
        val (code, home) = request(BASE, "GET", BASE_HEADERS, null)
        if (code == 200) {
            val scripts = Regex("""<script[^>]+src="([^"]*/_next/static/chunks/[^"]+)"""").findAll(home).map { it.groupValues[1] }.toList()
            for (src in scripts) {
                val url = if (src.startsWith("http")) src else BASE.trimEnd('/') + "/" + src.trimStart('/')
                val (c, js) = runCatching { request(url, "GET", BASE_HEADERS, null) }.getOrNull() ?: continue
                if (c != 200) continue
                searchPathIn(js)?.let { return it }
            }
        }
        return "api/s"
    }

    private fun handshake(path: String): Auth {
        val (code, body, cookie) = requestWithCookie("$BASE$path/init?t=${clock()}", BASE_HEADERS)
        if (code != 200) return Auth(null, null, null, cookie, clock())
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return Auth(null, null, null, cookie, clock())
        var key: String? = null
        var value: String? = null
        obj.forEach { (name, v) ->
            val text = (v as? JsonPrimitive)?.contentOrNull ?: return@forEach
            val lower = name.lowercase()
            if ("key" in lower) key = text else if ("val" in lower) value = text
        }
        return Auth(obj["token"]?.jsonPrimitive?.contentOrNull, key, value, cookie, clock())
    }

    private fun payload(terms: String, a: Auth): String = buildJsonObject {
        put("searchType", "games")
        put("searchTerms", buildJsonArray { terms.split(Regex("\\s+")).forEach { add(JsonPrimitive(it)) } })
        put("searchPage", 1)
        put("size", 20)
        putJsonObject("searchOptions") {
            putJsonObject("games") {
                put("userId", 0)
                put("platform", "")
                put("sortCategory", "popular")
                put("rangeCategory", "main")
                putJsonObject("rangeTime") { put("min", 0); put("max", 0) }
                putJsonObject("gameplay") { put("perspective", ""); put("flow", ""); put("genre", ""); put("difficulty", "") }
                putJsonObject("rangeYear") { put("max", ""); put("min", "") }
                put("modifier", "")
            }
            putJsonObject("users") { put("sortCategory", "postcount") }
            putJsonObject("lists") { put("sortCategory", "follows") }
            put("filter", "")
            put("sort", 0)
            put("randomizer", 0)
        }
        put("useCache", true)
        if (a.key != null && a.value != null) put(a.key, a.value)
    }.toString()

    private fun request(url: String, method: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val (code, text, _) = open(url, method, headers, body)
        return code to text
    }

    private fun requestWithCookie(url: String, headers: Map<String, String>) = open(url, "GET", headers, null)

    private fun open(url: String, method: String, headers: Map<String, String>, body: String?): Triple<Int, String, String?> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            val cookie = conn.headerFields.entries
                .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                .flatMap { it.value }
                .map { it.substringBefore(';') }
                .joinToString("; ")
                .ifBlank { null }
            return Triple(code, text, cookie)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val BASE = "https://howlongtobeat.com/"
        private val BASE_HEADERS = mapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36",
            "Referer" to BASE,
            "Origin" to BASE.trimEnd('/'),
            "Accept" to "*/*",
        )
        private val json = Json { ignoreUnknownKeys = true }
        private val FETCH = Regex("""fetch\s*\(\s*["'`]/api/([a-zA-Z0-9_/]+)[^"'`]*["'`][\s\S]{0,300}?method:\s*["']POST["']""")

        /** The search endpoint path ("api/...") in one of the site's script chunks, if it is there. */
        fun searchPathIn(js: String): String? = FETCH.find(js)?.groupValues?.get(1)?.trimEnd('/')?.let { "api/$it" }

        fun parse(body: String): List<HltbEntry> {
            val data = (runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject)?.get("data") as? JsonArray
                ?: return emptyList()
            return data.mapNotNull { node ->
                val obj = node as? JsonObject ?: return@mapNotNull null
                val name = obj["game_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                fun hours(key: String) = obj[key]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0 }?.let { it / 3600.0 }
                HltbEntry(name, hours("comp_main"), hours("comp_plus"), hours("comp_100"))
            }
        }

        /** Same title (case, accents and symbols ignored) first; else the first result if its name contains the title. */
        fun pick(results: List<HltbEntry>, title: String): HltbEntry? {
            val key = ShareLink.titleKey(title)
            if (key.isEmpty()) return null
            return results.firstOrNull { ShareLink.titleKey(it.name) == key }
                ?: results.firstOrNull { ShareLink.titleKey(it.name).startsWith(key) }
        }
    }
}
