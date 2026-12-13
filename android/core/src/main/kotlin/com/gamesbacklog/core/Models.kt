package com.gamesbacklog.core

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
)

data class GameResult(
    val name: String,
    val platforms: List<String> = emptyList(),
    val year: Int? = null,
    val coverUrl: String? = null,
    val genres: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
)

data class StatEntry(val name: String, val count: Int, val scoreSum: Double)

data class WeightedEntry(val name: String, val weight: Double)

val PLATFORMS = listOf("PC", "PlayStation", "Xbox", "Nintendo")
