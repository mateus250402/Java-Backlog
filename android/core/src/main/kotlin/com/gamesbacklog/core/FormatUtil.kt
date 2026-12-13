package com.gamesbacklog.core

import java.text.Normalizer

object FormatUtil {

    private val MARKS = Regex("\\p{Mn}+")

    fun removeAccents(text: String): String =
        MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")

    fun timestampToYear(timestamp: Long): Int = (1970 + timestamp / (365L * 24 * 60 * 60)).toInt()
}
