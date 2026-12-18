package com.vinodham.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.vinodham.app.data.ApprovedPlugin
import com.vinodham.app.data.ApprovedPluginCatalog
import com.vinodham.app.data.CloudStreamPluginLoader
import com.vinodham.app.data.CloudStreamRuntime
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class PlayTarget(val title: String, val data: String)

// Tiny files (e.g. "[100.23 MB]") are previews, not the full movie.
private fun isSampleLink(link: ExtractorLink): Boolean {
    val match = Regex("""\[(\d+(?:\.\d+)?)\s*MB\]""", RegexOption.IGNORE_CASE).find(link.name) ?: return false
    return (match.groupValues[1].toDoubleOrNull() ?: Double.MAX_VALUE) < 500
}

@Composable
fun ApprovedProvidersScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var catalogue by remember { mutableStateOf<List<ApprovedPlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateMapOf<String, String>() }
    val providersByPlugin = remember { mutableStateMapOf<String, List<MainAPI>>() }
    var browsing by remember { mutableStateOf<MainAPI?>(null) }

    fun loadInstalled(plugin: ApprovedPlugin, reload: Boolean = false) {
        scope.launch {
            val file = ApprovedPluginCatalog.installedFile(context, plugin) ?: return@launch
            try {
                providersByPlugin[plugin.id] = withContext(Dispatchers.IO) {
                    if (reload) CloudStreamPluginLoader.reload(context, file)
                    else CloudStreamPluginLoader.providersFor(context, file)
                }
                messages[plugin.id] = ""
            } catch (exception: Throwable) {
                messages[plugin.id] = exception.message ?: "Provider failed to load."
            }
        }
    }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                catalogue = ApprovedPluginCatalog.fetch()
                catalogue.forEach { loadInstalled(it) }
            } catch (exception: Exception) {
                error = exception.message ?: "Unable to load providers."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            CloudStreamRuntime.initialize(context)
            refresh()
        } catch (exception: Exception) {
            error = exception.message ?: "Unable to initialize the CloudStream API."
        }
    }

    browsing?.let { api ->
        ProviderBrowser(api) { browsing = null }
        return
    }

    Column(
        Modifier.fillMaxSize().background(Night).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("PROVIDERS", color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("Install and play", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("${catalogue.size} providers available", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { refresh() }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh", color = Aqua)
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }
        if (!loading && error == null && catalogue.isEmpty()) {
            Text("No providers are available yet.", color = Muted)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(catalogue, key = { it.id }) { provider ->
                val apis = providersByPlugin[provider.id]
                val busy = messages[provider.id] == INSTALLING
                Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(provider.displayName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("v${provider.version}", color = Aqua, fontWeight = FontWeight.Bold)
                        }
                        Text(provider.repositoryName, color = Aqua, style = MaterialTheme.typography.labelSmall)
                        if (provider.description.isNotBlank()) {
                            Text(provider.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${provider.language} • CloudStream API ${provider.apiVersion}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        if (apis == null) {
                            Button(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        messages[provider.id] = INSTALLING
                                        try {
                                            ApprovedPluginCatalog.install(context, provider)
                                            messages[provider.id] = ""
                                            loadInstalled(provider, reload = true)
                                        } catch (exception: Throwable) {
                                            messages[provider.id] = exception.message ?: "Install failed."
                                        }
                                    }
                                }
                            ) { Text(if (busy) "Installing…" else "Install") }
                        } else {
                            apis.forEach { api ->
                                Button(onClick = { browsing = api }) { Text("Open ${api.name}") }
                            }
                            if (apis.isEmpty()) Text("Installed, but it registered no providers.", color = Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        messages[provider.id]?.takeIf { it.isNotBlank() && it != INSTALLING }?.let {
                            Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

private const val INSTALLING = "installing"

/** Plugins picked in the admin page for [tab] are installed automatically and shown as buttons. */
@Composable
internal fun InstalledProviderTabs(tab: String, content: @Composable () -> Unit) {
    val moviesOnly = tab == "Movies"
    val context = LocalContext.current
    var apis by remember { mutableStateOf<List<MainAPI>>(emptyList()) }
    var browsing by remember { mutableStateOf<MainAPI?>(null) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        CloudStreamRuntime.initialize(context)
        val loadedApis = mutableListOf<MainAPI>()
        val problems = mutableListOf<String>()
        withContext(Dispatchers.IO) {
            val selected = try {
                ApprovedPluginCatalog.fetchSelected().filter { it.tab == tab }
            } catch (e: Throwable) {
                problems += "Could not reach the backend: ${e.message}"
                emptyList()
            }
            for (plugin in selected) {
                try {
                    val file = ApprovedPluginCatalog.installedFile(context, plugin.internalName)
                        ?: ApprovedPluginCatalog.installFromUrl(context, plugin.internalName, plugin.downloadUrl)
                    loadedApis += CloudStreamPluginLoader.providersFor(context, file)
                } catch (e: Throwable) {
                    problems += "${plugin.displayName}: ${e.javaClass.simpleName} ${e.message ?: ""}".trim()
                }
            }
        }
        apis = loadedApis
        status = problems.joinToString("\n")
    }

    browsing?.let { api ->
        ProviderBrowser(api, moviesOnly) { browsing = null }
        return
    }

    Column(Modifier.fillMaxSize()) {
        if (apis.isNotEmpty()) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                apis.forEach { api -> Button(onClick = { browsing = api }) { Text("Browse ${api.name}") } }
            }
        }
        if (status.isNotBlank()) Text(status, color = Color(0xFFFFB000), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 20.dp))
        androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

@Composable
internal fun ProviderBrowser(api: MainAPI, moviesOnly: Boolean = false, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchResponse>>(emptyList()) }
    var detail by remember { mutableStateOf<LoadResponse?>(null) }
    var target by remember { mutableStateOf<PlayTarget?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (exception: Throwable) {
                error = exception.message ?: exception.javaClass.simpleName
            } finally {
                busy = false
            }
        }
    }

    fun keep(items: List<SearchResponse>) =
        if (moviesOnly) items.filter { it.type == null || it.type == TvType.Movie || it.type == TvType.AnimeMovie } else items

    LaunchedEffect(api) {
        if (!api.hasMainPage) return@LaunchedEffect
        busy = true
        try {
            val found = LinkedHashMap<String, SearchResponse>()
            var lastFailure: Throwable? = null
            withContext(Dispatchers.IO) {
                for (page in api.mainPage.take(8)) {
                    try {
                        val home = api.getMainPage(1, MainPageRequest(page.name, page.data, page.horizontalImages))
                        home?.items?.forEach { section -> section.list.forEach { found.putIfAbsent(it.url, it) } }
                    } catch (failure: Throwable) {
                        lastFailure = failure
                    }
                }
            }
            val all = found.values.toList()
            results = keep(all).ifEmpty { all }
            if (results.isEmpty()) {
                val reason = lastFailure?.let { " (${it.javaClass.simpleName}: ${it.message ?: "no details"})" }.orEmpty()
                error = "This provider returned no titles$reason. Try searching."
            }
        } finally {
            busy = false
        }
    }

    target?.let { play ->
        StreamChooser(api, play) { target = null }
        return
    }

    Column(
        Modifier.fillMaxSize().background(Night).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = { if (detail != null) detail = null else onBack() }) { Text("Back", color = Aqua) }
        Text(api.name, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }

        val current = detail
        if (current == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(enabled = query.isNotBlank() && !busy, onClick = { run { results = keep(api.search(query).orEmpty()) } }) { Text("Go") }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(130.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(results) { item ->
                    Column(Modifier.clickable {
                        run {
                            val loaded = api.load(item.url)
                            if (loaded is MovieLoadResponse) target = PlayTarget(loaded.name, loaded.dataUrl)
                            else if (loaded is LiveStreamLoadResponse) target = PlayTarget(loaded.name, loaded.dataUrl)
                            else detail = loaded
                        }
                    }) {
                        Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        } else {
            Text(current.name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            current.plot?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 6) }
            when (current) {
                is MovieLoadResponse -> Button(onClick = { target = PlayTarget(current.name, current.dataUrl) }) { Text("Play") }
                is LiveStreamLoadResponse -> Button(onClick = { target = PlayTarget(current.name, current.dataUrl) }) { Text("Play") }
                is TvSeriesLoadResponse -> EpisodeList(current.episodes) { target = PlayTarget("${current.name} • ${it.name ?: "Episode"}", it.data) }
                is AnimeLoadResponse -> EpisodeList(current.episodes.values.flatten()) { target = PlayTarget("${current.name} • ${it.name ?: "Episode"}", it.data) }
                else -> Text("This content type is not supported yet.", color = Muted)
            }
        }
    }
}

@Composable
private fun EpisodeList(episodes: List<Episode>, onPick: (Episode) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(episodes) { episode ->
            val label = buildString {
                episode.season?.let { append("S$it ") }
                episode.episode?.let { append("E$it ") }
                append(episode.name.orEmpty())
            }.ifBlank { "Episode" }
            Surface(color = SurfaceDark, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onPick(episode) }) {
                Text(label, color = Color.White, modifier = Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun StreamChooser(api: MainAPI, play: PlayTarget, onBack: () -> Unit) {
    val context = LocalContext.current
    val links = remember(play) { mutableStateListOf<ExtractorLink>() }
    var chosen by remember(play) { mutableStateOf<ExtractorLink?>(null) }
    var searching by remember(play) { mutableStateOf(true) }
    var error by remember(play) { mutableStateOf<String?>(null) }
    val preferred = remember { AppPrefs.preferredQuality(context) }
    val ordered = links.toList().sortedBy {
        (if (isSampleLink(it)) 10 else 0) + if (preferred == 0) 0 else if (it.quality == preferred) 0 else if (it.quality in 1 until preferred) 1 else 2
    }

    LaunchedEffect(play) {
        try {
            withContext(Dispatchers.IO) {
                api.loadLinks(play.data, false, { }, { link ->
                    if (link.type == ExtractorLinkType.VIDEO || link.type == ExtractorLinkType.M3U8 || link.type == ExtractorLinkType.DASH) {
                        links.add(link)
                        if (chosen == null && !isSampleLink(link)) chosen = link
                    }
                })
            }
        } catch (exception: Throwable) {
            error = exception.message ?: exception.javaClass.simpleName
        } finally {
            searching = false
        }
        if (chosen == null) chosen = links.toList().sortedBy { if (isSampleLink(it)) 1 else 0 }.firstOrNull()
    }

    chosen?.let { link ->
        LinkPlayer(
            link = link,
            title = play.title,
            onBack = { chosen = null },
            sourceLabels = ordered.map { (it.name.ifBlank { it.source }) + if (it.quality > 0) " · ${it.quality}p" else "" },
            currentSource = ordered.indexOf(link).coerceAtLeast(0),
            onPickSource = { chosen = ordered[it] }
        )
        return
    }

    Column(Modifier.fillMaxSize().background(Night).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack) { Text("Back", color = Aqua) }
        Text(play.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (searching) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
            Text("Finding the best stream…", color = Muted)
        }
        error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }
        if (!searching && links.isEmpty() && error == null) Text("No playable streams were found.", color = Muted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ordered) { link ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { chosen = link }) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(link.name.ifBlank { link.source }, color = Color.White, modifier = Modifier.weight(1f))
                        Text(if (link.quality > 0) "${link.quality}p" else link.type.name, color = Aqua)
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkPlayer(
    link: ExtractorLink,
    title: String,
    onBack: () -> Unit,
    sourceLabels: List<String>,
    currentSource: Int,
    onPickSource: (Int) -> Unit
) {
    val context = LocalContext.current
    val player = remember(link.url) {
        val headers = HashMap(link.headers)
        if (link.referer.isNotBlank()) headers["Referer"] = link.referer
        val dataSource = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)
        val item = MediaItem.Builder().setUri(link.url).apply {
            when (link.type) {
                ExtractorLinkType.M3U8 -> setMimeType(MimeTypes.APPLICATION_M3U8)
                ExtractorLinkType.DASH -> setMimeType(MimeTypes.APPLICATION_MPD)
                else -> Unit
            }
        }.build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(dataSource))
            .build().apply {
                setMediaItem(item)
                playWhenReady = true
                prepare()
            }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    VinodhamPlayer(
        player = player,
        title = title,
        subtitle = link.name.ifBlank { link.source },
        onBack = onBack,
        sourceLabels = sourceLabels,
        currentSource = currentSource,
        onPickSource = onPickSource
    )
}
