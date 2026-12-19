package com.vinodham.app.data

import com.vinodham.app.model.MediaItem
import com.vinodham.app.model.MediaKind

/** Parses a user-supplied M3U playlist. Parsing does not grant rights to stream or redistribute entries. */
object M3uParser {
    fun parse(text: String): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        var title = "Untitled channel"
        var group: String? = null
        var logoLanguage: String? = null
        var logo: String? = null
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    logo = Regex("tvg-logo=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.ifBlank { null }
                    title = line.substringAfterLast(',').trim().ifBlank { "Untitled channel" }
                    group = Regex("group-title=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)
                    logoLanguage = Regex("tvg-language=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)
                }
                line.isNotBlank() && !line.startsWith("#") && (line.startsWith("https://") || line.startsWith("http://")) -> {
                    result += MediaItem(
                        id = line.hashCode().toString(), title = title, streamUrl = line,
                        kind = ContentClassifier.classify("", group.orEmpty(), title, line), logo = logo,
                        language = logoLanguage, category = group
                    )
                    title = "Untitled channel"; group = null; logoLanguage = null; logo = null
                }
            }
        }
        return result
    }
}
