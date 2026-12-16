package com.gamesbacklog.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** A game found in the user's PSN or Steam account, to offer for adding to the backlog. */
data class AccountGame(
    val name: String,
    /** App platform: "PlayStation" or "PC". */
    val platform: String,
    val source: String,
    val iconUrl: String?,
    val platinum: Boolean = false,
    /** Pre-selected in the list; off for demos, betas, tools and the like. */
    val suggested: Boolean = true,
)

/** Reading the games of the user's accounts: PSN trophy titles and Steam profile games. */
object AccountImport {
    private val json = Json { ignoreUnknownKeys = true }
    private val notAGame = Regex("(?i)\\b(demo|beta|playtest|test server|dedicated server|soundtrack|ost|sdk|benchmark|wallpaper engine|trial)\\b")

    /** Store-style names → plain game names: no ™/®, no "Trophies" or "(PS4)" tails. */
    fun cleanTitle(name: String): String = name
        .replace(Regex("[™®©]"), "")
        .replace(Regex("(?i)\\s*[-–:]?\\s*\\b(trophies|trophy set)\\b\\s*$"), "")
        .replace(Regex("(?i)\\s*[(\\[](ps4|ps5|ps vita|ps3|playstation ?[345]|pc)[)\\]]\\s*"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun suggested(name: String) = !notAGame.containsMatchIn(name)

    fun fromPsn(titles: List<PsnTitle>): List<AccountGame> = dedupe(
        titles.map { t ->
            val n = cleanTitle(t.name)
            AccountGame(n, "PlayStation", "PSN · ${t.platform}", t.iconUrl, t.earnedPlatinum, suggested(n))
        },
    )

    fun fromSteam(games: List<Pair<Long, String>>): List<AccountGame> = dedupe(
        games.map { (app, name) ->
            val n = cleanTitle(name)
            AccountGame(n, "PC", "Steam", "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$app/capsule_184x69.jpg", false, suggested(n))
        },
    )

    /** One entry per game and platform (PS4 and PS5 sets of the same game are one), platinum kept. */
    fun dedupe(games: List<AccountGame>): List<AccountGame> =
        games.groupBy { GameIdentity.key(it.name) + "|" + it.platform }.values.map { same ->
            same.first().copy(platinum = same.any { it.platinum })
        }

    /** Recently played games listed on a public Steam profile page (works without a key). */
    fun parseSteamProfileGames(html: String): List<Pair<Long, String>> =
        Regex("""class="game_name"><a[^>]*href="https://steamcommunity\.com/app/(\d+)"[^>]*>([^<]+)<""").findAll(html)
            .mapNotNull { m -> m.groupValues[1].toLongOrNull()?.let { it to htmlText(m.groupValues[2]) } }
            .distinctBy { it.first }.toList()

    /** SteamID64 from the profile's ?xml=1 page. */
    fun parseSteamId64(xml: String): String? = Regex("<steamID64>(\\d{17})</steamID64>").find(xml)?.groupValues?.get(1)

    fun steamOwnedUrl(key: String, steamId64: String) =
        "https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?key=$key&steamid=$steamId64&include_appinfo=1&include_played_free_games=1"

    /** Steam Web API GetOwnedGames answer → (appid, name). Empty when the library is private. */
    fun parseSteamOwned(body: String): List<Pair<Long, String>> {
        val games = (json.parseToJsonElement(body).jsonObject["response"] as? JsonObject)?.get("games")?.jsonArray ?: return emptyList()
        return games.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val app = o["appid"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            app to name
        }
    }

    private fun htmlText(s: String) = s.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").trim()
}
