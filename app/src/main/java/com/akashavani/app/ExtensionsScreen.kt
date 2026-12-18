package com.akashavani.app

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import com.akashavani.app.data.ApprovedPluginCatalog
import com.akashavani.app.data.CloudStreamPluginLoader
import com.akashavani.app.data.CloudStreamRuntime
import com.lagradost.cloudstream3.MainAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class ExtensionEntry(
    val name: String, val internalName: String, val description: String,
    val language: String, val version: Int, val apiVersion: Int,
    val status: Int, val fileSize: Long, val fileHash: String,
    val url: String, val tvTypes: List<String>, val authors: List<String>
)
private data class ExtensionCatalogue(val name: String, val description: String, val entries: List<ExtensionEntry>)

private suspend fun getHttpsText(address: String): String = withContext(Dispatchers.IO) {
    require(address.startsWith("https://")) { "Only HTTPS URLs are accepted" }
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 12000
        readTimeout = 18000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Akashavani/0.4")
        setRequestProperty("Accept", "application/json, text/plain, */*")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("Server returned HTTP " + code)
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally { connection.disconnect() }
}

private fun JSONArray.asStrings(): List<String> =
    (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

private suspend fun loadRepository(manifestUrl: String): List<ExtensionEntry> {
    val manifest = JSONObject(getHttpsText(manifestUrl))
    val pluginLists = manifest.optJSONArray("pluginLists") ?: return emptyList()
    return (0 until pluginLists.length()).flatMap { listIndex ->
        val json = JSONArray(getHttpsText(pluginLists.optString(listIndex)))
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val packageUrl = item.optString("url")
            if (!packageUrl.startsWith("https://")) return@mapNotNull null
            ExtensionEntry(
                item.optString("name", item.optString("internalName")),
                item.optString("internalName"),
                item.optString("description"),
                item.optString("language", "unspecified"),
                item.optInt("version"), item.optInt("apiVersion"),
                item.optInt("status", -1), item.optLong("fileSize"),
                item.optString("fileHash"), packageUrl,
                item.optJSONArray("tvTypes")?.asStrings().orEmpty(),
                item.optJSONArray("authors")?.asStrings().orEmpty()
            )
        }
    }
}

// Repositories are managed in the Supabase backend; the app only reads the enabled ones.
private suspend fun loadBackendCatalogue(): ExtensionCatalogue {
    val repositories = ApprovedPluginCatalog.fetchEnabledRepositories()
    if (repositories.isEmpty()) throw IllegalStateException("No repositories are enabled in the backend yet.")
    val entries = repositories.flatMap { (_, url) -> runCatching { loadRepository(url) }.getOrDefault(emptyList()) }
    return ExtensionCatalogue(
        "Backend repositories",
        repositories.joinToString { it.first },
        entries.distinctBy { it.internalName.ifBlank { it.name } }
    )
}

@Composable
private fun ExtensionInstallControls(key: String, url: String, onOpen: (MainAPI) -> Unit, onInstalled: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apis by remember(key) { mutableStateOf<List<MainAPI>?>(null) }
    var status by remember(key) { mutableStateOf("") }
    var busy by remember(key) { mutableStateOf(false) }

    fun load(reload: Boolean) {
        scope.launch {
            busy = true
            try {
                val file = ApprovedPluginCatalog.installedFile(context, key) ?: return@launch
                apis = withContext(Dispatchers.IO) {
                    if (reload) CloudStreamPluginLoader.reload(context, file) else CloudStreamPluginLoader.providersFor(context, file)
                }
                status = ""
                if (reload) apis?.firstOrNull()?.let { onInstalled(tabsFor(it).first()) }
            } catch (e: Throwable) {
                status = e.message ?: "Provider failed to load."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(key) {
        CloudStreamRuntime.initialize(context)
        if (ApprovedPluginCatalog.installedFile(context, key) != null) load(false)
    }

    val loaded = apis
    if (loaded == null) {
        Button(enabled = !busy, onClick = {
            scope.launch {
                busy = true
                status = "Installing…"
                try {
                    CloudStreamRuntime.initialize(context)
                    ApprovedPluginCatalog.installFromUrl(context, key, url)
                    busy = false
                    load(true)
                } catch (e: Throwable) {
                    status = e.message ?: "Install failed."
                    busy = false
                }
            }
        }) { Text(if (busy) "Working…" else "Install") }
    } else {
        loaded.forEach { api -> Button(onClick = { onOpen(api) }) { Text("Open ${api.name}") } }
        if (loaded.isEmpty()) Text("Installed, but it registered no providers.", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    if (status.isNotBlank()) Text(status, color = Gold, style = MaterialTheme.typography.labelSmall)
}

@Composable
fun ExtensionsScreen(onInstalled: (String) -> Unit = {}) {
    var catalogue by remember { mutableStateOf<ExtensionCatalogue?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var browsing by remember { mutableStateOf<MainAPI?>(null) }
    browsing?.let { api ->
        ProviderBrowser(api) { browsing = null }
        return
    }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try { catalogue = loadBackendCatalogue() }
            catch (e: Exception) { error = e.message ?: "Unable to load catalogue" }
            finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val filtered = catalogue?.entries.orEmpty().filter {
        it.name.contains(query, true) || it.description.contains(query, true) ||
            it.language.contains(query, true) || it.tvTypes.any { type -> type.contains(query, true) }
    }

    Column(Modifier.fillMaxSize().background(Night).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("EXTENSIONS", color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("CloudStream repositories", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Browse provider catalogue metadata.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { refresh() }, enabled = !loading) {
                Text(if (loading) "Loading…" else "↻ Refresh", color = Aqua)
            }
        }
        Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(catalogue?.name ?: "CNC Repository", color = Color.White, fontWeight = FontWeight.Bold)
                Text(catalogue?.description ?: "Repository catalogue", color = Muted, style = MaterialTheme.typography.bodySmall)
                Text("Install a provider to browse and play from it", color = Aqua, style = MaterialTheme.typography.labelSmall)
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Search extensions") },
            placeholder = { Text("Name, language or content type") }
        )
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text("Could not load repository: " + it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }
        if (catalogue != null) Text(filtered.size.toString() + " of " + catalogue!!.entries.size + " extensions", color = Muted, style = MaterialTheme.typography.labelMedium)

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.internalName.ifBlank { it.name } }) { entry ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("v" + entry.version, color = Aqua, fontWeight = FontWeight.Bold)
                        }
                        if (entry.description.isNotBlank()) Text(entry.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(
                            listOf(entry.language.uppercase(), entry.tvTypes.joinToString(), "API " + entry.apiVersion)
                                .filter { it.isNotBlank() }.joinToString("  •  "),
                            color = Color(0xFFB8C7D8), style = MaterialTheme.typography.labelSmall
                        )
                        Text("Author: " + entry.authors.joinToString().ifBlank { "Not listed" } +
                            "  •  Status: " + when (entry.status) { 1 -> "listed"; 3 -> "check status"; 0 -> "disabled"; else -> "unknown" },
                            color = Muted, style = MaterialTheme.typography.labelSmall)
                        Text("Package size: " + if (entry.fileSize > 0) (entry.fileSize / 1024).toString() + " KB" else "not listed",
                            color = Muted, style = MaterialTheme.typography.labelSmall)
                        ExtensionInstallControls(entry.internalName.ifBlank { entry.name }, entry.url, onOpen = { browsing = it }, onInstalled = onInstalled)
                    }
                }
            }
        }
    }
}
