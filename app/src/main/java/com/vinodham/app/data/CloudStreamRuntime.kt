package com.vinodham.app.data

import android.content.Context
import com.lagradost.api.setContext
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.plugins.BasePlugin
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.util.zip.ZipFile

internal object CloudStreamRuntime {
    private const val MAX_MANIFEST_BYTES = 64 * 1024
    private var initialized = false

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        synchronized(APIHolder.allProviders) {
            check(APIHolder.allProviders.isEmpty()) {
                "CloudStream providers cannot be initialized without an approval gate."
            }
            setContext(WeakReference<Any>(context.applicationContext))
            com.lagradost.cloudstream3.CloudStreamApp.context = context.applicationContext
            APIHolder.initAll()
        }
        initialized = true
    }

    fun inspectPackage(file: File): BasePlugin.Manifest {
        val text = ZipFile(file).use { archive ->
            val entries = archive.entries().asSequence().filter { it.name == "manifest.json" }.take(2).toList()
            require(entries.size == 1 && !entries.single().isDirectory) {
                "Provider package must contain exactly one manifest.json."
            }
            archive.getInputStream(entries.single()).use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= MAX_MANIFEST_BYTES) {
                        "Provider manifest is too large."
                    }
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }
        }
        val json = JSONObject(text)
        val className = json.getString("pluginClassName")
        require(className.isNotBlank()) { "Provider manifest has no plugin class." }
        return BasePlugin.Manifest().apply {
            pluginClassName = className
            name = if (json.isNull("name")) null else json.getString("name")
            version = if (json.isNull("version")) null else json.getInt("version")
            requiresResources = if (json.isNull("requiresResources")) false else json.getBoolean("requiresResources")
        }
    }
}
