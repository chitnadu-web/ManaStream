package com.vinodham.app.data

import android.content.Context
import android.system.Os
import com.vinodham.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

internal data class ApprovedPlugin(
    val id: String,
    val repositoryName: String,
    val internalName: String,
    val displayName: String,
    val description: String,
    val language: String,
    val version: Int,
    val apiVersion: Int,
    val downloadUrl: String,
    val sha256: String
)

internal data class SelectedPlugin(val internalName: String, val displayName: String, val downloadUrl: String, val tab: String, val id: String = "")

internal object ApprovedPluginCatalog {
    private const val TABLE = "cloudstream_plugin_catalog"
    private const val SELECT =
        "id,repository_name,internal_name,display_name,description,language,version,api_version,download_url,sha256"
    private const val MAX_REDIRECTS = 5

    suspend fun fetch(): List<ApprovedPlugin> = withContext(Dispatchers.IO) {
        val endpoint = tableUrl("select=$SELECT&enabled=eq.true&reviewed=eq.true&order=display_name.asc")
        val connection = openSupabase(endpoint)
        try {
            val response = readSuccessfulResponse(connection)
            parsePlugins(JSONArray(response))
        } finally {
            connection.disconnect()
        }
    }

    /** Plugins the admin picked in the backend: installed automatically by the app. */
    suspend fun fetchSelected(): List<SelectedPlugin> = withContext(Dispatchers.IO) {
        val endpoint = URL(
            "${BuildConfig.SUPABASE_URL}/rest/v1/cs_plugins" +
                "?select=id,internal_name,display_name,download_url,tab&enabled=eq.true&order=display_name.asc"
        )
        val connection = openSupabase(endpoint)
        try {
            val rows = JSONArray(readSuccessfulResponse(connection))
            (0 until rows.length()).map { rows.getJSONObject(it) }.map {
                SelectedPlugin(it.getString("internal_name"), it.getString("display_name"), it.getString("download_url"), it.getString("tab"), it.optString("id").lowercase())
            }.filter { it.downloadUrl.startsWith("https://") }.filter { com.vinodham.app.Entitlements.allowsPlugin(it.id) }
        } finally {
            connection.disconnect()
        }
    }

    /** Repository manifest URLs the backend admin has enabled: (name, manifestUrl). */
    suspend fun fetchEnabledRepositories(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val endpoint = URL(
            "${BuildConfig.SUPABASE_URL}/rest/v1/source_catalog" +
                "?select=name,url&enabled=eq.true&type=eq.CloudStream%20repository&order=name.asc"
        )
        val connection = openSupabase(endpoint)
        try {
            val rows = JSONArray(readSuccessfulResponse(connection))
            (0 until rows.length()).map { rows.getJSONObject(it) }
                .map { it.getString("name") to it.getString("url") }
                .filter { it.second.startsWith("https://") }
        } finally {
            connection.disconnect()
        }
    }

