package com.vinodham.app

import android.content.Context
import org.json.JSONObject

/** Remembers playback positions so titles resume and can be listed under Continue Watching. */
internal object WatchProgress {
    data class Entry(val key: String, val title: String, val positionMs: Long, val durationMs: Long, val updatedAt: Long)

    private const val FINISHED_FRACTION = 0.95
    private const val MAX_ENTRIES = 40

    private fun prefs(context: Context) = context.getSharedPreferences("vinodham_progress", Context.MODE_PRIVATE)

    fun key(raw: String): String = raw.hashCode().toString(16) + "_" + raw.length

    fun position(context: Context, key: String): Long =
        prefs(context).getString(key, null)?.let { runCatching { JSONObject(it).getLong("p") }.getOrNull() } ?: 0L

    fun save(context: Context, key: String, title: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0) return
        if (positionMs >= durationMs * FINISHED_FRACTION) { clear(context, key); return }
        val json = JSONObject().put("t", title).put("p", positionMs).put("d", durationMs).put("u", System.currentTimeMillis())
        val editor = prefs(context).edit().putString(key, json.toString())
        val all = prefs(context).all
        if (all.size >= MAX_ENTRIES) {
            all.entries.mapNotNull { (k, v) -> (v as? String)?.let { k to runCatching { JSONObject(it).getLong("u") }.getOrDefault(0L) } }
                .minByOrNull { it.second }?.let { editor.remove(it.first) }
        }
        editor.apply()
    }

    fun clear(context: Context, key: String) = prefs(context).edit().remove(key).apply()

    fun recent(context: Context): List<Entry> = prefs(context).all.mapNotNull { (k, v) ->
        runCatching {
            val o = JSONObject(v as String)
            Entry(k, o.getString("t"), o.getLong("p"), o.getLong("d"), o.getLong("u"))
        }.getOrNull()
    }.sortedByDescending { it.updatedAt }
}
