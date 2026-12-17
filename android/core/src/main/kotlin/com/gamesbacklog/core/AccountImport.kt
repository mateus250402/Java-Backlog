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
    /** Evidence the user actually played it: trophies earned, Steam play time; null when unknown. */
    val played: Boolean? = null,
    /** Short proof shown to the user: "12 troféus · 35%", "4,5 h jogadas". */
    val playedInfo: String? = null,
    val group: ImportGroup = ImportGroup.NEW,
    /** Played only a little (under [DROPPED_PROGRESS]% of the trophies, or under 2 h on Steam): enters as "Abandonado". */
    val barelyPlayed: Boolean = false,
    /** When it was last played (PSN trophy activity), epoch millis. */
    val lastPlayedAt: Long? = null,
    /** The backlog game this one looks like (other platform, remaster, edition), when [group] is SIMILAR. */
    val similarTo: String? = null,
)

/** Sections of the import list, in display order. Only [NEW] starts selected. */
enum class ImportGroup(val title: String, val hint: String) {
    NEW("Jogados e ainda não estão no app", "Marcados para adicionar."),
    SIMILAR("Parecidos com jogos que você já tem", "Outra plataforma, remaster ou edição. Marque só se quiser os dois."),
    UNPLAYED("Sem sinal de que você jogou", "Nenhum troféu ganho ou tempo de jogo. Talvez só estejam na conta."),
    OTHER("Demos, betas e programas", ""),
}

/** Reading the games of the user's accounts: PSN trophy titles and Steam profile games. */
object AccountImport {
    /** Below this trophy progress (%), a played game counts as dropped ("Abandonado"). */
    const val DROPPED_PROGRESS = 30
    const val DROPPED_STEAM_MINUTES = 120

    private val json = Json { ignoreUnknownKeys = true }
    private val notAGame = Regex("(?i)\\b(demo|beta|playtest|test server|dedicated server|soundtrack|ost|sdk|benchmark|wallpaper engine|trial)\\b")

