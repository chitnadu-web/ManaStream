package com.vinodham.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vinodham.app.data.ApprovedPluginCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class AppUpdate(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String)

private suspend fun fetchLatestUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
    val url = URL("${BuildConfig.SUPABASE_URL}/rest/v1/app_updates?select=version_code,version_name,apk_url,notes&order=version_code.desc&limit=1")
    val c = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 15000
        setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
    }
    try {
        if (c.responseCode !in 200..299) error("Update check failed (HTTP ${c.responseCode})")
        val rows = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
        if (rows.length() == 0) null else rows.getJSONObject(0).let {
            AppUpdate(it.getInt("version_code"), it.getString("version_name"), it.getString("apk_url"), it.optString("notes"))
        }
    } finally {
        c.disconnect()
    }
}

private suspend fun downloadApk(context: android.content.Context, update: AppUpdate, onProgress: (Int) -> Unit): File =
    withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val target = File(dir, "Vinodham-${update.versionCode}.apk")
        var current = URL(update.apkUrl)
        var connection: HttpURLConnection
        var hops = 0
        while (true) {
            connection = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 30000
                instanceFollowRedirects = false
            }
            if (connection.responseCode in 300..399 && hops++ < 5) {
                current = URL(current, connection.getHeaderField("Location"))
                connection.disconnect()
            } else break
        }
        try {
            if (connection.responseCode !in 200..299) error("Download failed (HTTP ${connection.responseCode})")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress((done * 100 / total).toInt())
                    }
                }
            }
            target
        } finally {
            connection.disconnect()
        }
    }

private fun installApk(context: android.content.Context, file: File): String? {
    if (!context.packageManager.canRequestPackageInstalls()) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Allow Vinodham to install apps, then press Update again."
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return null
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var pinOk by remember { mutableStateOf(AppPrefs.settingsPin(context) == null) }
    if (!pinOk) {
        var entry by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf(false) }
        Column(modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settings are locked", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = entry, onValueChange = { entry = it.filter(Char::isDigit).take(8); wrong = false },
                label = { Text("PIN") }, singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
            )
            if (wrong) Text("Wrong PIN.", color = androidx.compose.ui.graphics.Color(0xFFFF9B75))
            Button(onClick = { if (entry == AppPrefs.settingsPin(context)) pinOk = true else wrong = true }, colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night)) { Text("Unlock") }
        }
        return
    }
    SettingsContent(modifier)
}

