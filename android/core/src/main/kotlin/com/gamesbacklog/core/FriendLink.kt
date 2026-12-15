package com.gamesbacklog.core

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/** A friend's backlog received by link or QR: a summary, not a backup (no ids, dates or details). */
data class FriendBacklog(
    val from: String,
    val games: List<Game>,
    /** Games in the sender's backlog; bigger than games.size when the link had to be trimmed. */
    val total: Int,
)

/**
 * Backlog summary inside a link, with no server: the games go deflated + base64url in the URL fragment
 * (https://…/c/#payload), so the page host never sees them. Each game keeps status, score, platform,
 * IGDB cover id, title and release year (after the title, so older app versions still read the link; the year
 * tells same-titled games apart, like God of War 2005 and 2018). When the summary does not fit [maxChars], covers go first, then the least
 * important games (queue before finished, playing kept last).
 */
object FriendLink {
    const val PATH = "/Java-Backlog/c/"
    const val HOST = "compare"

    /** Link size that every chat app delivers whole. */
    const val LINK_MAX = 8000

    /** Keeps the QR code readable from a phone screen (about version 25). */
    const val QR_MAX = 1100

    private const val MAGIC = "GB1"
    private const val COVER_PREFIX = "https://images.igdb.com/igdb/image/upload/t_720p/"
    private const val MAX_INFLATED = 1 shl 20

    fun url(from: String, games: List<Game>, maxChars: Int = LINK_MAX): String {
        val base = "https://${ShareLink.HOST}$PATH#"
        return base + payload(from, games, maxChars - base.length)
    }

    fun message(from: String, url: String): String {
        val who = from.trim().ifEmpty { "um amigo" }
        return "Compare seu backlog com o de $who no Games Backlog:\n$url"
    }

    /** Payload for [games], trimmed to fit [maxChars]. */
    fun payload(from: String, games: List<Game>, maxChars: Int): String {
        val ordered = games.filter { !it.wishlist }.sortedWith(priority)
        val total = ordered.size
        encode(from, ordered, total, covers = true).let { if (it.length <= maxChars) return it }
        encode(from, ordered, total, covers = false).let { if (it.length <= maxChars) return it }
        // Largest prefix that fits, by binary search (each encode is a few ms even for 1000 games).
        var lo = 0
        var hi = ordered.size
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (encode(from, ordered.take(mid), total, covers = false).length <= maxChars) lo = mid else hi = mid - 1
        }
        return encode(from, ordered.take(lo), total, covers = false)
    }

    /** Playing, then finished by score, then the queue (newest first). */
    private val priority = compareBy<Game>(
        { if (it.playing) 0 else if (it.played) 1 else 2 },
        { -it.score },
        { -(it.addedAt ?: 0L) },
    )

    private fun encode(from: String, games: List<Game>, total: Int, covers: Boolean): String {
        val text = buildString {
            append(MAGIC).append('\t').append(total).append('\t').append(clean(from).take(40)).append('\n')
            for (g in games) {
                append(if (g.playing) 'J' else if (g.played) 'F' else 'Q')
                if (g.platinumed) append('P')
                append('\t').append((g.score * 2).toInt().coerceIn(0, 20))
                append('\t').append(PLATFORMS.indexOf(g.platform).let { if (it >= 0) it.toString() else clean(g.platform) })
                append('\t').append(if (covers) IgdbQueries.coverKey(g.coverUrl).orEmpty() else "")
                append('\t').append(clean(g.title))
                GameIdentity.year(g)?.let { append('\t').append(it) }
                append('\n')
            }
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(deflate(text.toByteArray()))
    }

    fun decode(payload: String): FriendBacklog {
        val bytes = runCatching { Base64.getUrlDecoder().decode(payload.trim().trimEnd('=')) }
            .getOrElse { throw IllegalArgumentException("Link incompleto ou inválido.") }
        val text = inflate(bytes).toString(Charsets.UTF_8)
        val lines = text.split('\n')
        val header = lines.first().split('\t')
        require(header.size >= 3 && header[0] == MAGIC) { "Esse link não é de um backlog do Games Backlog." }
        val games = lines.drop(1).mapNotNull { line ->
            val f = line.split('\t')
            if (f.size < 5 || f[4].isBlank()) return@mapNotNull null
            val status = f[0]
            val platform = f[2].toIntOrNull()?.let { PLATFORMS.getOrNull(it) } ?: f[2].ifBlank { "PC" }
            Game(
                title = f[4],
                coverUrl = f[3].takeIf { it.isNotBlank() && it.all { c -> c.isLetterOrDigit() || c == '_' } }?.let { "$COVER_PREFIX$it.jpg" },
                score = (f[1].toIntOrNull() ?: 0).coerceIn(0, 20) / 2.0,
                platform = platform,
                played = status.startsWith('F'),
                playing = status.startsWith('J'),
                platinumed = 'P' in status,
                // Links carry only the year; Jan 1st keeps GameIdentity.year() right.
                releaseDate = f.getOrNull(5)?.toIntOrNull()?.takeIf { it in 1950..2100 }?.let(GameIdentity::yearStart),
            )
        }
        return FriendBacklog(header[2], games, header[1].toIntOrNull()?.coerceAtLeast(games.size) ?: games.size)
    }

    /** Accepts https://…/c/#payload (also ?d=payload) and gamesbacklog://compare?d=payload. */
    fun parse(scheme: String?, host: String?, path: String?, query: String?, fragment: String?): FriendBacklog? {
        val ok = when (scheme?.lowercase()) {
            "https", "http" -> host.equals(ShareLink.HOST, ignoreCase = true) && (path ?: "").trimEnd('/') == PATH.trimEnd('/')
            ShareLink.SCHEME -> host.equals(HOST, ignoreCase = true)
            else -> false
        }
        if (!ok) return null
        val payload = fragment?.takeIf { it.isNotBlank() }
            ?: query?.split('&')?.firstOrNull { it.startsWith("d=") }?.substring(2)
            ?: return null
        return runCatching { decode(payload) }.getOrNull()
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater(true)
        try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
                require(out.size() <= MAX_INFLATED) { "Link grande demais." }
            }
            require(out.size() > 0) { "Link incompleto ou inválido." }
            return out.toByteArray()
        } catch (e: java.util.zip.DataFormatException) {
            throw IllegalArgumentException("Link incompleto ou inválido.")
        } finally {
            inflater.end()
        }
    }
}
