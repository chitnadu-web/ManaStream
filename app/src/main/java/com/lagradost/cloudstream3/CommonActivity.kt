package com.lagradost.cloudstream3

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.widget.Toast
import androidx.annotation.MainThread
import androidx.annotation.StringRes
import java.lang.ref.WeakReference
import java.util.Locale

/** Minimal stand-in for upstream's `CommonActivity`, which plugins use for toasts and the current activity. */
object CommonActivity {
    private var _activity: WeakReference<Activity>? = null
    var activity: Activity?
        get() = _activity?.get()
        private set(value) {
            _activity = WeakReference(value)
            CloudStreamApp.context = value?.applicationContext
        }

    @MainThread
    fun setActivityInstance(newActivity: Activity?) {
        activity = newActivity
    }

    val displayMetrics: DisplayMetrics = Resources.getSystem().displayMetrics
    val screenWidth: Int get() = maxOf(displayMetrics.widthPixels, displayMetrics.heightPixels)
    val screenHeight: Int get() = minOf(displayMetrics.widthPixels, displayMetrics.heightPixels)
    val screenWidthWithOrientation: Int get() = displayMetrics.widthPixels
    val screenHeightWithOrientation: Int get() = displayMetrics.heightPixels

    var isPipDesired: Boolean = false
    var isInPIPMode: Boolean = false

    private var currentToast: Toast? = null

    fun showToast(@StringRes message: Int, duration: Int? = null) = showToast(activity, message, duration)

    fun showToast(message: String?, duration: Int? = null) = showToast(activity, message, duration)

    @MainThread
    fun showToast(act: Activity?, @StringRes message: Int, duration: Int? = null) {
        if (act == null) return
        showToast(act, act.getString(message), duration)
    }

    @MainThread
    fun showToast(act: Activity?, message: String?, duration: Int? = null) {
        if (act == null || message == null) return
        Handler(Looper.getMainLooper()).post {
            try {
                currentToast?.cancel()
                currentToast = Toast.makeText(act, message, duration ?: Toast.LENGTH_SHORT).also { it.show() }
            } catch (_: Throwable) {
            }
        }
    }

    fun setLocale(context: Context?, languageTag: String?) {
        if (context == null || languageTag == null) return
        val locale = Locale.forLanguageTag(languageTag)
        Locale.setDefault(locale)
        val config = context.resources.configuration
        @Suppress("DEPRECATION")
        config.locale = locale
        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }
}
