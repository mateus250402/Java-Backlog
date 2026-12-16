package com.gamesbacklog.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Release info of a game that is not out yet.
 * [date] is IGDB's first_release_date (epoch seconds, UTC), null when IGDB has none (TBA).
 * [exact] is true only when the day is known: "2027" or "Q1 2027" are stored by IGDB as the last day of the period.
 */
@Serializable
data class Release(
    val igdbId: Long,
    val date: Long? = null,
    val exact: Boolean = false,
    /** Period shown when the day is not known, already in Portuguese: "2027", "1º tri. 2027", "mar. 2027". */
    val label: String? = null,
)

object Releases {

    private val json = Json { ignoreUnknownKeys = true }

    /** Release data of these IGDB games. */
    fun query(ids: Collection<Long>): String =
        "fields id, first_release_date, release_dates.date, release_dates.human; where id = (${ids.joinToString(",")}); limit 500;"

    fun parse(body: String): List<Release> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyList()
        return root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val first = obj["first_release_date"]?.jsonPrimitive?.longOrNull
            val dates = (obj["release_dates"] as? JsonArray).orEmpty().mapNotNull { d ->
                val o = d as? JsonObject ?: return@mapNotNull null
                o["date"]?.jsonPrimitive?.longOrNull to o["human"]?.jsonPrimitive?.contentOrNull
            }
            // The release entry behind first_release_date tells how precise it is.
            val human = dates.firstOrNull { it.first == first && it.second != null }?.second
                ?: dates.filter { it.first == null }.firstNotNullOfOrNull { it.second }
            fromHuman(id, first, human)
        }
    }

    private val DAY = Regex("""^[A-Za-z]{3} \d{1,2}, \d{4}$""")
    private val MONTH = Regex("""^([A-Za-z]{3}) (\d{4})$""")
    private val QUARTER = Regex("""^Q([1-4]) (\d{4})$""")
    private val YEAR = Regex("""^\d{4}$""")
    private val MONTHS = mapOf(
        "Jan" to "jan.", "Feb" to "fev.", "Mar" to "mar.", "Apr" to "abr.", "May" to "maio", "Jun" to "jun.",
        "Jul" to "jul.", "Aug" to "ago.", "Sep" to "set.", "Oct" to "out.", "Nov" to "nov.", "Dec" to "dez.",
    )

    internal fun fromHuman(id: Long, date: Long?, human: String?): Release {
        val h = human?.trim().orEmpty()
        if (date == null) return Release(id, null, false, null)
        if (h.isEmpty() || DAY.matches(h)) return Release(id, date, true, null)
        MONTH.matchEntire(h)?.let { m -> return Release(id, date, false, "${MONTHS[m.groupValues[1]] ?: m.groupValues[1]} ${m.groupValues[2]}") }
        QUARTER.matchEntire(h)?.let { m -> return Release(id, date, false, "${m.groupValues[1]}º tri. ${m.groupValues[2]}") }
        if (YEAR.matches(h)) return Release(id, date, false, h)
        // "TBD" and anything unknown: keep the year from the date as a rough hint.
        return Release(id, date, false, LocalDate.ofInstant(Instant.ofEpochSecond(date), ZoneOffset.UTC).year.toString())
    }

    /** Release day (UTC, as IGDB stores it). */
    fun day(release: Release): LocalDate? =
        release.date?.let { LocalDate.ofInstant(Instant.ofEpochSecond(it), ZoneOffset.UTC) }

    /** Days from [today] to the release; null when the day is unknown. */
    fun daysUntil(release: Release, today: LocalDate): Long? =
        if (release.exact) day(release)?.let { ChronoUnit.DAYS.between(today, it) } else null

    /** Still to come (or out today), counting an unknown date as to come. */
    fun isUpcoming(release: Release, today: LocalDate): Boolean {
        val d = day(release) ?: return true
        return !d.isBefore(today)
    }

    /** Short countdown for a card: "Hoje", "Amanhã", "Faltam 23 dias", "Previsto: 2027", "Sem data". */
    fun countdown(release: Release, today: LocalDate): String {
        val days = daysUntil(release, today)
        return when {
            days == null -> release.label?.let { "Previsto: $it" } ?: "Sem data"
            days <= 0L -> "Lança hoje"
            days == 1L -> "Lança amanhã"
            else -> "Faltam $days dias"
        }
    }

    /**
     * Compact countdown to the nearest exact release, for the calendar icon: "12D", "3M", "1Y", "Hoje".
     * Null when no awaited game has an exact date.
     */
    fun badge(releases: List<Release>, today: LocalDate): String? = next(releases, today)?.let { short(it, today) }

    /** The nearest awaited release with an exact day (today included). */
    fun next(releases: List<Release>, today: LocalDate): Release? =
        releases.filter { (daysUntil(it, today) ?: -1) >= 0 }.minByOrNull { daysUntil(it, today)!! }

    /** "12D", "3M", "1Y", "Hoje"; null without an exact day. */
    fun short(release: Release, today: LocalDate): String? {
        val days = daysUntil(release, today)?.takeIf { it >= 0 } ?: return null
        return when {
            days == 0L -> "Hoje"
            days < 31 -> "${days}D"
            days < 365 -> "${days / 30}M"
            else -> "${days / 365}Y"
        }
    }

    /** Full date in Portuguese: "19 nov. 2026"; the period when the day is unknown. */
    fun dateLabel(release: Release): String {
        val d = day(release) ?: return "Sem data anunciada"
        if (!release.exact) return release.label ?: d.year.toString()
        val month = MONTHS.values.toList()[d.monthValue - 1]
        return "${d.dayOfMonth} $month ${d.year}"
    }

    /** Upcoming first by date (exact dates before periods ending the same day), unknown dates last. */
    fun sorted(releases: List<Release>): List<Release> =
        releases.sortedWith(compareBy<Release>({ it.date == null }, { it.date ?: Long.MAX_VALUE }, { !it.exact }))

    /** Games whose exact release day is [today] and that were not announced yet. */
    fun dueToday(releases: List<Release>, today: LocalDate, notified: Set<Long>): List<Release> =
        releases.filter { it.exact && it.igdbId !in notified && day(it) == today }
}

