package com.gamesbacklog.core

import java.net.URLDecoder
import java.net.URLEncoder

/** A game shared between friends: the link carries the name (always) and the IGDB id (when known). */
data class SharedGame(val name: String, val igdbId: Long?, val from: String? = null)

object ShareLink {
    const val HOST = "mateus250402.github.io"
    const val PATH = "/Java-Backlog/g/"
    const val SCHEME = "gamesbacklog"

    /** https link: clickable in WhatsApp and any chat; opens the app (App Link) or the fallback page. */
    fun url(game: SharedGame): String {
        val params = buildList {
            game.igdbId?.let { add("id=$it") }
            add("n=" + enc(game.name))
            game.from?.trim()?.takeIf { it.isNotEmpty() }?.let { add("de=" + enc(it.take(40))) }
        }
        return "https://$HOST$PATH?" + params.joinToString("&")
    }

    fun message(game: SharedGame): String = "Olha esse jogo: ${game.name}\n${url(game)}"

    internal fun enc(v: String) = URLEncoder.encode(v, "UTF-8").replace("+", "%20")

    /** Accepts the https link and gamesbacklog://game?id=..&n=..; null for anything else. */
    fun parse(scheme: String?, host: String?, path: String?, query: String?): SharedGame? {
        val ok = when (scheme?.lowercase()) {
            "https", "http" -> host.equals(HOST, ignoreCase = true) && (path ?: "").trimEnd('/') == PATH.trimEnd('/')
            SCHEME -> host.equals("game", ignoreCase = true)
            else -> false
        }
        if (!ok) return null
        val params = (query ?: "").split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i) to runCatching { URLDecoder.decode(it.substring(i + 1), "UTF-8") }.getOrNull()
        }.toMap()
        val id = params["id"]?.toLongOrNull()?.takeIf { it > 0 }
        val name = params["n"]?.trim().orEmpty()
        if (name.isEmpty() && id == null) return null
        val from = params["de"]?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
        return SharedGame(name, id, from)
    }

    /** Loose title key so "Hollow Knight" matches "hollow knight" or "Hollow Knight®". */
    fun titleKey(title: String): String =
        FormatUtil.removeAccents(title).lowercase().replace(Regex("[^a-z0-9]+"), "")

}
