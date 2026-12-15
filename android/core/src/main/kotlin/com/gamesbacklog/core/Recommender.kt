package com.gamesbacklog.core

import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

data class RecommendationResult(
    val trending: List<GameResult>,
    val recommended: List<GameResult>,
    val acclaimed: List<GameResult> = emptyList(),
    val retro: List<GameResult> = emptyList(),
) {
    val isEmpty: Boolean get() = trending.isEmpty() && recommended.isEmpty() && acclaimed.isEmpty() && retro.isEmpty()

    fun without(game: GameResult) = RecommendationResult(trending - game, recommended - game, acclaimed - game, retro - game)

    fun withoutTitle(title: String): RecommendationResult {
        val keep: (GameResult) -> Boolean = { !it.name.equals(title, ignoreCase = true) }
        return RecommendationResult(trending.filter(keep), recommended.filter(keep), acclaimed.filter(keep), retro.filter(keep))
    }
}

/** Retro = consoles up to the PS2 / GameCube / Dreamcast / Xbox generation, plus Game Boy, GBA and DS (not 3DS). */
object RetroPlatforms {
    /** IGDB platform ids. */
    val IDS = listOf(
        18, 19, 4, 21, 33, 22, 24, 20, 87, // NES, SNES, N64, GameCube, GB, GBC, GBA, DS, Virtual Boy
        7, 8, 11, // PlayStation, PS2, Xbox
        23, 32, 29, 64, 78, 30, 35, // Dreamcast, Saturn, Mega Drive, Master System, Sega CD, 32X, Game Gear
        59, 80, 86, 52, // Atari 2600, Neo Geo AES, TurboGrafx-16, Arcade
    )

    private val NAME_HINTS = listOf(
        "nintendo entertainment system", "famicom", "super nintendo", "nintendo 64", "gamecube", "game boy",
        "virtual boy", "sega", "mega drive", "genesis", "master system", "game gear", "dreamcast", "saturn", "atari",
        "neo geo", "turbografx", "pc engine", "arcade", "playstation 2",
    )

    fun isRetro(platform: String): Boolean {
        val n = platform.lowercase().trim()
        return n == "playstation" || n == "xbox" || n == "nintendo ds" || n == "nintendo dsi" || NAME_HINTS.any { it in n }
    }

    /** Released on at least one retro platform. */
    fun has(game: GameResult): Boolean = game.platforms.any(::isRetro)
}

/**
 * How much the user likes each genre and theme. A positive weight means the user rates games with that tag
 * above their own average (or keeps them in the queue); a negative one means below it.
 */
data class TasteProfile(
    val genres: Map<String, Double>,
    val themes: Map<String, Double>,
) {
    fun topGenres(n: Int = 5): List<WeightedEntry> = top(genres, n)
    fun topThemes(n: Int = 5): List<WeightedEntry> = top(themes, n)

    private fun top(map: Map<String, Double>, n: Int) =
        map.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(n).map { WeightedEntry(it.key, it.value) }
}

/** Raw IGDB lists the recommender mixes. [similarSources] maps an IGDB id to the owned titles it is similar to. */
data class RecommendationSources(
    val pool: List<GameResult> = emptyList(),
    val similar: List<GameResult> = emptyList(),
    val similarSources: Map<Long, List<String>> = emptyMap(),
    val gems: List<GameResult> = emptyList(),
    val trending: List<GameResult> = emptyList(),
    val acclaimed: List<GameResult> = emptyList(),
    /** Retro pool: taste-filtered and top classics on [RetroPlatforms]. */
    val retro: List<GameResult> = emptyList(),
)

/** How a candidate relates to the games the user already has. */
sealed interface Novelty {
    data object Owned : Novelty
    data object New : Novelty
    /** Same series as [of]; [sequel] when the candidate extends the owned title (Portal → Portal 2). */
    data class Series(val of: String, val sequel: Boolean) : Novelty
}

object Recommender {

