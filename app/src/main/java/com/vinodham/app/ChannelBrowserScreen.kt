package com.vinodham.app

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale

private const val TELUGU_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/tel.m3u"

private data class TvChannel(val name: String, val streamUrl: String, val logo: String = "", val group: String = "Telugu", val source: String = "Playlist", val tvgId: String = "", val sourceCategory: String = "General")
private data class EpgProgramme(val title: String, val start: Long, val stop: Long)
private data class EpgFeed(val name: String, val url: String)

private fun parseXmltvTime(value: String): Long? {
    val formats = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss")
    for (format in formats) try {
        return SimpleDateFormat(format, Locale.US).apply { isLenient = false }.parse(value.trim())?.time
    } catch (_: Exception) { }
    return null
}

private suspend fun loadEpg(context: android.content.Context): Map<String, List<EpgProgramme>> = withContext(Dispatchers.IO) {
    val feeds = mutableListOf<EpgFeed>()
    try {
        val saved = org.json.JSONArray(context.getSharedPreferences("vinodham_sources", android.content.Context.MODE_PRIVATE).getString("sources", "[]") ?: "[]")
        for (i in 0 until saved.length()) {
            val row = saved.optJSONObject(i) ?: continue
            if (row.optString("type") == "XMLTV EPG") {
                val url = row.optString("url").trim()
                if (url.startsWith("https://", true)) feeds += EpgFeed(row.optString("name"), url)
            }
        }
    } catch (_: Exception) { }
    var backend: HttpURLConnection? = null
    try {
        val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=name,url,type&enabled=eq.true&type=eq.XMLTV%20EPG")
        backend = (endpoint.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000; readTimeout = 15000
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
        }
        if (backend.responseCode in 200..299) {
            val rows = org.json.JSONArray(backend.inputStream.bufferedReader().use { it.readText() })
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val url = row.optString("url").trim()
                if (url.startsWith("https://", true)) feeds += EpgFeed(row.optString("name"), url)
            }
        }
    } catch (_: Exception) { } finally { backend?.disconnect() }
    val result = mutableMapOf<String, MutableList<EpgProgramme>>()
    for (feed in feeds.distinctBy { it.url }) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(feed.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 25000; instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Vinodham/1.0")
            }
            if (connection.responseCode !in 200..299) continue
            val parser = Xml.newPullParser()
            parser.setInput(connection.inputStream, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "programme") {
                    val channelId = parser.getAttributeValue(null, "channel").orEmpty()
                    val start = parseXmltvTime(parser.getAttributeValue(null, "start").orEmpty())
                    val stop = parseXmltvTime(parser.getAttributeValue(null, "stop").orEmpty())
                    var title = ""
                    var inner = parser.next()
                    while (inner != XmlPullParser.END_DOCUMENT && !(inner == XmlPullParser.END_TAG && parser.name == "programme")) {
                        if (inner == XmlPullParser.START_TAG && parser.name == "title") title = parser.nextText().trim()
                        else inner = parser.next()
                    }
                    if (channelId.isNotBlank() && title.isNotBlank() && start != null && stop != null)
                        result.getOrPut(channelId) { mutableListOf() }.add(EpgProgramme(title, start, stop))
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // A bad EPG feed must not interrupt live TV.
        } finally { connection?.disconnect() }
    }
    result.mapValues { (_, programmes) -> programmes.sortedBy { it.start } }
}
private data class PlaylistSource(val name: String, val url: String, val category: String = "General")

private suspend fun fetchPlaylist(source: PlaylistSource): List<TvChannel> = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Vinodham/0.4")
            setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*")
        }
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("HTTP $code")
        val lines = connection.inputStream.bufferedReader().use { it.readLines() }
        parseM3uLines(lines, source)
    } finally { connection?.disconnect() }
}

