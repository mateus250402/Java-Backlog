package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class TrophyType(val label: String) { PLATINUM("Platina"), GOLD("Ouro"), SILVER("Prata"), BRONZE("Bronze") }

/** One trophy or achievement of a list, as Exophase shows it. */
data class TrophyDef(
    val name: String,
    val description: String,
    val iconUrl: String?,
    val type: TrophyType?,
    /** Share of players who have it (0..100); null when unknown. */
    val rarity: Double?,
)

/** A trophy list Exophase knows: one per store version (PS4, PS5, region, Steam...). */
data class TrophyList(
    val title: String,
    val platforms: List<String>,
    /** Exophase's family: psn, steam, xbox... */
    val environment: String,
    val url: String,
    val total: Int,
    val iconUrl: String?,
)

class TrophyException(message: String, val status: Int? = null) : Exception(message)

/**
 * Trophy and achievement lists from Exophase, with no account: the progress is marked by hand,
 * which also covers consoles and PCs that never go online. Search uses Exophase's public JSON;
 * the list itself is read from the game's page (no API for it), so parsing stays tolerant.
 */
object Trophies {
    private val json = Json { ignoreUnknownKeys = true }

    /** Exophase families that match each platform of the app. */
    fun environmentsFor(platform: String): Set<String> = when (platform) {
        "PlayStation" -> setOf("psn")
        "PC" -> setOf("steam", "gog", "epic", "xbox")
        "Xbox" -> setOf("xbox")
        else -> emptySet()
    }

    fun searchUrl(title: String) = "https://api.exophase.com/public/archive/games?q=${URLEncoder.encode(title, "UTF-8")}&sort=added"

    /** [http] downloads a URL; the app passes one that falls back to a WebView when Exophase blocks plain requests. */
    fun search(title: String, platform: String, http: (String) -> String = ::get): List<TrophyList> {
        val lists = parseSearch(http(searchUrl(title)))
        val wanted = environmentsFor(platform)
        val key = GameIdentity.key(title)
        return lists
            .filter { it.total > 0 && (wanted.isEmpty() || it.environment in wanted) }
            // Same title first, then by family order (Steam before GOG on PC), then newest PS5 lists before PS4.
            .sortedWith(
                compareBy<TrophyList> { if (GameIdentity.key(it.title) == key) 0 else 1 }
                    .thenBy { wanted.indexOf(it.environment).let { i -> if (i < 0) 99 else i } }
                    .thenBy { if ("PS5" in it.platforms) 0 else 1 },
            )
    }

    fun fetch(url: String, http: (String) -> String = ::get): List<TrophyDef> {
        val defs = parsePage(http(url))
        if (defs.isEmpty()) throw TrophyException("A Exophase bloqueou a leitura desta lista. Escolha uma lista da PSN ou da Steam.")
        return defs
    }

