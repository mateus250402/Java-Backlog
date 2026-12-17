package com.gamesbacklog.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One earned trophy, with what the timeline and the retrospective need. */
data class TrophyEvent(
    val gameId: Long,
    /** Epoch millis of when it was earned. */
    val at: Long,
    val type: TrophyType?,
    val name: String,
    val rarity: Double? = null,
    val iconUrl: String? = null,
)

/** A game on the timeline: when it was played, from the trophies, sessions, photos and finish date. */
data class TimelineEntry(
    val game: Game,
    val start: LocalDate?,
    val end: LocalDate?,
    /** Trophies earned in this game, all time. */
    val trophies: Int,
    val platinumAt: LocalDate?,
)

data class TimelineYear(val year: Int, val entries: List<TimelineEntry>)

data class Timeline(val years: List<TimelineYear>, val undated: List<Game>)

/** The "Retrospectiva" of one year, Wrapped style. */
data class Wrapped(
    val year: Int,
    val games: List<Game>,
    val finished: List<Game>,
    val trophies: Int,
    val byType: Map<TrophyType, Int>,
    val platinums: List<Pair<Game, LocalDate>>,
    val rarest: Pair<TrophyEvent, Game>?,
    val minutes: Int,
    /** The game with the most activity in the year (trophies, then session time). */
    val topGame: Game?,
    val topGameTrophies: Int,
    val bestRated: Game?,
    val topGenre: String?,
    val topPlatform: String?,
    /** Activity (trophies + sessions) per month, January first. */
    val months: List<Int>,
    val first: Pair<Game, LocalDate>?,
    val last: Pair<Game, LocalDate>?,
) {
    val busiestMonth: Int? get() = months.withIndex().filter { it.value > 0 }.maxByOrNull { it.value }?.index?.plus(1)
    val empty: Boolean get() = games.isEmpty()
}

/**
 * Your life as a player, rebuilt from what the app already knows: trophy dates (PSN and Steam keep
 * the real day), play sessions, diary photos and the finish date of each game.
 */
object Chronicle {