    fun pluginDirectory(context: Context): File =
        File(context.filesDir, "cloudstream-plugins").also { directory ->
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("Could not create the provider storage directory.")
            }
        }

    // Catalogue rows are reviewed in the backend, so the app installs them as listed.
    suspend fun install(context: Context, plugin: ApprovedPlugin): File =
        installFromUrl(context, plugin.id, plugin.downloadUrl)

    suspend fun installFromUrl(context: Context, key: String, downloadUrl: String): File =
        withContext(Dispatchers.IO) {
            val directory = pluginDirectory(context)
            val destination = File(directory, "${sha256(key.toByteArray())}.cs3")
            val temporary = File.createTempFile("provider-", ".tmp", directory)
            try {
                downloadDigest(downloadUrl, temporary)
                CloudStreamRuntime.inspectPackage(temporary)
                if (destination.exists()) {
                    destination.setWritable(true)
                    destination.delete()
                }
                Os.rename(temporary.absolutePath, destination.absolutePath)
                destination
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        }

    fun installedFile(context: Context, plugin: ApprovedPlugin): File? = installedFile(context, plugin.id)

    fun installedFile(context: Context, key: String): File? =
        File(pluginDirectory(context), "${sha256(key.toByteArray())}.cs3").takeIf { it.exists() }

    private fun tableUrl(query: String): URL =
        URL("${BuildConfig.SUPABASE_URL}/rest/v1/$TABLE?$query")

    private fun openSupabase(endpoint: URL): HttpURLConnection =
        (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
            setRequestProperty("Accept", "application/json")
        }

    private fun readSuccessfulResponse(connection: HttpURLConnection): String {
        val status = connection.responseCode
        if (status !in 200..299) {
            throw IllegalStateException("Supabase returned HTTP $status for the approved provider catalogue.")
        }
        return connection.inputStream.bufferedReader().use { it.readText() }
    }

    private fun parsePlugins(rows: JSONArray): List<ApprovedPlugin> =
        (0 until rows.length()).map { index ->
            val row: JSONObject = rows.getJSONObject(index)
            val plugin = ApprovedPlugin(
                id = row.getString("id"),
                repositoryName = row.getString("repository_name"),
                internalName = row.getString("internal_name"),
                displayName = row.getString("display_name"),
                description = row.optString("description"),
                language = row.optString("language", "unspecified"),
                version = row.getInt("version"),
                apiVersion = row.getInt("api_version"),
                downloadUrl = row.getString("download_url"),
                sha256 = row.getString("sha256")
            )
            require(plugin.id.isNotBlank() && plugin.internalName.isNotBlank() && plugin.displayName.isNotBlank()) {
                "Approved provider catalogue contains an incomplete record."
            }
            require(URL(plugin.downloadUrl).protocol.equals("https", ignoreCase = true)) {
                "Approved provider '${plugin.displayName}' has a non-HTTPS download URL."
            }
            require(isValidSha256(plugin.sha256)) {
                "Approved provider '${plugin.displayName}' has an invalid SHA-256 value."
            }
            plugin
        }

    private fun downloadDigest(downloadUrl: String, destination: File): ByteArray {
        var currentUrl = URL(downloadUrl)
        repeat(MAX_REDIRECTS + 1) { redirect ->
            require(currentUrl.protocol.equals("https", ignoreCase = true)) {
                "Provider download redirects must remain on HTTPS."
            }
            val connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Vinodham/1.0")
                setRequestProperty("Accept", "application/octet-stream, application/zip, */*")
            }
            try {
                val status = connection.responseCode
                if (status in 300..399) {
                    if (redirect == MAX_REDIRECTS) {
                        throw IllegalStateException("Provider download exceeded the redirect limit.")
                    }
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("Provider download returned a redirect without a location.")
                    currentUrl = URL(currentUrl, location)
                } else {
                    if (status !in 200..299) {
                        throw IllegalStateException("Provider download returned HTTP $status.")
                    }
                    val digest = MessageDigest.getInstance("SHA-256")
                    connection.inputStream.use { input ->
                        destination.outputStream().buffered().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    return digest.digest()
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IllegalStateException("Provider download did not complete.")
    }
}

internal fun isValidSha256(value: String): Boolean =
    normalizeSha256(value) != null

internal fun matchesSha256Digest(actualDigest: ByteArray, expectedHash: String): Boolean {
    val expected = normalizeSha256(expectedHash) ?: return false
    val expectedBytes = ByteArray(expected.length / 2) { index ->
        expected.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
    return MessageDigest.isEqual(actualDigest, expectedBytes)
}

private fun normalizeSha256(value: String): String? {
    val trimmed = value.trim()
    val hex = if (trimmed.startsWith("sha256-", ignoreCase = true)) trimmed.substring(7) else trimmed
    if (hex.length != 64 || hex.any { it.digitToIntOrNull(16) == null }) return null
    return hex.lowercase(Locale.ROOT)
}

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