/** A game not out yet, from IGDB, with how many people follow it ([hypes]: IGDB follows before launch). */
data class UpcomingGame(val game: GameResult, val release: Release, val hypes: Int)

/** The most awaited games, for the "Em breve" tab: everyone's, not only the user's. */
object PopularReleases {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Unreleased games (future or unknown date) with at least [minHypes] followers, most followed first.
     * Editions (version_parent) and DLCs (parent_game) are left out.
     */
    fun query(nowEpoch: Long, minHypes: Int = 3, limit: Int = 60): String =
        "fields id, name, platforms.name, first_release_date, cover.url, genres.name, themes.name, summary, hypes, " +
            "release_dates.date, release_dates.human; " +
            "where (first_release_date > $nowEpoch | first_release_date = null) & hypes >= $minHypes" +
            " & version_parent = null & parent_game = null; sort hypes desc; limit $limit;"

    /** Parses a [query] response, keeping only games still to come on [today], most followed first. */
    fun parse(body: String, today: LocalDate): List<UpcomingGame> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyList()
        val hypes = root.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            id to (obj["hypes"]?.jsonPrimitive?.longOrNull?.toInt() ?: 0)
        }.toMap()
        val releases = Releases.parse(body).associateBy { it.igdbId }
        return IgdbQueries.parse(body).mapNotNull { game ->
            val id = game.id ?: return@mapNotNull null
            val release = releases[id] ?: return@mapNotNull null
            if (!Releases.isUpcoming(release, today)) return@mapNotNull null
            UpcomingGame(game, release, hypes[id] ?: 0)
        }.distinctBy { it.game.id }.sortedByDescending { it.hypes }
    }

    /** "1,2 mil" style follower count. */
    fun hypesLabel(hypes: Int): String = when {
        hypes >= 1000 -> String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f mil", hypes / 1000.0).replace(",0 mil", " mil")
        else -> hypes.toString()
    }
}

/** What the app keeps about releases between runs (releases.json). */
@Serializable
data class ReleaseState(
    val releases: List<Release> = emptyList(),
    /** IGDB ids already notified on their release day. */
    val notified: Set<Long> = emptySet(),
    val refreshedAt: Long = 0,
    val askedPermission: Boolean = false,
) {
    fun encode(): String = codec.encodeToString(serializer(), this)

    companion object {
        private val codec = Json { ignoreUnknownKeys = true }

        fun decode(text: String): ReleaseState =
            runCatching { codec.decodeFromString(serializer(), text) }.getOrDefault(ReleaseState())
    }
}
