package fr.jnda.android.flashalert.tools

import android.util.Log
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.FlashAlert

/**
 * Custom logger wrapper to filter out verbose/info logs unless specifically
 * enabled by the user in the Settings UI via the "pref_debug_logs" toggle.
 * Warnings and Errors are always logged to guarantee diagnostics in case of crashes.
 */
object FlashLog {
    private const val PREF_DEBUG_LOGS = "pref_debug_logs"

    private fun isDebugEnabled(): Boolean {
        return try {
            val context = FlashAlert.instance
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            prefs.getBoolean(PREF_DEBUG_LOGS, false)
        } catch (e: Exception) {
            // Safe fallback during tests or early static initialization
            false
        }
    }

    fun d(tag: String, msg: String) {
        if (isDebugEnabled()) {
            Log.d(tag, msg)
        }
    }

    fun d(tag: String, msg: String, tr: Throwable) {
        if (isDebugEnabled()) {
            Log.d(tag, msg, tr)
        }
    }

    fun i(tag: String, msg: String) {
        if (isDebugEnabled()) {
            Log.i(tag, msg)
        }
    }

    fun i(tag: String, msg: String, tr: Throwable) {
        if (isDebugEnabled()) {
            Log.i(tag, msg, tr)
        }
    }

    fun w(tag: String, msg: String) {
        Log.w(tag, msg)
    }

    fun w(tag: String, msg: String, tr: Throwable) {
        Log.w(tag, msg, tr)
    }

    fun e(tag: String, msg: String) {
        Log.e(tag, msg)
    }

    fun e(tag: String, msg: String, tr: Throwable) {
        Log.e(tag, msg, tr)
    }
}
