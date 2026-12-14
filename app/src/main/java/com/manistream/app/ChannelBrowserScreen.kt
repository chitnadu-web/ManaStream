package com.manistream.app

import android.view.ViewGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

private const val TELUGU_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/tel.m3u"

private data class TvChannel(
    val name: String,
    val streamUrl: String,
    val logo: String = "",
    val group: String = "Telugu"
)

private suspend fun loadTeluguChannels(): List<TvChannel> = withContext(Dispatchers.IO) {
    val connection = (URL(TELUGU_PLAYLIST_URL).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 20000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Akashavani/0.2")
        setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("Playlist server returned HTTP $code")
        val lines = connection.inputStream.bufferedReader().use { it.readLines() }
        if (lines.none { it.trim().startsWith("#EXTM3U", true) }) {
            throw IllegalStateException("The URL did not return a valid M3U playlist")
        }
        val channels = mutableListOf<TvChannel>()
        var pendingName: String? = null
        var pendingLogo = ""
        var pendingGroup = "Telugu"
        val logoRegex = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
        val groupRegex = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
        for (line in lines) {
            val value = line.trim()
            if (value.startsWith("#EXTINF", true)) {
                pendingName = value.substringAfterLast(',', "").trim().ifBlank { "Unnamed channel" }
                pendingLogo = logoRegex.find(value)?.groupValues?.getOrNull(1).orEmpty()
                pendingGroup = groupRegex.find(value)?.groupValues?.getOrNull(1)?.ifBlank { "Telugu" } ?: "Telugu"
            } else if (pendingName != null && value.isNotEmpty() && !value.startsWith("#")) {
                if (value.startsWith("https://", true) || value.startsWith("http://", true)) {
                    channels.add(TvChannel(pendingName!!, value, pendingLogo, pendingGroup))
                }
                pendingName = null
                pendingLogo = ""
                pendingGroup = "Telugu"
            }
        }
        channels.distinctBy { it.name + "|" + it.streamUrl }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun ChannelBrowserScreen() {
    var channels by remember { mutableStateOf<List<TvChannel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<TvChannel?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        loading = true
        error = null
        try {
            channels = loadTeluguChannels()
            if (channels.isEmpty()) error = "The playlist loaded, but no playable channel entries were found."
        } catch (e: Exception) {
            error = e.message ?: "Unable to load the Telugu playlist."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }
    val filtered = channels.filter { it.name.contains(query, ignoreCase = true) || it.group.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Telugu Live TV", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("${channels.size} channels • iptv-org playlist", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh", color = Aqua)
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search Telugu channels") }
        )
        if (selected != null) {
            Text("Now playing: ${selected!!.name}", color = Aqua, style = MaterialTheme.typography.titleSmall)
            ChannelPlayer(selected!!.streamUrl, Modifier.fillMaxWidth().height(220.dp))
        }
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }
        if (!loading && error == null) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(filtered) { channel ->
                    Surface(
                        color = if (selected?.streamUrl == channel.streamUrl) SurfaceRaised else SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(channel.name, color = Color.White, style = MaterialTheme.typography.titleSmall)
                                Text(channel.group, color = Muted, style = MaterialTheme.typography.labelSmall)
                            }
                            Button(onClick = { selected = channel }, colors = ButtonDefaults.buttonColors(containerColor = Aqua)) {
                                Text("Play", color = Night)
                            }
                        }
                    }
                }
            }
        }
        Text("Only use streams you are authorised to access. Availability depends on each broadcaster.", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ChannelPlayer(streamUrl: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    val player = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.errorCodeName
                }
            })
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx -> PlayerView(ctx).apply {
                this.player = player
                useController = true
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            } },
            update = { it.player = player }
        )
        playbackError?.let { Text("Playback failed: $it. This stream may be offline or unsupported.", color = Color(0xFFFF9B75), style = MaterialTheme.typography.labelSmall) }
    }
}
