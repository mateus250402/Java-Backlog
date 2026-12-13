package com.gamesbacklog.core

import kotlin.math.roundToInt

data class Criterion(val id: String, val emoji: String, val label: String, val question: String, val weight: Int)

enum class Performance(val label: String, val emoji: String, val penalty: Double) {
    SMOOTH("Sem prejuízos", "✅", 0.0),
    MINOR("Pequenos bugs ou quedas de fps", "🟡", 0.5),
    FREQUENT("Problemas frequentes", "🟠", 1.5),
    SEVERE("Grave (crash, perda de save)", "🔴", 3.0),
}

data class DetailedScore(
    val answers: Map<String, Double?> = emptyMap(),
    val performance: Performance = Performance.SMOOTH,
) {
    val average: Double?
        get() {
            val answered = CRITERIA.mapNotNull { c -> answers[c.id]?.let { c to it } }
            if (answered.isEmpty()) return null
            val totalWeight = answered.sumOf { it.first.weight }
            return answered.sumOf { (c, v) -> c.weight * v } / totalWeight
        }

    val final: Double?
        get() = average?.let { roundHalf((it - performance.penalty).coerceIn(0.0, 10.0)) }

    val isComplete: Boolean get() = CRITERIA.all { it.id in answers }

    fun answer(id: String, value: Double?) = copy(answers = answers + (id to value))

    fun serialize(): String =
        (CRITERIA.filter { it.id in answers }.map { "${it.id}=${answers[it.id]?.toString() ?: "na"}" } + "perf=${performance.name}")
            .joinToString(";")

    companion object {
        val CRITERIA = listOf(
            Criterion("gameplay", "🎮", "Jogabilidade", "Os controles e as mecânicas são bons?", 25),
            Criterion("fun", "😄", "Diversão", "Quanto você curtiu jogar?", 25),
            Criterion("story", "📖", "História", "A história e a narrativa te prenderam?", 15),
            Criterion("visual", "🎨", "Visual", "Gráficos e direção de arte agradam?", 15),
            Criterion("audio", "🎵", "Áudio", "Trilha sonora e efeitos sonoros?", 10),
            Criterion("content", "🔁", "Conteúdo", "Duração, extras e vontade de rejogar?", 10),
        )

        fun roundHalf(value: Double): Double = (value * 2).roundToInt() / 2.0

        fun parse(raw: String?): DetailedScore? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(";").mapNotNull { p -> p.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            val answers = CRITERIA.filter { it.id in parts }.associate { c -> c.id to parts[c.id]?.toDoubleOrNull() }
            val perf = parts["perf"]?.let { name -> Performance.entries.firstOrNull { it.name == name } } ?: Performance.SMOOTH
            return DetailedScore(answers, perf)
        }
    }
}
