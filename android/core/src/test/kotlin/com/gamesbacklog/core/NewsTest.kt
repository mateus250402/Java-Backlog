package com.gamesbacklog.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NewsTest {
    private val rss = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/" xmlns:media="http://search.yahoo.com/mrss/">
        <channel><title>Blog</title>
          <item>
            <title>Elden Ring Nightreign ganha DLC</title>
            <link>https://example.com/a</link>
            <pubDate>Mon, 14 Dec 2026 15:02:41 +0000</pubDate>
            <description><![CDATA[<p>Novidades &amp; mais</p>]]></description>
            <content:encoded><![CDATA[<img data-src="https://img.example.com/a.jpg">]]></content:encoded>
          </item>
          <item>
            <title>Inside the studio of something</title>
            <link>https://example.com/b</link>
            <pubDate>Sun, 13 Dec 2026 10:00:00 +0000</pubDate>
            <media:thumbnail url="https://img.example.com/b.jpg"/>
          </item>
        </channel></rss>
    """.trimIndent()

    private val atom = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:media="http://search.yahoo.com/mrss/" xmlns:yt="http://www.youtube.com/xml/schemas/2015">
          <entry>
            <title>Ghost of Yōtei - Trailer de Lançamento | PS5</title>
            <link rel="alternate" href="https://www.youtube.com/watch?v=abc"/>
            <published>2026-12-10T17:00:00+00:00</published>
            <media:group>
              <media:thumbnail url="https://i.ytimg.com/vi/abc/hqdefault.jpg" width="480" height="360"/>
              <media:description>Trailer</media:description>
            </media:group>
          </entry>
        </feed>
    """.trimIndent()

    @Test
    fun parsesRssAndAtom() {
        val items = News.parse(rss, NewsSource("Blog", "", NewsKind.NEWS))
        assertEquals(2, items.size)
        assertEquals("https://example.com/a", items[0].link)
        assertEquals("https://img.example.com/a.jpg", items[0].imageUrl)
        assertEquals("Novidades & mais", items[0].summary)
        assertTrue(items[0].publishedAt > 0)
        assertEquals("https://img.example.com/b.jpg", items[1].imageUrl)

        val videos = News.parse(atom, NewsSource("PlayStation", "", NewsKind.TRAILER))
        assertEquals(1, videos.size)
        assertEquals("https://www.youtube.com/watch?v=abc", videos[0].link)
        assertEquals("https://i.ytimg.com/vi/abc/hqdefault.jpg", videos[0].imageUrl)
    }

    @Test
    fun matchesFollowedGames() {
        val games = listOf(
            Game(id = 1, title = "Elden Ring", platform = "PC"),
            Game(id = 2, title = "Elden Ring Nightreign", platform = "PC"),
            Game(id = 3, title = "Inside", platform = "PC"),
            Game(id = 4, title = "Ghost of Yōtei", platform = "PlayStation"),
        )
        val keys = News.keywords(games)
        val items = News.parse(rss, NewsSource("Blog", "", NewsKind.NEWS)) +
            News.parse(atom, NewsSource("PlayStation", "", NewsKind.TRAILER))
        val matched = News.match(items, keys)
        assertEquals(listOf("Elden Ring Nightreign ganha DLC", "Ghost of Yōtei - Trailer de Lançamento | PS5"), matched.map { it.item.title }.sorted())
        assertEquals(listOf("Elden Ring Nightreign"), matched.first { it.item.link == "https://example.com/a" }.matches)
    }

    @Test
    fun leavesOutFilmsAndShows() {
        fun item(title: String, summary: String = "", tags: List<String> = emptyList()) =
            NewsItem(title, "https://x/" + title.hashCode(), "IGN", NewsKind.TRAILER, 1, null, summary, tags)
        assertTrue(News.isOffTopic(item("Our Avengers: Doomsday review is here! #Marvel #Avengers #Doomsday #Movies #MCU")))
        assertTrue(News.isOffTopic(item("Avengers: Doomsday Review", tags = listOf("Movies"))))
        assertTrue(News.isOffTopic(item("The Last of Us Season 3 - Official Teaser | HBO Max")))
        assertTrue(!News.isOffTopic(item("Marvel's Wolverine - Gameplay Reveal | PS5")))
        assertTrue(!News.isOffTopic(item("Ghost of Yotei ganha DLC", "Novidades do jogo")))
        assertTrue(!News.isOffTopic(item("Elden Ring movie: what it means for the game")))
        val keywords = mapOf("marvel" to "Marvel")
        assertEquals(0, News.match(listOf(item("Avengers: Doomsday Review #Marvel #Movies")), keywords).size)
    }
}
