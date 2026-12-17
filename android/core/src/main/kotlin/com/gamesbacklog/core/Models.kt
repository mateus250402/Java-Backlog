package com.gamesbacklog.core

import kotlinx.serialization.Serializable

@Serializable
data class Game(
    val id: Long = 0,
    val title: String,
    val coverUrl: String? = null,
    val score: Double = 0.0,
    val platform: String = "PC",
    val played: Boolean = false,
    val platinumed: Boolean = false,
    val genres: String? = null,
    val themes: String? = null,
    val scoreDetails: String? = null,
    val playing: Boolean = false,
    /** Epoch millis of when the game was finished. */
    val finishedAt: Long? = null,
    val hours: Double? = null,
    /** Epoch millis of when the game was added. */
    val addedAt: Long? = null,
    val wishlist: Boolean = false,
    /** IGDB id of the matched game; 0 = looked up, no match; null = not looked up yet. */
    val igdbId: Long? = null,
    /** IGDB "time to beat" (main story, normal pace) in hours; 0.0 = IGDB has no data. */
    val timeToBeat: Double? = null,
    /** IGDB first release date, epoch seconds; [NO_RELEASE_DATE] = IGDB has no date. */
    val releaseDate: Long? = null,
    /** IGDB franchise and series names, joined by [Franchises.SEP]; "" = IGDB has none; null = not looked up yet. */
    val franchise: String? = null,
    /** "Abandonado": played but dropped (always with [played] true). */
    val dropped: Boolean = false,
) {
    /** In the "to play" queue: not finished, not just wished for. */
    val inQueue: Boolean get() = !played
}

data class GameResult(
    val name: String,
    val platforms: List<String> = emptyList(),
    val year: Int? = null,
    val coverUrl: String? = null,
    val genres: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
    val summary: String? = null,
    /** Epoch seconds. */
    val releaseDate: Long? = null,
    /** IGDB critics score, 0–100. */
    val criticRating: Double? = null,
    val criticCount: Int? = null,
    /** IGDB players score, 0–100. */
    val userRating: Double? = null,
    val userCount: Int? = null,
    /** IGDB id, when known. */
    val id: Long? = null,
    /** IGDB combined critics + players score, 0–100. */
    val totalRating: Double? = null,
    val totalRatingCount: Int? = null,
    /** Why this game was recommended, shown on the card. */
    val reason: String? = null,
)

data class StatEntry(val name: String, val count: Int, val scoreSum: Double)

data class WeightedEntry(val name: String, val weight: Double)

const val NO_RELEASE_DATE = -1L

const val RETRO = "Retro"

val PLATFORMS = listOf("PC", "PlayStation", "Xbox", "Nintendo", RETRO)
