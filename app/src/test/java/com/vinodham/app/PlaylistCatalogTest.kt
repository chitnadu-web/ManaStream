package com.vinodham.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PlaylistCatalogTest {
    private val telugu = PlaylistSource("TV", "https://x/Telugu/tv.m3u", "Telugu")

    @Test
    fun catalogKeepsOnlyEnabledHttpsPlaylistsInKnownCategories() {
        val json = """[
            {"name":"A","url":"https://x/a.m3u","category":"Hindi","enabled":true},
            {"name":"B","url":"https://x/b.m3u8","category":"sports","enabled":true},
            {"name":"Off","url":"https://x/off.m3u","category":"Tamil","enabled":false},
            {"name":"Odd","url":"https://x/odd.m3u","category":"Klingon","enabled":true},
            {"name":"Plain","url":"http://x/plain.m3u","category":"English","enabled":true}
        ]"""
        val sources = parsePlaylistCatalog(json)
        assertEquals(listOf("A" to "Hindi", "B" to "Sports"), sources.map { it.name to it.category })
    }

    @Test
    fun emptyCatalogYieldsNoCategories() {
        assertTrue(parsePlaylistCatalog("[]").isEmpty())
    }

    @Test
    fun parsesChannelsAndTagsThemWithPlaylistCategory() {
        val lines = listOf(
            "#EXTM3U",
            "#EXTINF:-1 tvg-id=\"a\" tvg-logo=\"https://x/l.png\" group-title=\"News\",Channel A",
            "https://s/a.m3u8",
            "#EXTINF:-1,Channel B",
            "https://s/b.m3u8"
        )
        val channels = parseM3uLines(lines, telugu)
        assertEquals(2, channels.size)
        assertEquals("Telugu", channels[0].sourceCategory)
        assertEquals("Channel A", channels[0].name)
    }

    @Test
    fun rejectsFilesWithoutExtm3uHeader() {
        try {
            parseM3uLines(listOf("<html>not a playlist</html>"), telugu)
            fail("expected rejection")
        } catch (expected: IllegalStateException) {
        }
    }

    @Test
    fun playlistWithNoStreamsYieldsNoChannels() {
        assertTrue(parseM3uLines(listOf("#EXTM3U", "#EXTINF:-1,Lonely"), telugu).isEmpty())
    }
}
