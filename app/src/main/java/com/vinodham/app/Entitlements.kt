package com.vinodham.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** What the signed-in PIN may see. Unrestricted PINs (the default) see every enabled playlist and plugin. */
internal object Entitlements {
    @Volatile private var restricted = false
    @Volatile private var sourceIds: Set<String> = emptySet()
    @Volatile private var pluginIds: Set<String> = emptySet()

    fun allowsSource(id: String?): Boolean = !restricted || (id != null && id in sourceIds)
    fun allowsPlugin(id: String?): Boolean = !restricted || (id != null && id in pluginIds)

    fun apply(json: String) {
        val o = JSONObject(json)
        restricted = o.optBoolean("restricted", false)
        sourceIds = ids(o.optJSONArray("source_ids"))
        pluginIds = ids(o.optJSONArray("plugin_ids"))
    }

    private fun ids(a: JSONArray?): Set<String> = if (a == null) emptySet() else (0 until a.length()).map { a.getString(it).lowercase() }.toSet()

    /** Fetches this PIN's assignment; falls back to the last saved copy when offline. */
    suspend fun refresh(context: Context, code: String) = withContext(Dispatchers.IO) {
        try {
            val c = (URL("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/get_access_assignments").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 15000
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                c.outputStream.use { it.write(JSONObject().put("p_code", code).toString().toByteArray()) }
                if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
                val body = c.inputStream.bufferedReader().use { it.readText() }
                apply(body)
                AppPrefs.saveEntitlements(context, body)
            } finally {
                c.disconnect()
            }
        } catch (_: Exception) {
            // Function not deployed yet (migration 013) or offline: use the cached copy, otherwise stay unrestricted.
            AppPrefs.entitlements(context)?.let { runCatching { apply(it) } }
        }
    }
}