    const val FOR_YOU_SIZE = 21
    private const val EXPLORE_SLOTS = 4
    private const val PER_GENRE_CAP = 3
    /** Slots reserved for IGDB "similar games" of the user's favorites, at most 2 per favorite. */
    private const val SIMILAR_SLOTS = 7
    private const val PER_SOURCE_CAP = 2

    /** Score bump for a game kept in the queue (not yet played): it signals interest. */
    private const val INTEREST = 0.4
    /** Shrinks tags seen in few games towards zero. */
    private const val SHRINK = 2.0
    /** Small bonus for how many games the user has with a tag; kept low so volume does not dominate. */
    private const val VOLUME = 0.25
    /** Randomness when picking; higher means more variety and less precision. */
    private const val TEMPERATURE = 0.08

    private val SECONDARY_CONTENT = listOf(
        " dlc", " bundle", " expansion", " season pass",
        " soundtrack", " artbook", " skin pack", " pass ", " pack",
    )

    /**
     * Re-releases of the same game with DLC bundled (Ultimate, GOTY, Enhanced Edition...). Matched at the end of
     * the name, or anywhere as "... Edition", so titles like "Marvel Ultimate Alliance" are kept.
     */
    private val NON_ALNUM = Regex("[^a-z0-9]+")

    private val EDITION_NAME = Regex(
        "\\bedition\\b|\\b(ultimate|deluxe|gold|complete|definitive|enhanced|premium|royal|goty|game of the year|directors cut|director s cut)$"
    )

    fun isEdition(name: String): Boolean =
        EDITION_NAME.containsMatchIn(NON_ALNUM.replace(name.lowercase().replace("'", "").replace("’", ""), " ").trim())

    private val EDITION_PHRASES = listOf(
        "game of the year edition", "game of the year", "directors cut", "director s cut", "wild hunt",
    )
    private val EDITION_WORDS = setOf(
        "edition", "definitive", "remastered", "remaster", "deluxe", "gold", "complete", "goty", "hd",
        "royal", "ultimate", "enhanced", "special", "anthology", "the",
    )

    /** Genres too broad to say anything about a game; skipped when picking its main genre. */
    private val BROAD_GENRES = setOf("Indie", "Adventure", "Arcade")

    // ---------- taste ----------

    fun profile(games: List<Game>): TasteProfile {
        val rated = games.filter { it.played && it.score > 0 }
        // Baseline halfway between the user's own average and a neutral 7: relative (what they like more
        // than usual) without punishing someone who rates everything high.
        val mean = if (rated.isEmpty()) 7.0 else rated.map { it.score }.average()
        val baseline = (mean + 7.0) / 2
        fun weights(field: (Game) -> String?): Map<String, Double> {
            val acc = LinkedHashMap<String, DoubleArray>()
            for (game in games.filter { !it.wishlist }) {
                // Finished without a score (forgotten): counts as volume only, never as a neutral vote that
                // would drag a loved genre's average down.
                val signal = when {
                    !game.played -> INTEREST
                    game.score > 0 -> game.score - baseline
                    else -> null
                }
                for (tag in tags(field(game))) {
                    val entry = acc.getOrPut(tag) { DoubleArray(3) }
                    if (signal != null) {
                        entry[0] += signal
                        entry[1] += 1.0
                    }
                    entry[2] += 1.0
                }
            }
            return acc.filterKeys { !it.equals("action", ignoreCase = true) }
                .mapValues { (_, v) -> v[0] / (v[1] + SHRINK) + VOLUME * ln(1 + v[2]) }
        }
        return TasteProfile(weights { it.genres }, weights { it.themes })
    }

    /** Kept for callers that only need the top tags. */
    fun preferences(games: List<Game>): Pair<List<WeightedEntry>, List<WeightedEntry>> =
        profile(games).let { it.topGenres() to it.topThemes() }

    /** Tag affinity, normalized so games with many tags do not win just for having more of them. */
    fun matchScore(game: GameResult, profile: TasteProfile): Double {
        val values = game.genres.map { profile.genres[it.trim()] ?: 0.0 } + game.themes.map { profile.themes[it.trim()] ?: 0.0 }
        if (values.isEmpty()) return 0.0
        return values.sum() / sqrt(values.size.toDouble())
    }

