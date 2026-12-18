package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Stable
import kotlin.Throws

/**
 * Android `Plugin` base class that CloudStream .cs3 packages extend.
 * Adapted from Hikari (GPL-3.0) and CloudStream (GPL-3.0); the public API matches upstream.
 */
@Stable
abstract class Plugin : BasePlugin() {
    @Throws(Throwable::class)
    open fun load(context: Context) {
        load()
    }

    var resources: Resources? = null

    var openSettings: ((context: Context) -> Unit)? = null
}
