package com.gamesbacklog.core

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

enum class NewsKind { NEWS, TRAILER }

data class NewsSource(val name: String, val url: String, val kind: NewsKind)

data class NewsItem(
    val title: String,
    val link: String,
    val source: String,
    val kind: NewsKind,
    /** Epoch millis; 0 when the feed gave no date. */
    val publishedAt: Long,
    val imageUrl: String?,
    val summary: String,
    /** The feed's own tags (RSS <category>), when it gives any. */
    val categories: List<String> = emptyList(),
)

/** A news item tied to the backlog names it mentions. */
data class MatchedNews(val item: NewsItem, val matches: List<String>)

/**
 * News and trailers about the games and franchises in the backlog, from public RSS/Atom feeds
 * (sites and official YouTube channels), with no account or key. A feed that fails is skipped.
 */
object News {
    val SOURCES = listOf(
        NewsSource("PlayStation Blog", "https://blog.br.playstation.com/feed/", NewsKind.NEWS),
        NewsSource("Voxel", "https://rss.tecmundo.com.br/feed", NewsKind.NEWS),
        NewsSource("IGN", "https://www.ign.com/rss/v2/articles/feed", NewsKind.NEWS),
        NewsSource("GameSpot", "https://www.gamespot.com/feeds/news/", NewsKind.NEWS),
        NewsSource("Eurogamer", "https://www.eurogamer.net/feed/news", NewsKind.NEWS),
        NewsSource("PC Gamer", "https://www.pcgamer.com/feeds/articletype/news/", NewsKind.NEWS),
        NewsSource("Gematsu", "https://www.gematsu.com/feed", NewsKind.NEWS),
        NewsSource("Xbox Wire", "https://news.xbox.com/en-us/feed/", NewsKind.NEWS),
        NewsSource("PlayStation", "https://www.youtube.com/feeds/videos.xml?channel_id=UC-2Y8dQb0S6DtpxNgAKoJKA", NewsKind.TRAILER),
        NewsSource("IGN", "https://www.youtube.com/feeds/videos.xml?channel_id=UCKy1dAqELo0zrOtPkf0eTMw", NewsKind.TRAILER),
        NewsSource("Xbox", "https://www.youtube.com/feeds/videos.xml?channel_id=UCjBp_7RuDBUYbd1LegWEJ8g", NewsKind.TRAILER),
        NewsSource("Nintendo", "https://www.youtube.com/feeds/videos.xml?channel_id=UCGIY_O-8vW4rfX98KlMkvRg", NewsKind.TRAILER),
        NewsSource("GameSpot Trailers", "https://www.youtube.com/feeds/videos.xml?channel_id=UCbu2SsF-Or3Rsn3NxqODImw", NewsKind.TRAILER),
        NewsSource("IGN Vídeos", "https://www.ign.com/rss/v2/videos/feed", NewsKind.TRAILER),
    )

    /** Downloads every source (in parallel threads); failures give an empty list for that source. */
    fun fetchAll(sources: List<NewsSource> = SOURCES): List<NewsItem> {
        val results = arrayOfNulls<List<NewsItem>>(sources.size)
        val threads = sources.mapIndexed { i, s ->
            Thread { results[i] = runCatching { parse(get(s.url), s) }.getOrDefault(emptyList()) }.apply { start() }
        }
        threads.forEach { it.join(40_000) }
        return results.filterNotNull().flatten()
    }

    // ---- matching ----

    private val stopTitles = setOf("inside", "control", "prey", "doom", "limbo", "journey", "abzu", "rime", "gris", "tunic", "celeste", "hades")

    private fun norm(s: String): String =
        " " + FormatUtil.removeAccents(s).lowercase().replace(Regex("[^a-z0-9]+"), " ").trim() + " "

    /** Names worth looking for: full titles, their base before a subtitle, and franchises. Short or generic words are left out. */
    fun keywords(games: List<Game>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        fun add(display: String) {
            val k = norm(display).trim()
            if (k.length < 4) return
            val words = k.split(' ')
            // A one-word name only counts when it is long and not a common word ("Inside", "Control").
            if (words.size == 1 && (k.length < 6 || k in stopTitles)) return
            out.putIfAbsent(k, display.trim())
        }
        games.forEach { g ->
            add(g.title)
            add(Franchises.titleBase(g.title))
            Franchises.names(g).forEach(::add)
        }
        return out
    }

    // Film and TV words: IGN, GameSpot and others also cover movies and series ("Avengers: Doomsday review #Movies").
    private val screenTerms = listOf(
        "movie", "movies", "film", "films", "box office", "tv series", "tv show", "tv shows", "live action",
        "episode", "episodes", "showrunner", "netflix", "hbo", "hbo max", "disney plus", "prime video", "apple tv",
        "paramount", "peacock", "crunchyroll", "mcu", "marvel studios", "dc studios", "dceu", "cinema", "theaters", "theatres",
        "filme", "filmes", "serie", "series de tv", "bilheteria", "episodio", "episodios", "streaming", "anime", "oscar", "oscars",
    ).map { " $it " }
    // Words that say the item is about a game even if it also names a film or a show.
    private val gameTerms = listOf(
        "game", "games", "gaming", "gameplay", "jogo", "jogos", "videogame", "ps5", "ps4", "playstation", "xbox", "switch",
        "nintendo", "steam", "pc", "dlc", "gamer", "console", "consoles", "trailer de lancamento", "launch trailer", "speedrun",
    ).map { " $it " }