    /** Titles whose IGDB "similar games" seed the recommendations: a random slice of the best rated, for variety. */
    fun favorites(games: List<Game>, random: Random = Random.Default, count: Int = 10): List<String> {
        val rated = games.filter { it.played && it.score > 0 }.sortedByDescending { it.score }
        val pick = if (rated.isNotEmpty()) {
            val mean = rated.map { it.score }.average()
            val loved = rated.filter { it.score >= maxOf(8.0, mean) }.ifEmpty { rated.take(count) }
            loved.take(25).shuffled(random)
        } else {
            games.filter { !it.played && !it.wishlist }.shuffled(random)
        }
        return pick.take(count).map { it.title }
    }

    // ---------- result ----------

    fun buildResult(
        owned: List<Game>,
        ignoredTitles: List<String>,
        profile: TasteProfile,
        sources: RecommendationSources,
        recentlyShown: Collection<String> = emptyList(),
        random: Random = Random.Default,
    ): RecommendationResult {
        val index = TitleIndex(owned.map { it.title })
        val ignored = ignoredTitles.map { key(it) }.toSet()
        val novelty = HashMap<String, Novelty>()
        fun noveltyOf(g: GameResult) = novelty.getOrPut(g.name) { index.novelty(g.name) }
        val ownedIds = owned.mapNotNull(GameIdentity::igdbId).toSet()
        val ownedByKey = owned.groupBy { GameIdentity.key(it.title) }
        // Owning God of War (2005) must not hide God of War (2018): same name, another IGDB id or year.
        fun sameNameOtherGame(g: GameResult): Boolean {
            val id = g.id ?: return false
            val same = ownedByKey[GameIdentity.key(g.name)] ?: return false
            return same.none { GameIdentity.compatible(GameRef(g.name, id, g.year), GameIdentity.ref(it)) }
        }
        val visible = { g: GameResult ->
            key(g.name) !in ignored && !isSecondary(g.name) && !isEdition(g.name) && !isAndroidOnly(g) &&
                (g.id == null || g.id !in ownedIds) && (noveltyOf(g) != Novelty.Owned || sameNameOtherGame(g))
        }

        val recentSet = recentlyShown.map { it.lowercase() }.toSet()
        val recommended = forYou(owned, profile, sources, visible, ::noveltyOf, recentSet, random)
        val forYouNames = recommended.map { it.name.lowercase() }.toSet()
        val retro = forYou(
            owned, profile,
            RecommendationSources(
                pool = sources.retro,
                similar = sources.similar.filter(RetroPlatforms::has),
                similarSources = sources.similarSources,
            ),
            { g -> visible(g) && g.name.lowercase() !in forYouNames }, ::noveltyOf, recentSet, random,
        )
        val trending = sources.trending.filter(visible).distinctBy { it.name.lowercase() }.shuffled(random).take(18)
        val shown = (recommended + trending).map { it.name.lowercase() }.toSet()
        val acclaimed = sources.acclaimed.filter(visible).filter { it.name.lowercase() !in shown }
            .distinctBy { it.name.lowercase() }.take(60).shuffled(random).take(12)
        return RecommendationResult(trending, recommended, acclaimed, retro)
    }

    private class Candidate(
        val game: GameResult,
        val genre: String,
        val score: Double,
        var reason: String?,
        val source: String?,
        val fits: Boolean,
    )

