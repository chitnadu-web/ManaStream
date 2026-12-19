package com.vinodham.app

import android.content.Context

internal object AppPrefs {
    private fun prefs(context: Context) = context.getSharedPreferences("vinodham", Context.MODE_PRIVATE)

    fun accessCode(context: Context): String? = prefs(context).getString("access_code", null)
    fun profileName(context: Context): String? = prefs(context).getString("profile_name", null)
    fun saveProfileName(context: Context, value: String) = prefs(context).edit().putString("profile_name", value.trim()).apply()
    fun lastAccessOk(context: Context): Long = prefs(context).getLong("access_ok_at", 0L)
    fun saveAccess(context: Context, code: String) =
        prefs(context).edit().putString("access_code", code).putLong("access_ok_at", System.currentTimeMillis()).apply()
    fun entitlements(context: Context): String? = prefs(context).getString("entitlements", null)
    fun saveEntitlements(context: Context, json: String) = prefs(context).edit().putString("entitlements", json).apply()
    fun touchAccess(context: Context) = prefs(context).edit().putLong("access_ok_at", System.currentTimeMillis()).apply()
    fun clearAccess(context: Context) = prefs(context).edit().remove("access_code").remove("access_ok_at").remove("entitlements").apply()

    fun preferredQuality(context: Context): Int = prefs(context).getInt("quality", 0)
    fun setPreferredQuality(context: Context, value: Int) = prefs(context).edit().putInt("quality", value).apply()

    fun autoPickStream(context: Context): Boolean = prefs(context).getBoolean("auto_pick", false)
    fun setAutoPickStream(context: Context, value: Boolean) = prefs(context).edit().putBoolean("auto_pick", value).apply()

    fun subtitleScale(context: Context): Float = prefs(context).getFloat("subtitle_scale", 0.0533f)
    fun setSubtitleScale(context: Context, value: Float) = prefs(context).edit().putFloat("subtitle_scale", value).apply()

    fun hideAdult(context: Context): Boolean = prefs(context).getBoolean("hide_adult", true)
    fun setHideAdult(context: Context, value: Boolean) = prefs(context).edit().putBoolean("hide_adult", value).apply()

    fun keepScreenOn(context: Context): Boolean = prefs(context).getBoolean("keep_on", true)
    fun setKeepScreenOn(context: Context, value: Boolean) = prefs(context).edit().putBoolean("keep_on", value).apply()

    fun settingsPin(context: Context): String? = prefs(context).getString("pin", null)
    fun setSettingsPin(context: Context, value: String?) =
        prefs(context).edit().apply { if (value == null) remove("pin") else putString("pin", value) }.apply()
}
