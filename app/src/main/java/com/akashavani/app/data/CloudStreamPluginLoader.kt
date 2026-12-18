package com.akashavani.app.data

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import dalvik.system.PathClassLoader
import org.json.JSONObject
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Loads installed .cs3 packages and exposes the providers they register. Adapted from Hikari's Cs3PluginManager (GPL-3.0). */
internal object CloudStreamPluginLoader {
    private const val LOAD_TIMEOUT_SECONDS = 45L
    private val executor = Executors.newCachedThreadPool { r -> Thread(r, "cs3-load").apply { isDaemon = true } }
    private val loaded = HashMap<String, List<MainAPI>>()

    @Synchronized
    fun providersFor(context: Context, file: File): List<MainAPI> {
        loaded[file.absolutePath]?.let { return it }
        val apis = loadFile(context, file)
        loaded[file.absolutePath] = apis
        return apis
    }

    @Synchronized
    fun reload(context: Context, file: File): List<MainAPI> {
        loaded.remove(file.absolutePath)
        synchronized(APIHolder.allProviders) {
            APIHolder.allProviders.removeAll { it.sourcePlugin == file.absolutePath }
        }
        return providersFor(context, file)
    }

    // Plugins cast the context to AppCompatActivity, so hand them the real activity.
    private fun activityOf(context: Context): android.app.Activity? {
        var c: Context? = context
        while (c is android.content.ContextWrapper) {
            if (c is android.app.Activity) return c
            c = c.baseContext
        }
        return null
    }

    private fun loadFile(context: Context, file: File): List<MainAPI> {
        val path = file.absolutePath
        // Android 14+ refuses to load writable dex files.
        file.setReadOnly()

        val classLoader = PathClassLoader(path, context.classLoader)
        val manifestText = classLoader.getResourceAsStream("manifest.json")
            ?.use { InputStreamReader(it).readText() }
            ?: throw IllegalStateException("${file.name} has no manifest.json")
        val manifestJson = JSONObject(manifestText)
        val className = manifestJson.getString("pluginClassName")
        val requiresResources = manifestJson.optBoolean("requiresResources", false)

        @Suppress("UNCHECKED_CAST")
        val instance = (classLoader.loadClass(className) as Class<out BasePlugin>)
            .getDeclaredConstructor()
            .newInstance()
        instance.filename = path

        if (requiresResources && instance is Plugin) {
            val assets = AssetManager::class.java.getDeclaredConstructor().newInstance()
            AssetManager::class.java.getMethod("addAssetPath", String::class.java).invoke(assets, path)
            @Suppress("DEPRECATION")
            instance.resources = Resources(assets, context.resources.displayMetrics, context.resources.configuration)
        }

        val before = synchronized(APIHolder.allProviders) { APIHolder.allProviders.toSet() }
        val future = executor.submit(Callable<Any?> {
            if (instance is Plugin) instance.load(activityOf(context) ?: context) else instance.load()
            null
        })
        try {
            future.get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (e: java.util.concurrent.TimeoutException) {
            future.cancel(true)
            throw IllegalStateException("${file.name} took too long to load")
        } catch (e: java.util.concurrent.ExecutionException) {
            throw IllegalStateException("${file.name} failed to load: ${e.cause?.message ?: e.cause}", e.cause)
        }

        return synchronized(APIHolder.allProviders) {
            val registered = APIHolder.allProviders.filter { it.sourcePlugin == path }
            registered.ifEmpty { APIHolder.allProviders.filter { it !in before } }
        }
    }
}
