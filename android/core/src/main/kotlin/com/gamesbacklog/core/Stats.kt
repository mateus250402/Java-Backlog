package com.gamesbacklog.core

import java.time.ZoneId

data class Bar(val label: String, val value: Double, val caption: String = formatCount(value))

data class BacklogStats(
    val total: Int,
    val played: Int,
    val platinumed: Int,
    val queue: Int,
    val playing: Int,
    val wishlist: Int,
    val totalHours: Double,
    val averageScore: Double?,
    val byPlatform: List<Bar>,
    val topGenres: List<Bar>,
    val finishedPerYear: List<Bar>,
    val scoreDistribution: List<Bar>,
) {
    val completionRate: Int get() = if (total - wishlist > 0) played * 100 / (total - wishlist) else 0
}

private fun formatCount(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.ROOT, "%.1f", v)

object Stats {
    fun compute(games: List<Game>, zone: ZoneId = java.time.ZoneOffset.UTC): BacklogStats {
        val owned = games.filter { !it.wishlist }
        val played = owned.filter { it.played }
        val scored = played.filter { it.score > 0 }
        val byPlatform = PLATFORMS.map { p -> Bar(p, owned.count { it.platform == p }.toDouble()) }.filter { it.value > 0 }
        val genres = played.flatMap { g -> g.genres.orEmpty().split(",").map(String::trim).filter(String::isNotEmpty) }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(8)
            .map { Bar(it.key, it.value.toDouble()) }
        val perYear = played.mapNotNull { GameFilter.finishYear(it, zone) }
            .groupingBy { it }.eachCount()
            .entries.sortedBy { it.key }.takeLast(8)
            .map { Bar(it.key.toString(), it.value.toDouble()) }
        val distribution = (0..10).map { n ->
            Bar(n.toString(), scored.count { kotlin.math.floor(it.score).toInt().coerceAtMost(10) == n }.toDouble())
        }
        return BacklogStats(
            total = games.size,
            played = played.size,
            platinumed = owned.count { it.platinumed },
            queue = owned.count { it.inQueue && !it.playing },
            playing = owned.count { it.playing },
            wishlist = games.count { it.wishlist },
            totalHours = owned.sumOf { it.hours ?: 0.0 },
            averageScore = scored.takeIf { it.isNotEmpty() }?.let { s -> s.sumOf { it.score } / s.size },
            byPlatform = byPlatform,
            topGenres = genres,
            finishedPerYear = perYear,
            scoreDistribution = distribution,
        )
    }
}
