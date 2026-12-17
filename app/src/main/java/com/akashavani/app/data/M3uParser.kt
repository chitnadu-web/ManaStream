package com.akashavani.app.data

import com.akashavani.app.model.MediaItem
import com.akashavani.app.model.MediaKind

/** Parses a user-supplied M3U playlist. Parsing does not grant rights to stream or redistribute entries. */
object M3uParser {
    fun parse(text: String): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        var title = "Untitled channel"
        var group: String? = null
        var logoLanguage: String? = null
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    title = line.substringAfterLast(',').ifBlank { "Untitled channel" }
                    group = Regex("group-title=\\\"([^\\\"]*)\\\"").find(line)?.groupValues?.get(1)
                    logoLanguage = Regex("tvg-language=\\\"([^\\\"]*)\\\"").find(line)?.groupValues?.get(1)
                }
                line.isNotBlank() && !line.startsWith("#") && (line.startsWith("https://") || line.startsWith("http://")) -> {
                    result += MediaItem(
                        id = line.hashCode().toString(), title = title, streamUrl = line,
                        kind = if (group?.contains("sport", true) == true) MediaKind.SPORTS else MediaKind.LIVE_TV,
                        language = logoLanguage, category = group
                    )
                    title = "Untitled channel"; group = null; logoLanguage = null
                }
            }
        }
        return result
    }
}
