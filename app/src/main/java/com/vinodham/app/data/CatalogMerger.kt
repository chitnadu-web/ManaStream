package com.vinodham.app.data

import com.vinodham.app.model.MediaKind

enum class SourceType { M3U, CLOUDSTREAM }

/** Internal provenance for one playable copy of a title. Never shown in normal browsing. */
data class SourceLink(val sourceId: String, val type: SourceType, val ref: String)

data class CatalogEntry(
    val key: String,
    val title: String,
    val poster: String?,
    val kind: MediaKind,
    val language: String?,
    val year: Int?,
    val sources: List<SourceLink>
)

/** Merges the same title offered by several repositories or playlists into one catalogue entry. */
object CatalogMerger {
    private val yearRx = Regex("""[(\[]?\b((?:19\d{2}|20[0-3]\d))\b[)\]]?""")
    private val bracketRx = Regex("""[(\[][^)\]]*[)\]]""")
    private val noiseRx = Regex(
        """\b(2160p|1080p|720p|480p|360p|4k|uhd|hd|fhd|hdrip|webrip|web-dl|webdl|bluray|brrip|dvdrip|hdtv|hdcam|camrip|x264|x265|hevc|h264|h265|aac|ddp?5?\.?1?|10bit|esub|esubs|hq|proper|dual audio)\b""",
        RegexOption.IGNORE_CASE
    )

    fun extractYear(title: String): Int? = yearRx.find(title)?.groupValues?.get(1)?.toIntOrNull()

    fun normalizeTitle(title: String): String {
        val noBrackets = bracketRx.replace(title, " ")
        val noYear = yearRx.replace(noBrackets, " ")
        val noNoise = noiseRx.replace(noYear, " ")
        return noNoise.lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim().replace(Regex("""\s+"""), " ")
    }

    /** Distinct years never merge (two films can share a name); entries without a year join the first matching title. */
    fun merge(entries: List<CatalogEntry>): List<CatalogEntry> {
        val byTitle = LinkedHashMap<String, MutableList<CatalogEntry>>()
        for (entry in entries) {
            val norm = normalizeTitle(entry.title)
            if (norm.isBlank()) continue
            byTitle.getOrPut(entry.kind.name + "|" + norm) { mutableListOf() }.add(entry)
        }
        val result = mutableListOf<CatalogEntry>()
        for ((key, group) in byTitle) {
            val buckets = LinkedHashMap<Int?, MutableList<CatalogEntry>>()
            group.filter { it.year != null }.forEach { buckets.getOrPut(it.year) { mutableListOf() }.add(it) }
            val unknown = group.filter { it.year == null }
            if (buckets.isEmpty()) buckets[null] = unknown.toMutableList()
            else buckets.values.first().addAll(unknown)
            for ((year, members) in buckets) {
                val first = members.first()
                result += first.copy(
                    key = key + "|" + (year ?: ""),
                    poster = members.firstNotNullOfOrNull { it.poster?.takeIf { p -> p.isNotBlank() } },
                    language = members.firstNotNullOfOrNull { it.language },
                    year = year,
                    sources = members.flatMap { it.sources }.distinctBy { it.sourceId + "|" + it.ref }
                )
            }
        }
        return result
    }
}
