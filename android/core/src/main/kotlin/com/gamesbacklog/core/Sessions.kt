package com.gamesbacklog.core

import kotlinx.serialization.Serializable

/** One "joguei hoje": [day] is the local epoch day (LocalDate.toEpochDay), [minutes] how long. */
data class PlaySession(
    val id: Long = 0,
    val gameId: Long,
    val day: Long,
    val minutes: Int,
)

/**
 * Session in a backup file, since ids change between devices: tied to the game by IGDB id and year when known
 * (same-titled games, like God of War 2005 and 2018), else by title (older backups).
 */
@Serializable
data class BackupSession(
    val title: String,
    val day: Long,
    val minutes: Int,
    val igdbId: Long? = null,
    val year: Int? = null,
) {
    val ref: GameRef get() = GameRef(title, igdbId?.takeIf { it > 0 }, year)

    companion object {
        fun of(game: Game, session: PlaySession): BackupSession {
            val ref = GameIdentity.ref(game)
            return BackupSession(ref.title, session.day, session.minutes, ref.igdbId, ref.year)
        }
    }
}

data class ActivitySummary(
    /** Minutes played per day, keyed by epoch day. */
    val minutesByDay: Map<Long, Int>,
    val totalMinutes: Int,
    val daysPlayed: Int,
    /** Consecutive days with a session up to today (or yesterday, so the streak survives until tonight). */
    val currentStreak: Int,
    val longestStreak: Int,
    /** Minutes in the last 30 days, today included. */
    val last30Minutes: Int,
)

object Sessions {
    /** Durations offered in the sheet and in the reminder notification. */
    val QUICK_MINUTES = listOf(30, 60, 90, 120, 180)

    /** Totals offered for "Últimos 7 dias" (spread over the days). */
    val QUICK_WEEK_MINUTES = listOf(120, 300, 600, 900)

    /**
     * "Joguei umas 5 h esta semana": splits [totalMinutes] over the [days] ending at [today], in 5-minute
     * steps, the leftover going to the most recent days. Days that would get nothing are skipped.
     */
    fun spread(totalMinutes: Int, today: Long, days: Int = 7): List<Pair<Long, Int>> {
        if (totalMinutes <= 0 || days <= 0) return emptyList()
        val units = (totalMinutes + 4) / 5
        val base = units / days
        val extra = units % days
        return (0 until days).mapNotNull { i ->
            val day = today - (days - 1 - i)
            val u = base + if (i >= days - extra) 1 else 0
            if (u == 0) null else day to u * 5
        }
    }

    /** Minutes for a stopwatch run: rounded to the nearest minute, at most a day. */
    fun timerMinutes(startedAt: Long, now: Long): Int =
        (((now - startedAt).coerceAtLeast(0) + 30_000) / 60_000).toInt().coerceAtMost(24 * 60)

    fun summary(sessions: List<PlaySession>, today: Long): ActivitySummary {
        val byDay = sessions.groupBy { it.day }.mapValues { (_, list) -> list.sumOf { it.minutes } }
        val days = byDay.keys.sorted()
        var longest = 0
        var run = 0
        var prev: Long? = null
        for (d in days) {
            run = if (prev != null && d == prev + 1) run + 1 else 1
            longest = maxOf(longest, run)
            prev = d
        }
        var current = 0
        var cursor = if (today in byDay) today else today - 1
        while (cursor in byDay) {
            current++
            cursor--
        }
        return ActivitySummary(
            minutesByDay = byDay,
            totalMinutes = byDay.values.sum(),
            daysPlayed = byDay.size,
            currentStreak = current,
            longestStreak = longest,
            last30Minutes = byDay.filterKeys { it in (today - 29)..today }.values.sum(),
        )
    }

    /** 0 (no play) to 4 (most), relative to the busiest day, for the heatmap colors. */
    fun level(minutes: Int, max: Int): Int = when {
        minutes <= 0 -> 0
        max <= 0 -> 1
        else -> ((minutes * 4 + max - 1) / max).coerceIn(1, 4)
    }

    /** New total hours of a game after adding (or removing, with negative minutes) a session. */
    fun addHours(hours: Double?, minutes: Int): Double? {
        val total = (hours ?: 0.0) + minutes / 60.0
        val rounded = Math.round(total * 100) / 100.0
        return if (rounded <= 0.0) (if (hours == null) null else 0.0) else rounded
    }

    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m"
        }
    }

    /** Sessions from a backup matched to this backlog's games (IGDB id, else title and year); skips ones already stored. */
    fun restore(backup: List<BackupSession>, games: List<Game>, existing: List<PlaySession>): List<PlaySession> {
        val index = GameIdentity.Index(games)
        val seen = existing.map { Triple(it.gameId, it.day, it.minutes) }.toMutableSet()
        return backup.mapNotNull { s ->
            val game = index.find(s.ref).firstOrNull() ?: return@mapNotNull null
            if (!seen.add(Triple(game.id, s.day, s.minutes))) return@mapNotNull null
            PlaySession(gameId = game.id, day = s.day, minutes = s.minutes)
        }
    }
}