    /** Store-style names → plain game names: no ™/®, no "Trophies" or "(PS4)" tails. */
    fun cleanTitle(name: String): String = name
        .replace(Regex("[™®©]"), "")
        // PSN in Portuguese names sets "Troféus do/de/da X"; other languages alike.
        .replace(Regex("(?i)^\\s*(trof[eé]us?|trophées|trofeos|trofei|trophäen|trophies)\\s+(d[eoa]s?|du|des|di|del|della|of)?\\s*"), "")
        .replace(Regex("(?i)\\s*[-–:]?\\s*\\b(trophies|trophy set)\\b\\s*$"), "")
        .replace(Regex("(?i)\\s*[(\\[](ps4|ps5|ps vita|ps3|playstation ?[345]|pc)[)\\]]\\s*"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** PSN names in Portuguese (or of a DLC) that IGDB doesn't find, with the name IGDB knows. */
    private val igdbNames = mapOf(
        "Friday the 13: The Game" to "Friday the 13th: The Game",
        "LEGO NINJAGO O Filme: Video Game" to "The LEGO Ninjago Movie Video Game",
        "Os Cavaleiros do Zodíaco: Alma Dos Soldados" to "Saint Seiya: Soldiers' Soul",
        "Terra-média: Sombras da Guerra" to "Middle-earth: Shadow of War",
        "Terra-média: Sombras de Mordor" to "Middle-earth: Shadow of Mordor",
        "Need for Speed: Heat - McLaren F1 Black Market Delivery" to "Need for Speed Heat",
    ).mapKeys { GameIdentity.key(it.key) }

    /** The name IGDB knows for a PSN name it can't find; null when the name is fine. */
    fun igdbName(name: String): String? = igdbNames[GameIdentity.key(name)]

    fun suggested(name: String) = !notAGame.containsMatchIn(name)

    fun fromPsn(titles: List<PsnTitle>): List<AccountGame> = dedupe(
        titles.map { t ->
            val n = cleanTitle(t.name).let { igdbName(it) ?: it }
            AccountGame(
                n, "PlayStation", "PSN · ${t.platform}", t.iconUrl, t.earnedPlatinum, suggested(n),
                played = t.earnedCount > 0,
                playedInfo = if (t.earnedCount > 0) "${t.earnedCount} troféus · ${t.progress}%" else "0 troféus",
                lastPlayedAt = t.lastPlayedAt.takeIf { t.earnedCount > 0 },
                barelyPlayed = t.earnedCount > 0 && !t.earnedPlatinum && t.progress < DROPPED_PROGRESS,
            )
        },
    )

    /** [minutes] null = play time unknown (recent games of the profile: played lately). */
    fun fromSteam(games: List<Pair<Long, String>>, minutes: Map<Long, Int>? = null): List<AccountGame> = dedupe(
        games.map { (app, name) ->
            val n = cleanTitle(name)
            val m = minutes?.get(app)
            AccountGame(
                n, "PC", "Steam", "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$app/capsule_184x69.jpg", false, suggested(n),
                played = if (minutes == null) true else (m ?: 0) > 0,
                playedInfo = when {
                    minutes == null -> "jogado recentemente"
                    (m ?: 0) == 0 -> "nunca aberto"
                    else -> "%.1f h jogadas".format(java.util.Locale.forLanguageTag("pt-BR"), m!! / 60.0)
                },
                barelyPlayed = m != null && m in 1 until DROPPED_STEAM_MINUTES,
            )
        },
    )

    /**
     * The game as it enters the backlog: played (any trophy or play time) → "Finalizado", which for the
     * user means "já joguei"; played only a little → "Abandonado"; platinum → "Platinado"; no sign of
     * play → "Quero jogar".
     */
    fun toGame(g: AccountGame, title: String, coverUrl: String?, igdbId: Long?, now: Long = System.currentTimeMillis()): Game {
        val played = g.played == true || g.platinum
        return Game(
            title = title, coverUrl = coverUrl, platform = g.platform, igdbId = igdbId,
            played = played, platinumed = g.platinum, dropped = played && !g.platinum && g.barelyPlayed,
            finishedAt = if (played) g.lastPlayedAt ?: now else null,
        )
    }

    private val editionWords = Regex(
        "(?i)\\b(remaster(ed)?|remake|definitive|complete|ultimate|deluxe|gold|goty|game of the year|director'?s cut|" +
            "enhanced|anniversary|edition|hd|collection|bundle|ps[345]|ps vita|cross-?gen|standard|digital|premium|special)\\b",
    )

    /** Name without editions/remaster words, for "looks like" matching. */
    fun baseKey(name: String): String = GameIdentity.key(editionWords.replace(name.split(':', '–', '—').first(), " ")).ifEmpty { GameIdentity.key(name) }

    /**
     * Drops games already in the backlog on the same platform, and sorts the rest into groups:
     * same name on another platform or same base name (remaster, edition) → SIMILAR with the owned
     * name; no sign of play → UNPLAYED; demos and tools → OTHER; the rest → NEW.
     */
    fun classify(found: List<AccountGame>, owned: List<Game>): List<AccountGame> {
        val byKey = owned.groupBy { GameIdentity.key(it.title) }
        val byBase = owned.groupBy { baseKey(it.title) }
        return found.mapNotNull { g ->
            val exact = byKey[GameIdentity.key(g.name)].orEmpty()
            if (exact.any { it.platform == g.platform }) return@mapNotNull null
            val like = exact.firstOrNull() ?: byBase[baseKey(g.name)]?.firstOrNull()
            val group = when {
                !g.suggested -> ImportGroup.OTHER
                like != null -> ImportGroup.SIMILAR
                g.played == false -> ImportGroup.UNPLAYED
                else -> ImportGroup.NEW
            }
            g.copy(group = group, similarTo = like?.let { "${it.title} · ${it.platform}" })
        }.sortedWith(compareBy<AccountGame> { it.group.ordinal }.thenBy { it.name.lowercase() })
    }

    /** One entry per game and platform (PS4 and PS5 sets of the same game are one), platinum kept. */
    fun dedupe(games: List<AccountGame>): List<AccountGame> =
        games.groupBy { GameIdentity.key(it.name) + "|" + it.platform }.values.map { same ->
            val best = same.maxByOrNull { if (it.played == true) 1 else 0 } ?: same.first()
            best.copy(
                platinum = same.any { it.platinum },
                played = same.any { it.played == true }.takeIf { it } ?: best.played,
                barelyPlayed = same.filter { it.played == true }.ifEmpty { same }.all { it.barelyPlayed } && same.none { it.platinum },
                lastPlayedAt = same.mapNotNull { it.lastPlayedAt }.maxOrNull(),
            )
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
    /** Play time in minutes per app, from the same GetOwnedGames answer. */
    fun parseSteamMinutes(body: String): Map<Long, Int> {
        val games = (json.parseToJsonElement(body).jsonObject["response"] as? JsonObject)?.get("games")?.jsonArray ?: return emptyMap()
        return games.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val app = o["appid"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            app to (o["playtime_forever"]?.jsonPrimitive?.longOrNull ?: 0L).toInt()
        }.toMap()
    }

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