    private fun day(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** Every dated activity of each game. */
    private fun activity(
        games: List<Game>,
        trophies: List<TrophyEvent>,
        sessions: List<PlaySession>,
        photos: List<Pair<Long, Long>>,
        zone: ZoneId,
    ): Map<Long, List<LocalDate>> {
        val ids = games.map { it.id }.toSet()
        val out = HashMap<Long, MutableList<LocalDate>>()
        fun add(id: Long, d: LocalDate) { if (id in ids) out.getOrPut(id) { mutableListOf() }.add(d) }
        trophies.forEach { add(it.gameId, day(it.at, zone)) }
        sessions.forEach { add(it.gameId, LocalDate.ofEpochDay(it.day)) }
        photos.forEach { (id, at) -> add(id, day(at, zone)) }
        // The finish date is set to "today" whenever a status changes in the app (and on imports), so it
        // usually says when the game was marked, not played. Trophy dates are the real thing: the finish
        // date only counts for games without any trophy date.
        val withTrophies = trophies.map { it.gameId }.toSet()
        games.filter { it.id !in withTrophies }.forEach { g ->
            g.finishedAt?.let { add(g.id, Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }
        }
        return out
    }

    /** Played and in-progress games by year (newest first); a game goes to the year it was last played. */
    fun timeline(
        games: List<Game>,
        trophies: List<TrophyEvent>,
        sessions: List<PlaySession> = emptyList(),
        photos: List<Pair<Long, Long>> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Timeline {
        val relevant = games.filter { it.played || it.playing }
        val acts = activity(relevant, trophies, sessions, photos, zone)
        val trophiesBy = trophies.groupBy { it.gameId }
        val entries = relevant.mapNotNull { g ->
            val days = acts[g.id].orEmpty()
            if (days.isEmpty()) return@mapNotNull null
            val earned = trophiesBy[g.id].orEmpty()
            TimelineEntry(
                game = g,
                start = days.min(),
                end = days.max(),
                trophies = earned.size,
                platinumAt = earned.firstOrNull { it.type == TrophyType.PLATINUM }?.let { day(it.at, zone) },
            )
        }
        val years = entries.groupBy { it.end!!.year }
            .map { (year, list) -> TimelineYear(year, list.sortedByDescending { it.end }) }
            .sortedByDescending { it.year }
        val dated = entries.map { it.game.id }.toSet()
        return Timeline(years, relevant.filter { it.id !in dated }.sortedBy { it.title.lowercase() })
    }

    /** Years that have something to tell, newest first. */
    fun years(
        games: List<Game>,
        trophies: List<TrophyEvent>,
        sessions: List<PlaySession> = emptyList(),
        photos: List<Pair<Long, Long>> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Int> = activity(games, trophies, sessions, photos, zone).values.flatten().map { it.year }.distinct().sortedDescending()

    fun wrapped(
        year: Int,
        games: List<Game>,
        trophies: List<TrophyEvent>,
        sessions: List<PlaySession> = emptyList(),
        photos: List<Pair<Long, Long>> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Wrapped {
        val byId = games.associateBy { it.id }
        val yearTrophies = trophies.filter { it.gameId in byId && day(it.at, zone).year == year }
        val yearSessions = sessions.filter { it.gameId in byId && LocalDate.ofEpochDay(it.day).year == year }
        val all = activity(games, trophies, sessions, photos, zone)
        val acts = all.mapValues { (_, d) -> d.filter { it.year == year } }.filterValues { it.isNotEmpty() }
        val played = acts.keys.mapNotNull { byId[it] }
        // Finished that year: played (not dropped, not in progress) and last played in that year.
        val finished = played.filter { g -> g.played && !g.dropped && !g.playing && all[g.id]?.max()?.year == year }
        val platinums = yearTrophies.filter { it.type == TrophyType.PLATINUM }.sortedBy { it.at }
            .mapNotNull { t -> byId[t.gameId]?.let { it to day(t.at, zone) } }
        val rarest = yearTrophies.filter { it.rarity != null && it.type != TrophyType.PLATINUM }.minByOrNull { it.rarity!! }
            ?.let { t -> byId[t.gameId]?.let { t to it } }
        val trophyCount = yearTrophies.groupingBy { it.gameId }.eachCount()
        val minutesBy = yearSessions.groupBy { it.gameId }.mapValues { (_, s) -> s.sumOf { it.minutes } }
        val top = played.maxWithOrNull(compareBy<Game>({ trophyCount[it.id] ?: 0 }, { minutesBy[it.id] ?: 0 }))
            ?.takeIf { (trophyCount[it.id] ?: 0) > 0 || (minutesBy[it.id] ?: 0) > 0 }
        val months = IntArray(12)
        yearTrophies.forEach { months[day(it.at, zone).monthValue - 1]++ }
        yearSessions.forEach { months[LocalDate.ofEpochDay(it.day).monthValue - 1]++ }
        val genre = played.flatMap { g -> g.genres.orEmpty().split(",").map(String::trim).filter(String::isNotEmpty) }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        val platform = played.groupingBy { it.platform }.eachCount().maxByOrNull { it.value }?.key
        val firstLast = acts.map { (id, d) -> byId[id]!! to d.min() } to acts.map { (id, d) -> byId[id]!! to d.max() }
        return Wrapped(
            year = year,
            games = played.sortedBy { acts[it.id]!!.min() },
            finished = finished,
            trophies = yearTrophies.size,
            byType = yearTrophies.mapNotNull { it.type }.groupingBy { it }.eachCount(),
            platinums = platinums,
            rarest = rarest,
            minutes = yearSessions.sumOf { it.minutes },
            topGame = top,
            topGameTrophies = top?.let { trophyCount[it.id] } ?: 0,
            bestRated = played.filter { it.score > 0 }.maxByOrNull { it.score },
            topGenre = genre,
            topPlatform = platform,
            months = months.toList(),
            first = firstLast.first.minByOrNull { it.second },
            last = firstLast.second.maxByOrNull { it.second },
        )
    }
}

/** How hard a platinum (or a 100%) is, from how many players have it. */
enum class PlatinumDifficulty(val label: String, val emoji: String) {
    EASY("Fácil", "🟢"), MEDIUM("Média", "🟡"), HARD("Difícil", "🟠"), VERY_HARD("Muito difícil", "🔴");

    companion object {
        /** [rarity] is the share of players (0..100) with the platinum, or with the rarest trophy when there is no platinum. */
        fun of(rarity: Double?): PlatinumDifficulty? = when {
            rarity == null -> null
            rarity >= 30 -> EASY
            rarity >= 10 -> MEDIUM
            rarity >= 3 -> HARD
            else -> VERY_HARD
        }
    }
}

/** A game that can still be platinumed (or 100%-ed), with what is known about how hard and long it is. */
data class PlatinumCandidate(
    val game: Game,
    /** Share of players with the platinum; for lists without one, of the rarest trophy. */
    val rarity: Double?,
    val earned: Int,
    val total: Int,
    /** IGDB "completionist" time, in hours. */
    val hoursToComplete: Double?,
) {
    val difficulty: PlatinumDifficulty? get() = PlatinumDifficulty.of(rarity)
    val percent: Int get() = if (total == 0) 0 else earned * 100 / total

    /** Hours left, guessed from the completionist time and the share of trophies already earned. */
    val hoursLeft: Double? get() = hoursToComplete?.let { it * (1 - percent / 100.0) }
}

enum class PlatinumSort(val label: String) { EASIEST("Mais fáceis"), FASTEST("Mais rápidas"), CLOSEST("Mais perto") }

object PlatinumHunt {
    fun sort(list: List<PlatinumCandidate>, by: PlatinumSort): List<PlatinumCandidate> = when (by) {
        PlatinumSort.EASIEST -> list.sortedWith(compareByDescending<PlatinumCandidate> { it.rarity ?: -1.0 }.thenBy { it.hoursLeft ?: Double.MAX_VALUE })
        PlatinumSort.FASTEST -> list.sortedWith(compareBy<PlatinumCandidate> { it.hoursLeft ?: Double.MAX_VALUE }.thenByDescending { it.rarity ?: -1.0 })
        PlatinumSort.CLOSEST -> list.sortedWith(compareByDescending<PlatinumCandidate> { it.percent }.thenByDescending { it.rarity ?: -1.0 })
    }
}
