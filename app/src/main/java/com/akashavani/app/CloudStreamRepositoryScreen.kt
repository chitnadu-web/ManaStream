package com.akashavani.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class CsRepoSource(val name: String, val manifestUrl: String)
private data class CsPluginInfo(
    val repository: String,
    val name: String,
    val internalName: String,
    val description: String,
    val language: String,
    val version: Int,
    val apiVersion: Int,
    val status: Int,
    val size: Long,
    val sha256: String,
    val packageUrl: String,
    val authors: String
)

private fun openHttps(url: String): HttpURLConnection {
    require(url.startsWith("https://", true)) { "Only HTTPS repository URLs are accepted." }
    return (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 12000
        readTimeout = 20000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Akashavani/1.0")
        setRequestProperty("Accept", "application/json, text/plain, */*")
    }
}

private suspend fun getJsonText(url: String): String = withContext(Dispatchers.IO) {
    val connection = openHttps(url)
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("HTTP $status")
        connection.inputStream.bufferedReader().use { it.readText().take(4_000_000) }
    } finally { connection.disconnect() }
}

private suspend fun getConfiguredCloudStreamRepos(context: Context): Pair<List<CsRepoSource>, List<String>> = withContext(Dispatchers.IO) {
    val collected = mutableListOf<CsRepoSource>()
    val errors = mutableListOf<String>()
    try {
        val raw = context.getSharedPreferences("akashavani_sources", Context.MODE_PRIVATE).getString("sources", null)
        val saved = JSONArray(raw ?: "[]")
        for (i in 0 until saved.length()) {
            val row = saved.optJSONObject(i) ?: continue
            if (row.optString("type") == "CloudStream repository") {
                val url = row.optString("url").trim()
                if (url.startsWith("https://", true)) collected += CsRepoSource(row.optString("name").ifBlank { "CloudStream repository" }, url)
            }
        }
    } catch (e: Exception) {
        errors += "Saved repositories could not be read: ${e.message ?: "invalid saved data"}"
    }
    val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=name,url&enabled=eq.true&type=eq.CloudStream%20repository&order=name.asc")
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 18000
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
            if (url.startsWith("https://", true)) CsRepoSource(row.optString("name").ifBlank { "CloudStream repository" }, url) else null
        }
    } catch (e: Exception) {
        errors += "Backend repository catalogue unavailable: ${e.message ?: "connection error"}"
    } finally { connection.disconnect() }
    collected.distinctBy { it.manifestUrl } to errors
}

private suspend fun loadCloudStreamPlugins(context: Context): Pair<List<CsPluginInfo>, List<String>> {
    val (repositories, sourceErrors) = getConfiguredCloudStreamRepos(context)
    if (repositories.isEmpty()) return emptyList<CsPluginInfo>() to
        (sourceErrors + "No enabled or locally saved CloudStream repositories are configured.")
    val plugins = mutableListOf<CsPluginInfo>()
    val errors = sourceErrors.toMutableList()
    for (source in repositories) {
        try {
            val manifest = JSONObject(getJsonText(source.manifestUrl))
            val lists = manifest.optJSONArray("pluginLists") ?: JSONArray()
            if (lists.length() == 0) {
                errors += source.name + ": manifest has no pluginLists"
                continue
            }
            for (i in 0 until lists.length()) {
                val listUrl = lists.optString(i)
                if (!listUrl.startsWith("https://", true)) continue
                val rows = JSONArray(getJsonText(listUrl))
                for (j in 0 until rows.length()) {
                    val row = rows.optJSONObject(j) ?: continue
                    val packageUrl = row.optString("url")
                    if (!packageUrl.startsWith("https://", true)) continue
                    val authors = row.optJSONArray("authors")
                    plugins += CsPluginInfo(
                        source.name,
                        row.optString("name", row.optString("internalName")),
                        row.optString("internalName"),
                        row.optString("description"),
                        row.optString("language", "unspecified"),
                        row.optInt("version"),
                        row.optInt("apiVersion"),
                        row.optInt("status", -1),
                        row.optLong("fileSize"),
                        row.optString("fileHash"),
                        packageUrl,
                        if (authors == null) "" else (0 until authors.length()).joinToString { authors.optString(it) }
                    )
                }
            }
        } catch (e: Exception) {
            errors += source.name + ": " + (e.message ?: "could not load repository")
        }
    }
    return plugins.distinctBy { it.internalName.ifBlank { it.packageUrl } } to errors
}

@Composable
fun CloudStreamRepositoryScreen() {
    var plugins by remember { mutableStateOf<List<CsPluginInfo>>(emptyList()) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun refresh() {
        scope.launch {
            loading = true
            errors = emptyList()
            try {
                val result = loadCloudStreamPlugins(context)
                plugins = result.first
                errors = result.second
            } catch (e: Exception) {
                errors = listOf(e.message ?: "Unable to load CloudStream repositories")
            } finally {
                loaded = true
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val filtered = plugins.filter {
        it.name.contains(query, true) || it.description.contains(query, true) ||
            it.language.contains(query, true) || it.repository.contains(query, true)
    }

    Column(Modifier.fillMaxSize().background(Night).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CLOUDSTREAM", color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("Provider repositories", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("${plugins.size} providers from your enabled repositories", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "Loading…" else "Refresh", color = Aqua) }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search providers") })
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        errors.forEach { Text(it, color = Color(0xFFFFB36B), style = MaterialTheme.typography.bodySmall) }
        if (loaded && plugins.isEmpty() && errors.isEmpty()) Text("No provider entries were found.", color = Muted)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(filtered, key = { it.repository + "|" + it.internalName + "|" + it.packageUrl }) { plugin ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plugin.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("v${plugin.version}", color = Aqua, fontWeight = FontWeight.Bold)
                        }
                        Text(plugin.repository, color = Aqua, style = MaterialTheme.typography.labelSmall)
                        if (plugin.description.isNotBlank()) Text(plugin.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(listOf(plugin.language.uppercase(), "API ${plugin.apiVersion}", if (plugin.size > 0) "${plugin.size / 1024} KB" else "").filter { it.isNotBlank() }.joinToString(" • "), color = Muted, style = MaterialTheme.typography.labelSmall)
                        if (plugin.authors.isNotBlank()) Text("Author: ${plugin.authors}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        if (plugin.sha256.isNotBlank()) Text("SHA-256: ${plugin.sha256}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Text("Catalogue only • provider code is not executed in this build", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Text("CloudStream .cs3 files contain executable Android code. Only enable reviewed providers and sources you are authorised to use.", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
