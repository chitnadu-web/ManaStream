package com.manistream.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

data class AkashSource(
    val name: String,
    val url: String,
    val type: String,
    val status: String = "Not checked"
)

private val cloudStreamCatalog = listOf(
    AkashSource("CNC Verse", "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json", "CloudStream repository"),
    AkashSource("Phisher Repo", "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json", "CloudStream repository"),
    AkashSource("cs-Karma", "https://raw.githubusercontent.com/Kraptor123/cs-Karma/refs/heads/master/repo.json", "CloudStream repository"),
    AkashSource("King XtreamIPTV", "https://pastebin.com/raw/Cd2g2tfz", "CloudStream repository")
)

private fun loadSavedSources(context: Context): List<AkashSource> {
    val raw = context.getSharedPreferences("akashavani_sources", Context.MODE_PRIVATE).getString("sources", null) ?: return emptyList()
    return try {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            AkashSource(item.optString("name"), item.optString("url"), item.optString("type"), item.optString("status", "Not checked"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveSources(context: Context, sources: List<AkashSource>) {
    val array = org.json.JSONArray()
    sources.forEach { source ->
        array.put(JSONObject().put("name", source.name).put("url", source.url).put("type", source.type).put("status", source.status))
    }
    context.getSharedPreferences("akashavani_sources", Context.MODE_PRIVATE).edit().putString("sources", array.toString()).apply()
}

private suspend fun checkSource(source: AkashSource): String = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 15000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Akashavani/0.2")
        }
        val code = connection.responseCode
        if (code !in 200..299) return@withContext "HTTP $code"
        val body = connection.inputStream.bufferedReader().use { it.readText().take(2_000_000) }
        when (source.type) {
            "M3U / M3U8" -> {
                val channels = body.lineSequence().count { it.trim().startsWith("#EXTINF", true) }
                if (body.trimStart().startsWith("#EXTM3U")) "Connected • $channels channel entries" else "URL reachable, but not a valid M3U playlist"
            }
            "XMLTV EPG" -> {
                val programmes = Regex("<programme\\b", RegexOption.IGNORE_CASE).findAll(body).count()
                if (body.contains("<tv", true)) "Connected • $programmes programme entries" else "URL reachable, but XMLTV format not recognised"
            }
            "JSON catalogue" -> {
                JSONObject(body)
                "Connected • JSON document valid"
            }
            else -> "Repository reachable • metadata only"
        }
    } catch (e: Exception) {
        "Connection failed • ${e.javaClass.simpleName}: ${e.message ?: "unknown error"}"
    } finally {
        connection?.disconnect()
    }
}