@Composable
private fun SettingsContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quality by remember { mutableStateOf(AppPrefs.preferredQuality(context)) }
    var autoPick by remember { mutableStateOf(AppPrefs.autoPickStream(context)) }
    var subtitle by remember { mutableStateOf(AppPrefs.subtitleScale(context)) }
    var hideAdult by remember { mutableStateOf(AppPrefs.hideAdult(context)) }
    var keepOn by remember { mutableStateOf(AppPrefs.keepScreenOn(context)) }
    var pinText by remember { mutableStateOf("") }
    var hasPin by remember { mutableStateOf(AppPrefs.settingsPin(context) != null) }
    var status by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1) }
    var note by remember { mutableStateOf("") }

    fun check() {
        scope.launch {
            busy = true
            status = "Checking for updates…"
            try {
                val latest = fetchLatestUpdate()
                if (latest != null && latest.versionCode > BuildConfig.VERSION_CODE) {
                    update = latest
                    status = "Version ${latest.versionName} is available."
                } else {
                    update = null
                    status = "You are on the latest version."
                }
            } catch (e: Exception) {
                status = e.message ?: "Could not check for updates."
            }
            busy = false
        }
    }

    LaunchedEffect(Unit) { check() }

    Column(modifier.verticalScroll(rememberScrollState()).background(Night).padding(horizontal = 24.dp, vertical = 30.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("YOUR EXPERIENCE", color = Aqua, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.8.sp)
        Text("Make it yours.", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.headlineLarge)

        SettingsCard("App update") {
            Text("Installed: ${BuildConfig.VERSION_NAME}", color = Muted)
            Text(status, color = androidx.compose.ui.graphics.Color.White)
            update?.let { u ->
                if (u.notes.isNotBlank()) Text(u.notes, color = Muted, style = MaterialTheme.typography.bodySmall)
                if (progress in 0..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            }
            if (note.isNotBlank()) Text(note, color = Aqua)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { check() }, enabled = !busy) { Text("Check for updates") }
                update?.let { u ->
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                note = ""
                                try {
                                    progress = 0
                                    val file = downloadApk(context, u) { progress = it }
                                    progress = -1
                                    note = installApk(context, file) ?: "Opening installer…"
                                } catch (e: Exception) {
                                    progress = -1
                                    note = e.message ?: "Update failed."
                                }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night)
                    ) { Text("Update now", fontWeight = FontWeight.Bold) }
                }
            }
        }

        SettingsCard("Playback") {
            Text("Preferred quality", color = androidx.compose.ui.graphics.Color.White)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Auto", 1080 to "1080p", 720 to "720p", 480 to "480p").forEach { (value, label) ->
                    FilterChip(selected = quality == value, onClick = { quality = value; AppPrefs.setPreferredQuality(context, value) }, label = { Text(label) })
                }
            }
            ToggleRow("Auto-play best stream", "Skip the stream list and start the best match.", autoPick) { autoPick = it; AppPrefs.setAutoPickStream(context, it) }
            ToggleRow("Keep screen on while playing", "", keepOn) { keepOn = it; AppPrefs.setKeepScreenOn(context, it) }
            Text("Subtitle size", color = androidx.compose.ui.graphics.Color.White)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.04f to "Small", 0.0533f to "Medium", 0.07f to "Large", 0.09f to "Extra large").forEach { (value, label) ->
                    FilterChip(selected = subtitle == value, onClick = { subtitle = value; AppPrefs.setSubtitleScale(context, value) }, label = { Text(label) })
                }
            }
        }

        SettingsCard("Content & security") {
            ToggleRow("Hide adult content", "Hides playlist entries marked adult.", hideAdult) { hideAdult = it; AppPrefs.setHideAdult(context, it) }
            Text(if (hasPin) "Settings are protected by a PIN." else "Set a PIN (4-8 digits) to lock this Settings screen.", color = Muted)
            if (!hasPin) {
                OutlinedTextField(
                    value = pinText, onValueChange = { pinText = it.filter(Char::isDigit).take(8) },
                    label = { Text("New PIN") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
                )
                OutlinedButton(enabled = pinText.length >= 4, onClick = { AppPrefs.setSettingsPin(context, pinText); hasPin = true; pinText = ""; note = "PIN set." }) { Text("Set PIN") }
            } else {
                OutlinedButton(onClick = { AppPrefs.setSettingsPin(context, null); hasPin = false; note = "PIN removed." }) { Text("Remove PIN") }
            }
            OutlinedButton(onClick = {
                AppPrefs.clearAccess(context)
                (context as? android.app.Activity)?.recreate()
            }) { Text("Sign out (remove access code)") }
        }

        SettingsCard("Storage") {
            Text("Clear downloaded update files and cached images.", color = Muted)
            OutlinedButton(onClick = {
                context.cacheDir.deleteRecursively()
                note = "Cache cleared."
            }) { Text("Clear cache") }
        }

        SettingsCard("Plugins") {
            Text("Plugins are managed from the admin page. Reset removes installed plugins; they download again when you open a tab. Restart the app afterwards.", color = Muted)
            OutlinedButton(onClick = {
                val ok = ApprovedPluginCatalog.pluginDirectory(context).listFiles()?.all { it.delete() } ?: true
                note = if (ok) "Plugins reset. Restart the app." else "Some plugin files could not be removed."
            }) { Text("Reset plugins") }
        }

        SettingsCard("About") {
            Text("Vinodham ${BuildConfig.VERSION_NAME}", color = androidx.compose.ui.graphics.Color.White)
            Text("Powered by CloudStream plugins. Licensed under GPL-3.0.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = androidx.compose.ui.graphics.Color.White)
            if (subtitle.isNotBlank()) Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Aqua, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
