package com.gamesbacklog.core

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleasesTest {
    private fun epoch(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay().toEpochSecond(ZoneOffset.UTC)

    @Test
    fun parsesPrecisionFromHuman() {
        val body = """[
          {"id":1,"first_release_date":${epoch(2027, 5, 26)},"release_dates":[{"date":${epoch(2027, 5, 26)},"human":"May 26, 2027"}]},
          {"id":2,"first_release_date":${epoch(2027, 12, 31)},"release_dates":[{"date":${epoch(2027, 12, 31)},"human":"2027"}]},
          {"id":3,"first_release_date":${epoch(2027, 3, 31)},"release_dates":[{"date":${epoch(2027, 3, 31)},"human":"Q1 2027"}]},
          {"id":4,"release_dates":[{"human":"TBD"}]},
          {"id":5,"first_release_date":${epoch(2027, 8, 31)},"release_dates":[{"date":${epoch(2027, 8, 31)},"human":"Aug 2027"}]}
        ]"""
        val r = Releases.parse(body).associateBy { it.igdbId }
        assertTrue(r.getValue(1).exact)
        assertEquals(Release(2, epoch(2027, 12, 31), false, "2027"), r.getValue(2))
        assertEquals("1º tri. 2027", r.getValue(3).label)
        assertNull(r.getValue(4).date)
        assertEquals("ago. 2027", r.getValue(5).label)
    }

    @Test
    fun countdownTexts() {
        val today = LocalDate.of(2026, 12, 14)
        assertEquals("Lança hoje", Releases.countdown(Release(1, epoch(2026, 12, 14), true), today))
        assertEquals("Lança amanhã", Releases.countdown(Release(1, epoch(2026, 12, 15), true), today))
        assertEquals("Faltam 17 dias", Releases.countdown(Release(1, epoch(2026, 12, 31), true), today))
        assertEquals("Previsto: 2027", Releases.countdown(Release(1, epoch(2027, 12, 31), false, "2027"), today))
        assertEquals("Sem data", Releases.countdown(Release(1), today))
        assertEquals("26 maio 2027", Releases.dateLabel(Release(1, epoch(2027, 5, 26), true)))
    }

    @Test
    fun upcomingAndDue() {
        val today = LocalDate.of(2026, 12, 14)
        val out = Release(1, epoch(2026, 12, 1), true)
        val todayR = Release(2, epoch(2026, 12, 14), true)
        val tba = Release(3)
        val later = Release(4, epoch(2027, 1, 10), true)
        assertFalse(Releases.isUpcoming(out, today))
        assertTrue(Releases.isUpcoming(tba, today))
        assertEquals(listOf(2L, 4L, 3L), Releases.sorted(listOf(tba, later, todayR)).map { it.igdbId })
        assertEquals(listOf(todayR), Releases.dueToday(listOf(out, todayR, later), today, emptySet()))
        assertTrue(Releases.dueToday(listOf(todayR), today, setOf(2L)).isEmpty())
    }

    @Test
    fun badgeShowsNearestExactRelease() {
        val today = LocalDate.of(2026, 12, 14)
        assertNull(Releases.badge(listOf(Release(1), Release(2, epoch(2027, 12, 31), false, "2027")), today))
        assertEquals("12D", Releases.badge(listOf(Release(1, epoch(2026, 12, 26), true), Release(2, epoch(2027, 3, 1), true)), today))
        assertEquals("2M", Releases.badge(listOf(Release(1, epoch(2027, 2, 20), true)), today))
        assertEquals("1Y", Releases.badge(listOf(Release(1, epoch(2028, 1, 10), true)), today))
        assertEquals("Hoje", Releases.badge(listOf(Release(1, epoch(2026, 12, 14), true)), today))
    }

    @Test
    fun popularReleasesKeepUpcomingByHype() {
        val today = LocalDate.of(2026, 12, 16)
        val body = """[
          {"id":10,"name":"Small","hypes":5,"first_release_date":${epoch(2027, 2, 1)},"release_dates":[{"date":${epoch(2027, 2, 1)},"human":"Feb 01, 2027"}]},
          {"id":11,"name":"Big","hypes":1500,"release_dates":[{"human":"TBD"}],"cover":{"url":"//images.igdb.com/igdb/image/upload/t_thumb/abc.jpg"}},
          {"id":12,"name":"Out","hypes":900,"first_release_date":${epoch(2026, 12, 1)},"release_dates":[{"date":${epoch(2026, 12, 1)},"human":"Dec 01, 2026"}]},
          {"id":13,"name":"Mid","hypes":40,"first_release_date":${epoch(2027, 12, 31)},"release_dates":[{"date":${epoch(2027, 12, 31)},"human":"2027"}]}
        ]"""
        val list = PopularReleases.parse(body, today)
        assertEquals(listOf("Big", "Mid", "Small"), list.map { it.game.name })
        assertEquals(1500, list.first().hypes)
        assertNull(list.first().release.date)
        assertEquals("2027", list[1].release.label)
        assertEquals("1,5 mil", PopularReleases.hypesLabel(1500))
        assertEquals("2 mil", PopularReleases.hypesLabel(2000))
        assertEquals("40", PopularReleases.hypesLabel(40))
        assertTrue(PopularReleases.query(100).contains("sort hypes desc"))
    }
}
