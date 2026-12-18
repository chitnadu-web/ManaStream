package com.vinodham.app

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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private data class RemoteAkashSource(
    val id: String,
    val name: String,
    val url: String,
    val type: String,
    val category: String
)

private suspend fun fetchRemoteAkashSources(): List<RemoteAkashSource> = withContext(Dispatchers.IO) {
    val endpoint = URL("${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog?select=id,name,url,type,category&enabled=eq.true&order=name.asc")
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("Supabase returned HTTP $status")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(body)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            RemoteAkashSource(
                id = item.optString("id"),
                name = item.optString("name"),
                url = item.optString("url"),
                type = item.optString("type"),
                category = item.optString("category", "General")
            )
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun RemoteSourceSection() {
    var sources by remember { mutableStateOf<List<RemoteAkashSource>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Supabase Storage playlists are loaded from language folders.") }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            try {
                sources = fetchRemoteAkashSources()
                message = "Updated from Supabase • ${sources.size} enabled sources"
            } catch (e: Exception) {
                message = "Remote catalogue unavailable • ${e.message ?: "connection error"}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Remote catalogue", color = Color.White, fontWeight = FontWeight.Bold)
                TextButton(onClick = { refresh() }, enabled = !loading) {
                    Text(if (loading) "Refreshing…" else "Refresh", color = Aqua)
                }
            }
            Text(message, color = Muted, style = MaterialTheme.typography.bodySmall)
            Text("Upload files to Storage → playlists → Telugu, Hindi, English, Tamil, Kannada, Malayalam or Sports. Only categories containing playlists appear in Live TV.", color = Muted, style = MaterialTheme.typography.bodySmall)
            if (sources.isEmpty() && !loading) {
                Text("No registered URL playlists. Live TV also checks the playlists bucket for M3U/M3U8 files inside language folders.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            sources.forEach { source ->
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(source.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${source.category} • ${source.type}", color = Aqua, style = MaterialTheme.typography.labelSmall)
                    Text(source.url, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }
    }
}
