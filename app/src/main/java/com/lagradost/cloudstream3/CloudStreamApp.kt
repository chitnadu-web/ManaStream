package com.lagradost.cloudstream3

import android.content.Context
import com.lagradost.api.setContext
import java.lang.ref.WeakReference

/**
 * Binary-compatible stand-in for upstream CloudStream's `CloudStreamApp`, which newer
 * .cs3 plugins link against. Provides the context and a small key/value store.
 */
class CloudStreamApp {
    companion object {
        private var _context: WeakReference<Context>? = null

        var context: Context?
            get() = _context?.get()
            set(value) {
                _context = value?.let { WeakReference(it) }
                if (value != null) setContext(WeakReference<Any>(value))
            }

        private fun prefs() = context?.getSharedPreferences("cloudstream_plugin_data", Context.MODE_PRIVATE)

        private fun key(folder: String, path: String) = "$folder/$path"

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> getKeyClass(path: String, valueType: Class<T>): T? {
            val raw = prefs()?.getString(path, null) ?: return null
            return when (valueType) {
                String::class.java -> raw as T
                Int::class.javaObjectType -> raw.toIntOrNull() as T?
                Long::class.javaObjectType -> raw.toLongOrNull() as T?
                Boolean::class.javaObjectType -> raw.toBooleanStrictOrNull() as T?
                Float::class.javaObjectType -> raw.toFloatOrNull() as T?
                Double::class.javaObjectType -> raw.toDoubleOrNull() as T?
                else -> null
            }
        }

        fun <T : Any> setKeyClass(path: String, value: T) {
            prefs()?.edit()?.putString(path, value.toString())?.apply()
        }

        fun <T> setKey(path: String, value: T) {
            val editor = prefs()?.edit() ?: return
            if (value == null) editor.remove(path) else editor.putString(path, value.toString())
            editor.apply()
        }

        fun <T> setKey(folder: String, path: String, value: T) = setKey(key(folder, path), value)

        fun removeKey(path: String) {
            prefs()?.edit()?.remove(path)?.apply()
        }

        fun removeKey(folder: String, path: String) = removeKey(key(folder, path))

        fun getKeys(folder: String): List<String>? =
            prefs()?.all?.keys?.filter { it.startsWith("$folder/") }

        fun removeKeys(folder: String): Int? {
            val matching = getKeys(folder) ?: return null
            val editor = prefs()?.edit() ?: return null
            matching.forEach { editor.remove(it) }
            editor.apply()
            return matching.size
        }
    }
}