    private fun forYou(
        owned: List<Game>,
        profile: TasteProfile,
        sources: RecommendationSources,
        visible: (GameResult) -> Boolean,
        noveltyOf: (GameResult) -> Novelty,
        recent: Set<String>,
        random: Random,
    ): List<GameResult> {
        val ownedByTitle = owned.associateBy { it.title.lowercase() }
        val gemNames = sources.gems.map { it.name.lowercase() }.toSet()
        val all = (sources.similar + sources.pool + sources.gems).filter(visible).distinctBy { it.name.lowercase() }
        if (all.isEmpty()) return emptyList()

        val matches = all.associateWith { matchScore(it, profile) }
        val maxMatch = matches.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val topGenres = profile.topGenres().map { it.name }.toSet()

        val candidates = all.map { game ->
            val match = (matches.getValue(game) / maxMatch).coerceIn(-1.0, 1.0)
            val quality = (((game.totalRating ?: 75.0) - 70.0) / 30.0).coerceIn(0.0, 1.0)
            val similarTo = game.id?.let { sources.similarSources[it] }.orEmpty()
            val series = noveltyOf(game) as? Novelty.Series
            val seriesGame = series?.let { ownedByTitle[it.of.lowercase()] }
            val seriesAdj = when {
                seriesGame == null -> 0.0
                !seriesGame.played || seriesGame.score >= 8 -> 0.2
                seriesGame.score in 0.1..5.9 -> -0.5
                else -> 0.0
            }
            val isGem = game.name.lowercase() in gemNames
            var score = 0.45 * match + 0.25 * quality + 0.35 * minOf(1.0, similarTo.size / 2.0) + seriesAdj +
                (if (isGem) 0.05 else 0.0) - (if (game.name.lowercase() in recent) 0.4 else 0.0)
            score += TEMPERATURE * gumbel(random)

            val bestSource = similarTo.maxByOrNull { ownedByTitle[it.lowercase()]?.score ?: 0.0 }
            val reason = when {
                bestSource != null && ownedByTitle[bestSource.lowercase()]?.played == false -> "Parecido com $bestSource, dos seus jogos"
                bestSource != null -> "Porque você curtiu $bestSource"
                series != null && seriesAdj >= 0 -> if (series.sequel) "Continuação de ${series.of}" else "Da mesma série de ${series.of}"
                isGem -> "Joia escondida: nota ${game.totalRating?.toInt() ?: "alta"}, pouca gente jogou"
                else -> matchedTags(game, profile).takeIf { it.isNotEmpty() }?.let { "Combina com: " + it.joinToString(", ") }
                    ?: game.totalRating?.let { "Bem avaliado: nota ${it.toInt()}" }
            }
            val fits = bestSource != null || seriesAdj > 0 || match > 0
            Candidate(game, mainGenre(game), score, reason, bestSource, fits)
        }.sortedByDescending { it.score }

        // 1) Similar to favorites, spread across different favorites.
        val main = ArrayList<Candidate>()
        val perSource = HashMap<String, Int>()
        for (c in candidates) {
            if (main.size >= SIMILAR_SLOTS) break
            val src = c.source ?: continue
            val n = perSource[src] ?: 0
            if (n >= PER_SOURCE_CAP) continue
            perSource[src] = n + 1
            main += c
        }
        // 2) Taste matches, at most PER_GENRE_CAP per main genre.
        val perGenre = HashMap<String, Int>()
        val mainSize = FOR_YOU_SIZE - EXPLORE_SLOTS
        for (c in candidates) {
            if (main.size >= mainSize) break
            if (c in main || !c.fits) continue
            val n = perGenre[c.genre] ?: 0
            if (n >= PER_GENRE_CAP) continue
            perGenre[c.genre] = n + 1
            main += c
        }
        main.sortByDescending { it.score }

        // Exploration: well rated games outside the user's usual genres.
        val explore = candidates.filter { it !in main && it.genre !in topGenres && it.genre != "?" && (it.game.totalRating ?: 0.0) >= 80 }
            .distinctBy { it.genre }
            .take(EXPLORE_SLOTS)
            .onEach { it.reason = "Para variar: ${it.genre}" }

        // Fill what is left when the caps or the exploration came up short.
        val picked = (main + explore).toMutableList()
        for (c in candidates) {
            if (picked.size >= FOR_YOU_SIZE) break
            if (c !in picked) picked += c
        }

        val ordered = main.toMutableList()
        explore.forEachIndexed { i, c -> ordered.add(minOf(ordered.size, 3 + i * 5), c) }
        picked.filter { it !in ordered }.forEach { ordered += it }
        return ordered.take(FOR_YOU_SIZE).map { it.game.copy(reason = it.reason) }
    }