    /** True for a film or TV item: a screen word in the title, summary or tags, and no game word in the title. */
    fun isOffTopic(item: NewsItem): Boolean {
        val title = norm(item.title)
        val text = norm(item.title + " " + item.summary.take(400) + " " + item.categories.joinToString(" "))
        if (screenTerms.none { text.contains(it) }) return false
        return gameTerms.none { title.contains(it) }
    }

    /** Items that mention a followed name, newest first, without repeats (same link or title). Films and TV are left out. */
    fun match(items: List<NewsItem>, keywords: Map<String, String>): List<MatchedNews> {
        val seen = HashSet<String>()
        return items
            .sortedByDescending { it.publishedAt }
            .mapNotNull { item ->
                if (isOffTopic(item)) return@mapNotNull null
                val text = norm(item.title + " " + item.summary.take(400))
                val hits = keywords.filterKeys { text.contains(" $it ") }.values.distinct()
                if (hits.isEmpty()) return@mapNotNull null
                val key = norm(item.title).trim()
                if (!seen.add(item.link) || !seen.add(key)) return@mapNotNull null
                // Keep the most specific names: "Elden Ring Nightreign" hides "Elden Ring".
                val specific = hits.filter { h -> hits.none { o -> o != h && norm(o).contains(norm(h)) } }
                MatchedNews(item, specific)
            }
    }

    // ---- parsing ----

    fun parse(xml: String, source: NewsSource): List<NewsItem> = parse(xml.trim().toByteArray(Charsets.UTF_8), source)

    fun parse(xml: ByteArray, source: NewsSource): List<NewsItem> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(trimStart(xml)))
        val root = doc.documentElement
        val entries = children(root, "entry").ifEmpty { children(root, "channel").flatMap { children(it, "item") } }
        return entries.mapNotNull { e ->
            val title = text(e, "title")?.let(::clean) ?: return@mapNotNull null
            val link = children(e, "link").firstNotNullOfOrNull { l ->
                l.getAttribute("href").takeIf { it.isNotBlank() && (l.getAttribute("rel").isBlank() || l.getAttribute("rel") == "alternate") }
                    ?: l.textContent?.trim()?.takeIf { it.startsWith("http") }
            } ?: return@mapNotNull null
            val date = (text(e, "pubDate") ?: text(e, "published") ?: text(e, "updated") ?: text(e, "date"))?.let(::parseDate) ?: 0L
            val rawSummary = text(e, "description") ?: text(e, "summary") ?: descendants(e, "description").firstOrNull()?.textContent ?: ""
            val encoded = text(e, "encoded").orEmpty()
            NewsItem(
                title = title,
                link = link,
                source = source.name,
                kind = source.kind,
                publishedAt = date,
                imageUrl = image(e, rawSummary + encoded),
                summary = clean(rawSummary).take(300),
                categories = children(e, "category").mapNotNull { it.textContent?.trim()?.takeIf(String::isNotEmpty) },
            )
        }
    }

    private fun image(e: Element, html: String): String? {
        descendants(e, "thumbnail").firstNotNullOfOrNull { it.getAttribute("url").takeIf(String::isNotBlank) }?.let { return it }
        descendants(e, "content").firstNotNullOfOrNull { c ->
            c.getAttribute("url").takeIf { it.isNotBlank() && (c.getAttribute("medium") == "image" || c.getAttribute("type").startsWith("image")) }
        }?.let { return it }
        children(e, "enclosure").firstNotNullOfOrNull { c -> c.getAttribute("url").takeIf { c.getAttribute("type").startsWith("image") } }?.let { return it }
        return Regex("""<img\b[^>]*?(?:data-src|src)="(https?://[^"]+)"""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
    }

    private fun children(e: Element, local: String): List<Element> {
        val out = ArrayList<Element>()
        var n = e.firstChild
        while (n != null) {
            if (n is Element && (n.localName ?: n.nodeName.substringAfter(':')) == local) out += n
            n = n.nextSibling
        }
        return out
    }

    private fun descendants(e: Element, local: String): List<Element> {
        val list = e.getElementsByTagNameNS("*", local)
        return (0 until list.length).mapNotNull { list.item(it) as? Element }
    }

    private fun text(e: Element, local: String): String? = children(e, local).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }

    private fun clean(html: String): String =
        html.replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
            .replace("&#8217;", "’").replace("&#8216;", "‘").replace("&#8220;", "“").replace("&#8221;", "”")
            .replace("&#8211;", "–").replace("&#8212;", "—").replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
            .replace(Regex("\\s+"), " ").trim()

    fun parseDate(s: String): Long? {
        val t = s.trim()
        runCatching { return ZonedDateTime.parse(t, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        runCatching { return OffsetDateTime.parse(t).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(t, DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)).toInstant().toEpochMilli() }
        return null
    }

    /** Drops a BOM and blank space before the XML declaration, which the parser refuses. */
    private fun trimStart(b: ByteArray): ByteArray {
        var i = 0
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) i = 3
        while (i < b.size && b[i].toInt().toChar().isWhitespace()) i++
        return if (i == 0) b else b.copyOfRange(i, b.size)
    }

    private fun get(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")
            conn.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
