package com.vinodham.app

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

internal data class BackendMedia(
    val title: String,
    val streamUrl: String,
    val group: String,
    val logo: String,
    val language: String,
    val source: String,
    val kind: String
)

private data class BackendPlaylist(val name: String, val url: String)

private fun classifyPlaylistEntry(group: String, title: String, metadata: String): String {
    val haystack = "$group $title $metadata".lowercase()
    return when {
        Regex("""\b(sports?|cricket|football|soccer|tennis|live events?)\b""").containsMatchIn(haystack) -> "SPORTS"
        Regex("""\b(series|web series|tv show|season|episode|s\d{1,2}e\d{1,2})\b""").containsMatchIn(haystack) -> "SERIES"
        Regex("""\b(movies?|films?|vod|cinema)\b""").containsMatchIn(haystack) -> "MOVIE"
        else -> "LIVE_TV"
    }
}

private suspend fun fetchEnabledPlaylists(context: Context): List<BackendPlaylist> = withContext(Dispatchers.IO) {
    val collected = mutableListOf<BackendPlaylist>()
    try {
        val raw = context.getSharedPreferences("vinodham_sources", Context.MODE_PRIVATE).getString("sources", null)
        val saved = org.json.JSONArray(raw ?: "[]")
        for (i in 0 until saved.length()) {
            val row = saved.optJSONObject(i) ?: continue
            if (row.optString("type") == "M3U / M3U8") {
                val url = row.optString("url").trim()
                if (url.startsWith("https://", true) || url.startsWith("http://", true))
                    collected += BackendPlaylist(row.optString("name").ifBlank { "Local playlist" }, url)
            }
        }
    } catch (_: Exception) { }
    val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=name,url,type&enabled=eq.true&type=eq.M3U%20%2F%20M3U8&order=name.asc")
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 20000
        setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("Backend returned HTTP $status")
        val rows = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        collected += (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val url = row.optString("url").trim()
            if (!url.startsWith("https://", true)) null
            else BackendPlaylist(row.optString("name").ifBlank { "Playlist" }, url)
        }
    } catch (_: Exception) {
        // Keep locally saved playlists usable if the remote catalogue is unavailable.
    } finally { connection.disconnect() }
    collected.distinctBy { it.url }
}

internal suspend fun loadBackendMedia(context: Context): List<BackendMedia> = withContext(Dispatchers.IO) {
    val playlists = fetchEnabledPlaylists(context)
    val result = mutableListOf<BackendMedia>()
    for (playlist in playlists) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(playlist.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 25000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Vinodham/1.0")
                setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*")
            }
            if (connection.responseCode !in 200..299) continue
            val lines = connection.inputStream.bufferedReader().use { it.readLines() }
            var title = ""
            var group = playlist.name
            var logo = ""
            var language = ""
            var metadata = ""
            for (raw in lines) {
                val line = raw.trim()
                if (line.startsWith("#EXTINF", true)) {
                    title = line.substringAfterLast(",", "").trim()
                    group = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1) ?: playlist.name
                    logo = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1).orEmpty()
                    language = Regex("""tvg-language="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1).orEmpty()
                    metadata = line
                } else if (title.isNotBlank() && line.isNotBlank() && !line.startsWith("#")) {
                    if (line.startsWith("https://", true) || line.startsWith("http://", true)) {
                        val kind = classifyPlaylistEntry(group, title, metadata)
                        result += BackendMedia(title, line, group, logo, language, playlist.name, kind)
                    }
                    title = ""
                    logo = ""
                    language = ""
                    metadata = ""
                }
            }
        } catch (_: Exception) {
            // A broken playlist does not prevent other configured playlists from loading.
        } finally { connection?.disconnect() }
    }
    val hideAdult = AppPrefs.hideAdult(context)
    result.distinctBy { it.title + "|" + it.streamUrl }.filter {
        !hideAdult || !Regex("""\b(xxx|adult|porn|18\+|erotic|sex)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it.title + " " + it.group)
    }
}

@Composable
fun BackendMediaScreen(kind: String) {
    var items by remember(kind) { mutableStateOf<List<BackendMedia>>(emptyList()) }
    var selected by remember(kind) { mutableStateOf<BackendMedia?>(null) }
    var loading by remember(kind) { mutableStateOf(true) }
    var error by remember(kind) { mutableStateOf<String?>(null) }
    var query by remember(kind) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val allMedia = loadBackendMedia(context)
            items = allMedia.filter { it.kind == kind }
            error = when {
                allMedia.isEmpty() -> "No M3U sources configured. Add sources in the admin panel to populate this catalogue."
                items.isEmpty() -> "No $kind content found. Check that your M3U sources contain entries tagged with appropriate group-title or EXTINF metadata. ${if (kind == "MOVIE") "Look for 'VOD', 'Cinema', 'Film', or 'Movie' in entry titles or groups." else if (kind == "SERIES") "Look for 'Series', 'TV Show', 'Season', or 'Episode' in entry titles." else ""}"
                else -> null
            }
        } catch (e: Exception) {
            error = e.message ?: "Unable to load backend content"
        } finally { loading = false }
    }

    LaunchedEffect(kind) { refresh() }
    val filtered = items.filter { it.title.contains(query, true) || it.group.contains(query, true) || it.language.contains(query, true) }

    Column(Modifier.fillMaxSize().background(Night).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column {
                Text(kind.replace("_", " "), color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(if (selected == null) "Browse your library" else selected!!.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("${items.size} titles", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh", color = Aqua)
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search") })
        if (selected != null) {
            ChannelPlayer(
                streamUrl = selected!!.streamUrl,
                title = selected!!.title,
                modifier = Modifier.fillMaxSize(),
                fullScreen = true,
                onToggleFullScreen = { selected = null },
                onPlaybackError = { selected = null }
            )
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.streamUrl }) { media ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { selected = media }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(media.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(listOf(media.group, media.language).filter { it.isNotBlank() }.joinToString(" • "), color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        
    }
}