    private fun matchedTags(game: GameResult, profile: TasteProfile): List<String> =
        (game.genres.map { it to (profile.genres[it] ?: 0.0) } + game.themes.map { it to (profile.themes[it] ?: 0.0) })
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(2)
            .map { it.first }

    private fun mainGenre(game: GameResult): String =
        game.genres.firstOrNull { it !in BROAD_GENRES } ?: game.genres.firstOrNull() ?: "?"

    private fun gumbel(random: Random): Double {
        val u = random.nextDouble().coerceIn(1e-9, 1 - 1e-9)
        return -ln(-ln(u))
    }

    private fun tags(value: String?): List<String> =
        value?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    fun processStats(games: List<Game>, field: (Game) -> String?): List<StatEntry> {
        val stats = LinkedHashMap<String, DoubleArray>()
        for (game in games) {
            for (name in tags(field(game))) {
                val entry = stats.getOrPut(name) { DoubleArray(2) }
                entry[0] += 1.0
                entry[1] += game.score
            }
        }
        return stats.map { (k, v) -> StatEntry(k, v[0].toInt(), v[1]) }.sortedByDescending { it.count }
    }

    // ---------- novelty ----------

    fun isNewGame(excludeTitles: List<String>, candidate: GameResult): Boolean =
        !isSecondary(candidate.name) && novelty(excludeTitles, candidate.name) != Novelty.Owned

    private fun isSecondary(name: String): Boolean {
        val lower = name.lowercase()
        return SECONDARY_CONTENT.any { lower.contains(it) }
    }

    /**
     * Compares whole words, not substrings: owning "Rime" no longer hides "Metroid Prime", and owning
     * "Portal" makes "Portal 2" a sequel instead of hiding it. Editions and remasters count as owned.
     */
    fun novelty(ownedTitles: List<String>, name: String): Novelty = TitleIndex(ownedTitles).novelty(name)

    /** Owned titles split into words once, grouped by first word, so each lookup only scans same-start titles. */
    class TitleIndex(titles: List<String>) {
        private val lowerTitles = titles.map { it.lowercase() }.toSet()
        private val entries = titles.map { it to words(it) }.filter { it.second.isNotEmpty() }
        private val exact = entries.map { it.second }.toSet()
        private val byFirst = entries.groupBy { it.second.first() }

        fun novelty(name: String): Novelty {
            if (name.lowercase() in lowerTitles) return Novelty.Owned
            val cand = words(name)
            if (cand.isEmpty()) return Novelty.New
            if (cand in exact) return Novelty.Owned
            val group = byFirst[cand.first()] ?: return Novelty.New
            val candText = cand.joinToString(" ")
            for ((title, own) in group) {
                if (cand.size > own.size && cand.subList(0, own.size) == own && own.joinToString(" ").length >= 3) {
                    return Novelty.Series(title, sequel = true)
                }
                if (own.size > cand.size && own.subList(0, cand.size) == cand && candText.length >= 4) {
                    return Novelty.Series(title, sequel = false)
                }
            }
            return Novelty.New
        }
    }

    private val PHRASE_REGEXES by lazy { EDITION_PHRASES.map { Regex("\\b$it\\b") } }

    private fun words(name: String): List<String> {
        var text = FormatUtil.removeAccents(name.lowercase())
            .replace("'", "").replace("’", "")
            .replace(NON_ALNUM, " ")
        for (regex in PHRASE_REGEXES) text = regex.replace(text, " ")
        return text.split(" ").filter { it.isNotBlank() && it !in EDITION_WORDS }
    }

    private fun key(title: String) = title.trim().lowercase()

    fun isAndroidOnly(game: GameResult): Boolean {
        val platforms = game.platforms.map { it.lowercase() }
        return platforms.isNotEmpty() && platforms.all { it == "android" }
    }
}
