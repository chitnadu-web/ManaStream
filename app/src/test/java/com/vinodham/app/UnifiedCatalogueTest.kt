package com.vinodham.app

import com.vinodham.app.data.CatalogEntry
import com.vinodham.app.data.CatalogMerger
import com.vinodham.app.data.ContentClassifier
import com.vinodham.app.data.M3uParser
import com.vinodham.app.data.SourceLink
import com.vinodham.app.data.SourceType
import com.vinodham.app.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedCatalogueTest {
    private val playlist = """
        #EXTM3U
        #EXTINF:-1 tvg-logo="http://x/a.png" tvg-language="Telugu" group-title="Movies",Pushpa (2021) 1080p
        https://cdn.example/pushpa.mp4
        #EXTINF:-1 group-title="Web Series",Aha Show S01E02
        https://cdn.example/show.m3u8
        #EXTINF:-1 group-title="Sports",Star Sports 1
        https://cdn.example/ss1.m3u8
        #EXTINF:-1 GROUP-TITLE="Telugu News",TV9 Telugu
        https://cdn.example/tv9.m3u8
        #EXTINF:-1,No Metadata Channel
        https://cdn.example/none.m3u8
        #EXTINF:-1 group-title="Movies",Broken entry
        not-a-url
    """.trimIndent()

    @Test fun parserClassifiesMoviesSeriesSportsAndLive() {
        val items = M3uParser.parse(playlist)
        val byTitle = items.associateBy { it.title }
        assertEquals(MediaKind.MOVIE, byTitle["Pushpa (2021) 1080p"]!!.kind)
        assertEquals("http://x/a.png", byTitle["Pushpa (2021) 1080p"]!!.logo)
        assertEquals(MediaKind.SERIES, byTitle["Aha Show S01E02"]!!.kind)
        assertEquals(MediaKind.SPORTS, byTitle["Star Sports 1"]!!.kind)
        assertEquals(MediaKind.LIVE_TV, byTitle["TV9 Telugu"]!!.kind)
        assertEquals(MediaKind.LIVE_TV, byTitle["No Metadata Channel"]!!.kind)
        assertEquals(5, items.size)
    }

    @Test fun sourceCategoryWinsAndFileUrlsFallBackToMovie() {
        assertEquals(MediaKind.SPORTS, ContentClassifier.classify("Sports", "", "Anything"))
        assertEquals(MediaKind.MOVIE, ContentClassifier.classify("General", "", "Some Film", "https://h/x.mkv"))
        assertEquals(MediaKind.LIVE_TV, ContentClassifier.classify("Telugu", "", "ETV", "https://h/live.m3u8"))
    }

    private fun entry(title: String, source: String, year: Int? = CatalogMerger.extractYear(title)) = CatalogEntry(
        key = title, title = title, poster = null, kind = MediaKind.MOVIE, language = null, year = year,
        sources = listOf(SourceLink(source, SourceType.CLOUDSTREAM, "$source/$title"))
    )

    @Test fun normalizationIgnoresQualityTagsAndYears() {
        assertEquals("pushpa", CatalogMerger.normalizeTitle("Pushpa (2021) [1080p] WEB-DL x264"))
        assertEquals(2021, CatalogMerger.extractYear("Pushpa (2021)"))
        assertNull(CatalogMerger.extractYear("Blade Runner 2049"))
    }

    @Test fun duplicatesFromFiveRepositoriesBecomeOneEntryWithAllSources() {
        val merged = CatalogMerger.merge((1..5).map { entry("Pushpa (2021)", "repo$it") })
        assertEquals(1, merged.size)
        assertEquals(5, merged[0].sources.size)
    }

    @Test fun sameNameDifferentYearsStayDistinct() {
        val merged = CatalogMerger.merge(listOf(entry("Don (1978)", "a"), entry("Don (2006)", "b"), entry("Don", "c")))
        assertEquals(2, merged.size)
        assertTrue(merged.first { it.year == 1978 }.sources.any { it.sourceId == "c" })
    }

    @Test fun differentTitlesAreNotMerged() {
        assertEquals(2, CatalogMerger.merge(listOf(entry("Pushpa", "a"), entry("Pushpa 2", "b"))).size)
    }
}
