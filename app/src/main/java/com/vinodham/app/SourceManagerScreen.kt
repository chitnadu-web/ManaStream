package com.vinodham.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

data class AkashSource(val name: String, val url: String, val type: String, val status: String = "Not checked", val category: String = "Telugu")

private val cloudStreamCatalog = listOf(
    AkashSource("CNC Verse", "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json", "CloudStream repository"),
    AkashSource("Phisher Repo", "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json", "CloudStream repository"),
    AkashSource("cs-Karma", "https://raw.githubusercontent.com/Kraptor123/cs-Karma/refs/heads/master/repo.json", "CloudStream repository"),
    AkashSource("King XtreamIPTV", "https://pastebin.com/raw/Cd2g2tfz", "CloudStream repository")
)

private fun loadSavedSources(context: Context): List<AkashSource> {
    val raw = context.getSharedPreferences("vinodham_sources", Context.MODE_PRIVATE).getString("sources", null) ?: return emptyList()
    return try {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            AkashSource(item.optString("name"), item.optString("url"), item.optString("type"), item.optString("status", "Not checked"), item.optString("category", "Telugu"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveSources(context: Context, sources: List<AkashSource>) {
    val array = org.json.JSONArray()
    sources.forEach { array.put(JSONObject().put("name", it.name).put("url", it.url).put("type", it.type).put("status", it.status).put("category", it.category)) }
    context.getSharedPreferences("vinodham_sources", Context.MODE_PRIVATE).edit().putString("sources", array.toString()).apply()
}

private suspend fun checkSource(source: AkashSource): String = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000; readTimeout = 15000; requestMethod = "GET"
            setRequestProperty("User-Agent", "Vinodham/0.2")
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
                JSONObject(body); "Connected • JSON document valid"
            }
            "CloudStream repository" -> {
                val manifest = JSONObject(body)
                val lists = manifest.optJSONArray("pluginLists")
                if (lists != null && lists.length() > 0) "Repository reachable • " + lists.length() + " plugin catalogue(s) listed"
                else "URL reachable, but CloudStream pluginLists were not found"
            }
            else -> "Repository reachable • metadata only"
        }
    } catch (e: Exception) {
        "Connection failed • ${e.javaClass.simpleName}: ${e.message ?: "unknown error"}"
    } finally { connection?.disconnect() }
}

@Composable
fun SourceManagerScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var url by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var type by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("M3U / M3U8") }
    var category by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("Telugu") }
    var saved by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(loadSavedSources(context)) }
    var checking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var notice by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("Add authorised M3U playlists, CloudStream repositories or EPG feeds.") }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Text("Source Manager", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text("Connect playlists and metadata feeds you are authorised to use.", color = Muted)
        Spacer(Modifier.height(16.dp))
        RemoteSourceSection()
        Spacer(Modifier.height(16.dp))
        Text("CloudStream repositories (discovery only)", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text("These manifests describe CloudStream plugins. Vinodham does not execute CloudStream plugin binaries; compatible integrations must be reviewed and ported separately.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            cloudStreamCatalog.forEach { repo ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(repo.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(if (repo.name.startsWith("King")) "XtreamIPTV • requires your own account" else "CloudStream manifest • metadata only", color = Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = {
                            checking = repo.url
                            coroutineScope.launch {
                                val result = checkSource(repo)
                                notice = "${repo.name}: $result"
                                checking = null
                            }
                        }, enabled = checking != repo.url) { Text(if (checking == repo.url) "Checking…" else "Check") }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add a source", color = Color.White, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Source name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTPS source URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("M3U / M3U8", "CloudStream repository", "JSON catalogue", "XMLTV EPG").forEach { option ->
                        NavChip(option, type == option) { type = option }
                    }
                }
                if (type == "M3U / M3U8") {
                    Text("Playlist category", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Telugu", "Hindi", "English", "Tamil", "Kannada", "Malayalam", "Sports").forEach { option ->
                            NavChip(option, category == option) { category = option }
                        }
                    }
                    Text("Choose the language/category for this playlist. Sports playlists appear under Sports.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {
                    val cleanUrl = url.trim()
                    if (name.isBlank() || !cleanUrl.startsWith("https://")) {
                        notice = "Enter a name and a valid HTTPS URL."
                    } else if (saved.any { it.url == cleanUrl }) {
                        notice = "That source is already saved."
                    } else {
                        val updated = saved + AkashSource(name.trim(), cleanUrl, type, category = if (type == "M3U / M3U8") category else "General")
                        saved = updated
                        saveSources(context, updated)
                        name = ""; url = ""
                        notice = "Source saved. Select Check to test the connection."
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Aqua)) {
                    Text("Add source", color = Night, fontWeight = FontWeight.Bold)
                }
                Text(notice, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Your sources", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        if (saved.isEmpty()) {
            Text("No custom sources added yet.", color = Muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            saved.forEachIndexed { index, source ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(source.name, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${source.type} • ${source.category}", color = Aqua, style = MaterialTheme.typography.labelSmall)
                        Text(source.url, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        Text(source.status, color = if (source.status.startsWith("Connected") || source.status.startsWith("Repository reachable")) Aqua else Muted, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled = checking != source.url, onClick = {
                                checking = source.url
                                coroutineScope.launch {
                                    val result = checkSource(source)
                                    val updated = saved.toMutableList()
                                    updated[index] = source.copy(status = result)
                                    saved = updated
                                    saveSources(context, updated)
                                    checking = null
                                }
                            }) { Text(if (checking == source.url) "Checking…" else "Check") }
                            TextButton(onClick = {
                                val updated = saved.filterIndexed { i, _ -> i != index }
                                saved = updated
                                saveSources(context, updated)
                            }) { Text("Remove", color = Color(0xFFFF9B75)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

    }
}

@Composable
private fun NavChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(color = if (active) Aqua else SurfaceRaised, shape = RoundedCornerShape(30.dp), modifier = Modifier.clickable { onClick() }) {
        Text(label, color = if (active) Night else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontWeight = FontWeight.Bold)
    }
}