private fun parseM3uLines(lines: List<String>, source: PlaylistSource): List<TvChannel> {
        if (lines.none { it.trim().startsWith("#EXTM3U", true) }) throw IllegalStateException("Not a valid M3U playlist")
        val channels = mutableListOf<TvChannel>()
        var pendingName: String? = null; var pendingLogo = ""; var pendingGroup = source.name; var pendingId = ""
        val logoRegex = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
        val groupRegex = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
        val idRegex = Regex("""tvg-id="([^"]*)"""", RegexOption.IGNORE_CASE)
        for (line in lines) {
            val value = line.trim()
            if (value.startsWith("#EXTINF", true)) {
                pendingName = value.substringAfterLast(",", "").trim().ifBlank { "Unnamed channel" }
                pendingLogo = logoRegex.find(value)?.groupValues?.getOrNull(1).orEmpty()
                pendingGroup = groupRegex.find(value)?.groupValues?.getOrNull(1)?.ifBlank { source.name } ?: source.name
                pendingId = idRegex.find(value)?.groupValues?.getOrNull(1).orEmpty()
            } else if (pendingName != null && value.isNotEmpty() && !value.startsWith("#")) {
                if (value.startsWith("https://", true) || value.startsWith("http://", true)) channels.add(TvChannel(pendingName!!, value, pendingLogo, pendingGroup, source.name, pendingId, source.category))
                pendingName = null; pendingLogo = ""; pendingGroup = source.name; pendingId = ""
            }
        }
        return channels
}

private fun importedPlaylistDir(context: android.content.Context) =
    java.io.File(context.filesDir, "playlists").apply { mkdirs() }

private suspend fun loadAllChannels(context: android.content.Context): Pair<List<TvChannel>, List<String>> = withContext(Dispatchers.IO) {
    val sources = mutableListOf<PlaylistSource>()
    val errors = mutableListOf<String>()
    // Sources added inside the app are always loaded; backend-managed sources are merged when available.
    try {
        val raw = context.getSharedPreferences("vinodham_sources", android.content.Context.MODE_PRIVATE).getString("sources", null)
        val saved = org.json.JSONArray(raw ?: "[]")
        for (i in 0 until saved.length()) {
            val row = saved.optJSONObject(i) ?: continue
            if (row.optString("type") == "M3U / M3U8") {
                val url = row.optString("url").trim()
                if (url.startsWith("https://", true) || url.startsWith("http://", true))
                    sources += PlaylistSource(row.optString("name").ifBlank { "Local playlist" }, url, row.optString("category", "General"))
            }
        }
    } catch (e: Exception) { errors += "Saved playlists: " + (e.message ?: "could not read") }

    var connection: HttpURLConnection? = null
    try {
        val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=name,url,type,category&enabled=eq.true&type=eq.M3U%20%2F%20M3U8&order=name.asc")
        connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 12000; readTimeout = 20000
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
            setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("Backend HTTP $code")
        val array = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val url = row.optString("url").trim()
            if (url.startsWith("https://", true) || url.startsWith("http://", true))
                sources += PlaylistSource(row.optString("name").ifBlank { "Backend playlist" }, url, row.optString("category", "General"))
        }
    } catch (e: Exception) { errors += "Backend playlist catalogue: " + (e.message ?: "unavailable") }
    finally { connection?.disconnect() }

    val imported = mutableListOf<TvChannel>()
    importedPlaylistDir(context).listFiles { f -> f.extension.equals("m3u", true) || f.extension.equals("m3u8", true) }?.forEach { file ->
        try { imported += parseM3uLines(file.readLines(), PlaylistSource(file.nameWithoutExtension, file.toURI().toString(), file.nameWithoutExtension.substringBefore("_", "General").replaceFirstChar { it.uppercase() })) }
        catch (e: Exception) { errors += file.name + ": " + (e.message ?: "could not read") }
    }

    if (sources.isEmpty() && imported.isEmpty()) return@withContext emptyList<TvChannel>() to (errors + "Import an M3U file or paste a playlist link to add channels.")
    val all = mutableListOf<TvChannel>()
    all += imported
    for (source in sources.distinctBy { it.url }) {
        try { all += fetchPlaylist(source) }
        catch (e: Exception) { errors += source.name + ": " + (e.message ?: "could not load") }
    }
    all.distinctBy { it.name + "|" + it.streamUrl } to errors
}
@Composable
fun ChannelBrowserScreen() {
    var channels by remember { mutableStateOf<List<TvChannel>>(emptyList()) }
    var epg by remember { mutableStateOf<Map<String, List<EpgProgramme>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var importCategory by remember { mutableStateOf("Telugu") }
    var selected by remember { mutableStateOf<TvChannel?>(null) }
    var fullScreen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity

    fun setFullScreen(enabled: Boolean) {
        fullScreen = enabled
        activity?.requestedOrientation = if (enabled) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler(enabled = fullScreen) { setFullScreen(false) }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val result = loadAllChannels(context)
            channels = result.first
            epg = loadEpg(context)
            val sourceErrors = result.second
            if (channels.isEmpty()) error = if (sourceErrors.isEmpty()) "No channel entries were found." else sourceErrors.joinToString(" • ")
            else if (sourceErrors.isNotEmpty()) error = "Some playlists could not load: " + sourceErrors.joinToString(" • ")
        } catch (e: Exception) {
            error = e.message ?: "Unable to load the Telugu playlist."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Could not open the file")
                    parseM3uLines(text.lines(), PlaylistSource("import", "file", importCategory)).ifEmpty { throw IllegalStateException("No channels found in that file") }
                    val name = (uri.lastPathSegment ?: "playlist").substringAfterLast('/').substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "playlist" }
                    java.io.File(importedPlaylistDir(context), "${importCategory.lowercase()}_$name.m3u").writeText(text)
                }
                refresh()
            } catch (e: Exception) {
                error = "Import failed: " + (e.message ?: "invalid file")
            }
        }
    }
    val filtered = channels.filter {
        !it.sourceCategory.trim().equals("sports", ignoreCase = true) &&
            !it.sourceCategory.trim().equals("live sports", ignoreCase = true) &&
            (selectedCategory == "All" || it.sourceCategory.equals(selectedCategory, ignoreCase = true)) && (it.name.contains(query, ignoreCase = true) || it.group.contains(query, ignoreCase = true))
    }

    if (fullScreen && selected != null) {
        ChannelPlayer(
            streamUrl = selected!!.streamUrl,
            title = selected!!.name,
            modifier = Modifier.fillMaxSize(),
            fullScreen = true,
            onToggleFullScreen = { setFullScreen(false) }
        )
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
        val wideLayout = maxWidth >= 850.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (wideLayout) 26.dp else 18.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("VINODHAM  /  ON AIR", color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("The live\nchannel guide.", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold, lineHeight = 38.sp)
                    Text("${channels.size} channels from your saved playlists", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Import M3U", color = Aqua) }
                    OutlinedButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                        Text(if (loading) "Loading…" else "↻ Refresh", color = Aqua)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Telugu", "Hindi", "English", "Tamil", "Kannada", "Malayalam").forEach { category ->
                    Surface(color = if (selectedCategory == category) Aqua else SurfaceDark, shape = RoundedCornerShape(24.dp), modifier = Modifier.clickable { selectedCategory = category }) {
                        Text(category, color = if (selectedCategory == category) Night else Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Import as", color = Muted, style = MaterialTheme.typography.labelSmall)
                listOf("Telugu", "Hindi", "English", "Tamil", "Kannada", "Malayalam").forEach { category ->
                    Surface(color = if (importCategory == category) Aqua else SurfaceDark, shape = RoundedCornerShape(24.dp), modifier = Modifier.clickable { importCategory = category }) {
                        Text(category, color = if (importCategory == category) Night else Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Search channels") },
                placeholder = { Text("Type a channel name…") }
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
            error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }

            if (wideLayout) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    ChannelList(filtered, selected, { selected = it }, Modifier.weight(0.38f).fillMaxHeight(), epg)
                    Column(Modifier.weight(0.62f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("NOW PLAYING", color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (selected != null) {
                            Text(selected!!.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            ChannelPlayer(selected!!.streamUrl, selected!!.name, Modifier.fillMaxWidth().weight(1f), onToggleFullScreen = { setFullScreen(true) })
                        } else {
                            Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                                Text("Choose a channel to start watching", color = Muted)
                            }
                        }
                        Text("Select any channel from the list.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                if (selected != null) {
                    ChannelPlayer(selected!!.streamUrl, selected!!.name, Modifier.fillMaxWidth().height(230.dp), onToggleFullScreen = { setFullScreen(true) })
                }
                ChannelList(filtered, selected, { selected = it }, Modifier.weight(1f).fillMaxWidth(), epg)
            }
            Text("Stream availability depends on the broadcaster. Only watch streams you are authorised to access.",
                color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ChannelList(
    channels: List<TvChannel>,
    selected: TvChannel?,
    onSelect: (TvChannel) -> Unit,
    modifier: Modifier = Modifier,
    epg: Map<String, List<EpgProgramme>> = emptyMap()
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("CHANNEL GUIDE", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text("${channels.size} results", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(channels, key = { it.streamUrl }) { channel ->
                val active = selected?.streamUrl == channel.streamUrl
                Surface(
                    color = if (active) Color(0xFF183B40) else SurfaceDark,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(channel) }
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (channel.logo.isNotBlank()) {
                            AsyncImage(
                                model = channel.logo,
                                contentDescription = channel.name,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceRaised),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Box(
                                Modifier.size(48.dp).background(if (active) Aqua.copy(alpha = 0.18f) else SurfaceRaised, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(channel.name.take(1).uppercase(), color = if (active) Aqua else Color.White, fontWeight = FontWeight.Black)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(channel.group, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            val now = System.currentTimeMillis()
                            val schedule = epg[channel.tvgId].orEmpty()
                            val current = schedule.firstOrNull { it.start <= now && it.stop > now }
                            val upcoming = schedule.firstOrNull { it.start > now }
                            if (current != null) Text("NOW • ${current.title}", color = Aqua, style = MaterialTheme.typography.labelSmall)
                            if (upcoming != null) Text("NEXT • ${upcoming.title}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(if (active) "PLAYING" else "▶", color = if (active) Aqua else Muted, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChannelPlayer(
    streamUrl: String,
    title: String = "",
    modifier: Modifier = Modifier,
    fullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    profile: PlaybackProfile = PlaybackProfile.LIVE
) {
    val context = LocalContext.current
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    val player = remember(streamUrl, profile) {
        buildVinodhamPlayer(context, streamUrl, profile).apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.errorCodeName
                }
            })
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Box(modifier) {
        VinodhamPlayer(
            player = player,
            title = title,
            subtitle = if (fullScreen) null else "Live TV",
            onBack = { onToggleFullScreen?.invoke() },
            embedded = !fullScreen,
            onToggleFullScreen = onToggleFullScreen,
            modifier = Modifier.fillMaxSize()
        )
        playbackError?.let {
            Text(
                "Playback failed: $it. This stream may be offline or unsupported.",
                color = Color(0xFFFF9B75), style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
            )
        }
    }
}