package com.vinodham.app.data

import com.vinodham.app.model.MediaKind

/** Single place that decides what a playlist entry is. Screens must not re-implement this. */
object ContentClassifier {
    private val sportsRx = Regex("""\b(sports?|cricket|football|soccer|tennis|ipl|nba|nfl|f1|formula ?1|kabaddi|hockey|live events?|wwe|ufc)\b""", RegexOption.IGNORE_CASE)
    private val seriesRx = Regex("""\b(series|web ?series|tv ?shows?|shows|seasons?|episodes?|s\d{1,2} ?e\d{1,3})\b""", RegexOption.IGNORE_CASE)
    private val movieRx = Regex("""\b(movies?|films?|vod|cinema|blockbusters?)\b""", RegexOption.IGNORE_CASE)
    private val liveRx = Regex("""\b(live ?tv|news|channels?|entertainment|music|kids|devotional|general)\b""", RegexOption.IGNORE_CASE)
    private val fileRx = Regex("""\.(mp4|mkv|avi|mov|webm)(\?|$)""", RegexOption.IGNORE_CASE)
    private val languageCategories = setOf("telugu", "hindi", "english", "tamil", "kannada", "malayalam")

    fun classify(sourceCategory: String, group: String, title: String, streamUrl: String = ""): MediaKind {
        val category = sourceCategory.trim().lowercase()
        when {
            category in setOf("sports", "sport", "live sports", "sports tv") -> return MediaKind.SPORTS
            category in setOf("movies", "movie", "films", "film", "vod") -> return MediaKind.MOVIE
            category in setOf("series", "web series", "shows") -> return MediaKind.SERIES
            category in languageCategories || category in setOf("live tv", "livetv", "television") -> return fromText(group, title, streamUrl, liveDefault = true)
        }
        return fromText(group, title, streamUrl, liveDefault = false)
    }

    // group-title is the most explicit hint, then the title, then the URL shape.
    private fun fromText(group: String, title: String, streamUrl: String, liveDefault: Boolean): MediaKind {
        if (sportsRx.containsMatchIn(group)) return MediaKind.SPORTS
        if (seriesRx.containsMatchIn(group)) return MediaKind.SERIES
        if (movieRx.containsMatchIn(group)) return MediaKind.MOVIE
        if (liveRx.containsMatchIn(group)) return MediaKind.LIVE_TV
        if (seriesRx.containsMatchIn(title)) return MediaKind.SERIES
        if (sportsRx.containsMatchIn(title)) return MediaKind.SPORTS
        if (fileRx.containsMatchIn(streamUrl) && !liveDefault) return MediaKind.MOVIE
        return MediaKind.LIVE_TV
    }
}