    fun parseSearch(body: String): List<TrophyList> {
        // Tolerant: a blocked or changed answer (HTML, a bare string, null fields) means "nothing found".
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return emptyList()
        val list = ((root["games"] as? JsonObject)?.get("list") as? JsonArray) ?: return emptyList()
        return list.mapNotNull { el ->
            val g = el as? JsonObject ?: return@mapNotNull null
            val url = g.str("endpoint_awards") ?: return@mapNotNull null
            TrophyList(
                title = g.str("title") ?: return@mapNotNull null,
                platforms = (g["platforms"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.str("name") }.orEmpty(),
                environment = g.str("environment_slug").orEmpty(),
                url = url,
                total = (g["total_awards"] as? JsonPrimitive)?.intOrNull ?: 0,
                iconUrl = (g["images"] as? JsonObject)?.let { it.str("m") ?: it.str("s") ?: it.str("l") },
            )
        }
    }

    // ---- Steam (no key, no account): the community achievements page carries the whole list as JSON ----

    fun steamUrl(appId: Long) = "https://steamcommunity.com/stats/$appId/achievements/"

    fun steamIcon(appId: Long, file: String) = "https://shared.fastly.steamstatic.com/community_assets/images/apps/$appId/$file"

    /** Steam app id from IGDB external_games rows (their store URL). */
    fun steamAppId(externalGamesJson: String): Long? = runCatching {
        json.parseToJsonElement(externalGamesJson).jsonArray.firstNotNullOfOrNull { el ->
            val url = (el as? JsonObject)?.str("url") ?: return@firstNotNullOfOrNull null
            Regex("""store\.steampowered\.com/app/(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
        }
    }.getOrNull()

    fun fetchSteam(appId: Long, http: (String) -> String = ::get): List<TrophyDef> {
        val defs = parseSteam(http(steamUrl(appId)), appId)
        if (defs.isEmpty()) throw TrophyException("Este jogo não tem conquistas na Steam.")
        return defs
    }

    /**
     * The page embeds its data as `"queryData":"<json>"`: the schema (names, descriptions, icons,
     * in the language of the Steam_Language cookie) and the global unlock percentages.
     */
    fun parseSteam(html: String, appId: Long): List<TrophyDef> {
        val literal = stringLiteralAfter(html, "\"queryData\":") ?: return emptyList()
        val data = runCatching { json.parseToJsonElement(json.decodeFromString<String>(literal)) }.getOrNull() as? JsonObject ?: return emptyList()
        val queries = (data["queries"] as? JsonArray) ?: return emptyList()
        fun dataOf(kind: String) = queries.firstNotNullOfOrNull { q ->
            val o = q as? JsonObject ?: return@firstNotNullOfOrNull null
            val key = (o["queryKey"] as? JsonArray)?.lastOrNull()?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
            if (key == kind) (o["state"] as? JsonObject)?.get("data") as? JsonObject else null
        }
        val percent = dataOf("globalpercentages")?.get("percentages") as? JsonObject
        val groups = (dataOf("schema_v2")?.get("groups") as? JsonArray) ?: return emptyList()
        return groups.flatMap { g -> ((g as? JsonObject)?.get("achievements") as? JsonArray).orEmpty() }.mapNotNull { a ->
            val o = a as? JsonObject ?: return@mapNotNull null
            val key = o.str("internal_key")
            TrophyDef(
                name = o.str("name") ?: return@mapNotNull null,
                description = o.str("description").orEmpty(),
                iconUrl = o.str("icon_achieved")?.let { steamIcon(appId, it) },
                type = null,
                rarity = key?.let { (percent?.get(it) as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() },
            )
        }
    }

    /** The JS string literal right after [marker], quotes included (a scan: a regex overflows on long strings). */
    /**
     * Steam profile page from what the user typed: a profile link (/id/name or /profiles/7656…),
     * a 17-digit SteamID64 or a custom URL name. Null when it can't be one.
     */
    fun steamProfileBase(input: String): String? {
        val t = input.trim().trimEnd('/')
        Regex("""steamcommunity\.com/(id|profiles)/([^/?#\s]+)""").find(t)?.let { return "https://steamcommunity.com/${it.groupValues[1]}/${it.groupValues[2]}" }
        if (Regex("""7656\d{13}""").matches(t)) return "https://steamcommunity.com/profiles/$t"
        if (Regex("""[A-Za-z0-9_-]{2,32}""").matches(t)) return "https://steamcommunity.com/id/$t"
        return null
    }

    fun steamUserUrl(profileBase: String, appId: Long) = "$profileBase/achievements/$appId"

    /**
     * Achievements a user unlocked, from their public achievements page: name (lowercase, in the
     * page's language) to unlock time in epoch millis. Empty when the profile or game details are private.
     */
    fun parseSteamEarned(html: String): Map<String, Long> {
        val literal = stringLiteralAfter(html, "\"queryData\":") ?: return emptyMap()
        val data = runCatching { json.parseToJsonElement(json.decodeFromString<String>(literal)) }.getOrNull() as? JsonObject ?: return emptyMap()
        val queries = (data["queries"] as? JsonArray) ?: return emptyMap()
        fun dataWhere(test: (List<String?>) -> Boolean) = queries.firstNotNullOfOrNull { q ->
            val o = q as? JsonObject ?: return@firstNotNullOfOrNull null
            val key = (o["queryKey"] as? JsonArray)?.map { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
            if (test(key)) (o["state"] as? JsonObject)?.get("data") as? JsonObject else null
        }
        val unlocked = dataWhere { "user_achievements" in it }?.get("achievements") as? JsonObject ?: return emptyMap()
        val names = (dataWhere { it.lastOrNull() == "schema_v2" }?.get("groups") as? JsonArray).orEmpty()
            .flatMap { g -> ((g as? JsonObject)?.get("achievements") as? JsonArray).orEmpty() }
            .mapNotNull { a -> (a as? JsonObject)?.let { o -> o.str("internal_key")?.let { k -> o.str("name")?.let { k to it } } } }
            .toMap()
        return unlocked.entries.mapNotNull { (key, v) ->
            val o = v as? JsonObject ?: return@mapNotNull null
            if ((o["unlocked"] as? JsonPrimitive)?.booleanOrNull != true) return@mapNotNull null
            val name = names[key] ?: return@mapNotNull null
            val time = (o["unlock_time"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }?.times(1000) ?: System.currentTimeMillis()
            name.lowercase() to time
        }.toMap()
    }

    private fun stringLiteralAfter(text: String, marker: String): String? {
        val start = text.indexOf(marker).takeIf { it >= 0 }?.let { it + marker.length } ?: return null
        if (start >= text.length || text[start] != '"') return null
        var i = start + 1
        while (i < text.length) {
            when (text[i]) {
                '\\' -> i += 2
                '"' -> return text.substring(start, i + 1)
                else -> i++
            }
        }
        return null
    }

    private fun JsonObject.str(key: String): String? = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }

    private val anchor = Regex(
        """<a\b[^>]*href="((?:https?://www\.exophase\.com)?/(?:trophy|achievement)/[^"]+)"[^>]*>(.*?)</a>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val awardImg = Regex("""<img\b[^>]*?(?:data-src|src)="((?:https?:)?//[^"]*/awards/[^"]+)"""", RegexOption.IGNORE_CASE)
    private val percent = Regex("""(\d{1,3}(?:[.,]\d+)?)\s*%""")
    private val typeWord = Regex("""\b(platinum|gold|silver|bronze)\b""", RegexOption.IGNORE_CASE)

    /**
     * Reads the trophies off an Exophase game page. Each trophy is the text link to its own page;
     * what lies between one link and the next is its description and rarity, and the award image
     * and type class sit just before the link.
     */
    fun parsePage(html: String): List<TrophyDef> {
        val links = anchor.findAll(html)
            .map { Triple(it.groupValues[1], text(it.groupValues[2]), it.range) }
            .filter { it.second.isNotBlank() }
            .distinctBy { it.first }
            .toList()
        return links.mapIndexed { i, (_, name, range) ->
            val prevEnd = if (i == 0) maxOf(0, range.first - 3000) else links[i - 1].third.last + 1
            val before = html.substring(prevEnd, range.first)
            val nextStart = links.getOrNull(i + 1)?.third?.first ?: minOf(html.length, range.last + 3000)
            // The next trophy's markup (its icon, its type) starts before its link: stop at its image or list item.
            var after = html.substring(range.last + 1, nextStart)
            listOf(after.indexOf("<img", ignoreCase = true), after.indexOf("<li", ignoreCase = true))
                .filter { it >= 0 }.minOrNull()?.let { after = after.substring(0, it) }
            val afterText = text(after)
            val rarityMatch = percent.find(afterText)
            val description = (if (rarityMatch != null) afterText.substring(0, rarityMatch.range.first) else afterText)
                .trim().trimEnd('(', '-', '·').trim()
            TrophyDef(
                name = name,
                description = description,
                iconUrl = awardImg.findAll(before).lastOrNull()?.groupValues?.get(1)?.let(::unescape)?.let { if (it.startsWith("//")) "https:$it" else it },
                type = typeIn(before.takeLast(1500)) ?: typeOf(name, description),
                rarity = rarityMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull(),
            )
        }
    }

    /** Type from class names or alt texts near the trophy (Exophase marks PSN trophies that way). */
    private fun typeIn(markup: String): TrophyType? {
        val attrs = Regex("""(?:class|alt|title|data-[a-z-]+)="([^"]*)"""", RegexOption.IGNORE_CASE)
            .findAll(markup).map { it.groupValues[1] }.joinToString(" ")
        return typeWord.findAll(attrs).lastOrNull()?.let { TrophyType.valueOf(it.value.uppercase()) }
    }

    /** The platinum says so in its description on every PlayStation game. */
    private fun typeOf(name: String, description: String): TrophyType? {
        val d = (name + " " + description).lowercase()
        return if ("all trophies" in d || "todos os troféus" in d || "platinum" in d) TrophyType.PLATINUM else null
    }

    private fun text(html: String): String =
        unescape(html.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ").replace(Regex("<[^>]+>"), " "))
            .replace(Regex("\\s+"), " ").trim()

    private fun unescape(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value }

    fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")
            conn.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8")
            conn.setRequestProperty("Accept", if ("api.exophase" in url) "application/json, text/plain, */*" else "text/html,application/xhtml+xml,*/*;q=0.8")
            conn.setRequestProperty("Referer", "https://www.exophase.com/")
            if ("api.exophase" in url) conn.setRequestProperty("Origin", "https://www.exophase.com")
            if ("steamcommunity.com" in url) conn.setRequestProperty("Cookie", "Steam_Language=brazilian")
            val code = conn.responseCode
            if (code !in 200..299) throw TrophyException("A Exophase respondeu com erro $code.", code)
            return conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: TrophyException) {
            throw e
        } catch (e: Exception) {
            throw TrophyException("Não foi possível conectar. Verifique sua internet.")
        } finally {
            conn.disconnect()
        }
    }
}
