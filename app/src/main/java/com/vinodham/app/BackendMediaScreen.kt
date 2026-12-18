package com.vinodham.app

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private data class BackendPlaylist(val name: String, val url: String, val category: String = "General")

private val movieLanguages = listOf("Telugu", "Hindi", "Tamil", "Malayalam", "English")

internal fun movieLanguage(media: BackendMedia): String {
    val metadata = "${media.language} ${media.group}".lowercase()
    return when {
        Regex("""\btelugu\b|తెలుగు""").containsMatchIn(metadata) -> "Telugu"
        Regex("""\bhindi\b|हिन्दी|हिंदी""").containsMatchIn(metadata) -> "Hindi"
        Regex("""\btamil\b|தமிழ்""").containsMatchIn(metadata) -> "Tamil"
        Regex("""\bmalayalam\b|മലയാളം""").containsMatchIn(metadata) -> "Malayalam"
        else -> "English"
    }
}

private fun classifyPlaylistEntry(sourceCategory: String, group: String, title: String, metadata: String): String {
    val category = sourceCategory.trim().lowercase()
    when (category) {
        "sports", "sport", "live sports", "sports tv" -> return "SPORTS"
        "telugu", "hindi", "english", "tamil", "kannada", "malayalam" -> return "LIVE_TV"
        "movies", "movie", "films", "film", "vod" -> return "MOVIE"
        "series", "web series", "shows" -> return "SERIES"
        "live tv", "livetv", "television", "general" -> return "LIVE_TV"
    }
    val haystack = "$group $title $metadata".lowercase()
    return when {
        Regex("""\\b(sports?|cricket|football|soccer|tennis|live events?)\\b""").containsMatchIn(haystack) -> "SPORTS"
        Regex("""\\b(series|web series|tv show|season|episode|s\\d{1,2}e\\d{1,2})\\b""").containsMatchIn(haystack) -> "SERIES"
        Regex("""\\b(movies?|films?|vod|cinema)\\b""").containsMatchIn(haystack) -> "MOVIE"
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
                    collected += BackendPlaylist(row.optString("name").ifBlank { "Local playlist" }, url, row.optString("category", "General"))
            }
        }
    } catch (_: Exception) { }
    val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=id,name,url,type,category&enabled=eq.true&type=eq.M3U%20%2F%20M3U8&order=name.asc")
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
            if (!url.startsWith("https://", true) || !Entitlements.allowsSource(row.optString("id").lowercase())) null
            else BackendPlaylist(row.optString("name").ifBlank { "Playlist" }, url, row.optString("category", "General"))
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
                    if (language.isBlank() && playlist.category.lowercase() in setOf("telugu", "hindi", "english", "tamil", "kannada", "malayalam")) language = playlist.category
                    metadata = line
                } else if (title.isNotBlank() && line.isNotBlank() && !line.startsWith("#")) {
                    if (line.startsWith("https://", true) || line.startsWith("http://", true)) {
                        val kind = classifyPlaylistEntry(playlist.category, group, title, metadata)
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
    var selectedLanguage by remember(kind) { mutableStateOf("Telugu") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun refresh() {
        loading = true
        error = null
        try {
            items = loadBackendMedia(context).filter { it.kind == kind }
            if (items.isEmpty()) error = "No matching videos were found. Entries must identify their content type in group-title or EXTINF metadata."
        } catch (e: Exception) {
            error = e.message ?: "Unable to load backend content"
        } finally { loading = false }
    }

    LaunchedEffect(kind) { refresh() }
    val filtered = items.filter { (kind != "MOVIE" || movieLanguage(it) == selectedLanguage) && (it.title.contains(query, true) || it.group.contains(query, true) || it.language.contains(query, true)) }

    Column(Modifier.fillMaxSize().background(Night).padding(horizontal = 22.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column {
                Text("VINODHAM  /  ${kind.replace("_", " ")}", color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text(if (selected == null) "Stories worth\nsettling into." else selected!!.title, color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold, lineHeight = 38.sp)
                Text("${items.size} titles  ·  Discover something new", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh", color = Aqua)
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), label = { Text("Search your collection") }, placeholder = { Text("Title, category or language") }, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Aqua, cursorColor = Aqua, focusedLabelColor = Aqua))
        if (kind == "MOVIE") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                movieLanguages.forEach { language ->
                    FilterChip(
                        selected = selectedLanguage == language,
                        onClick = { selectedLanguage = language; selected = null },
                        label = { Text(language) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Aqua,
                            selectedLabelColor = Night,
                            labelColor = Muted
                        )
                    )
                }
            }
        }
        if (selected != null) {
            ChannelPlayer(selected!!.streamUrl, selected!!.title, Modifier.fillMaxWidth().height(250.dp).padding(bottom = 4.dp), profile = if (kind == "SPORTS") PlaybackProfile.LIVE else PlaybackProfile.VOD)
            TextButton(onClick = { selected = null }) { Text("Back to catalogue", color = Aqua) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(11.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.streamUrl }) { media ->
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable { selected = media }
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        if (media.logo.isNotBlank()) {
                            AsyncImage(
                                model = media.logo,
                                contentDescription = media.title,
                                modifier = Modifier.size(width = 76.dp, height = 104.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                Modifier.size(width = 76.dp, height = 104.dp).background(SurfaceRaised, RoundedCornerShape(12.dp)),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                Text("V", color = Aqua, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(media.title, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            Text(listOf(media.group, media.language).filter { it.isNotBlank() }.joinToString("  ·  "), color = Muted, style = MaterialTheme.typography.labelSmall)
                            Text("VIEW DETAILS  →", color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        }
        
    }
}
