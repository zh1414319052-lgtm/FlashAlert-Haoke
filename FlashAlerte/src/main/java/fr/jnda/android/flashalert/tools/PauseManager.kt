package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.R
import java.util.Calendar
import kotlin.math.ceil

/**
 * Manages temporary pause (snooze) so users can mute flash alerts for a fixed period
 * and automatically resume without forgetting to re-enable the master switch.
 */
object PauseManager {

    const val KEY_PAUSE_UNTIL_MS = "pref_pause_until_ms"

    fun pauseForMinutes(context: Context, minutes: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val safeMinutes = minutes.coerceAtLeast(1)
        val untilMs = nowMs + safeMinutes * 60_000L
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putLong(KEY_PAUSE_UNTIL_MS, untilMs)
        }
        return untilMs
    }

    fun pauseUntilNextMorning(context: Context, targetHour: Int = 8, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, 0)
            if (timeInMillis <= nowMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val untilMs = cal.timeInMillis
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putLong(KEY_PAUSE_UNTIL_MS, untilMs)
        }
        return untilMs
    }

    fun resumeNow(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (prefs.getLong(KEY_PAUSE_UNTIL_MS, 0L) != 0L) {
            prefs.edit {
                putLong(KEY_PAUSE_UNTIL_MS, 0L)
            }
        }
    }

    fun getPauseUntilMs(context: Context): Long {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getLong(KEY_PAUSE_UNTIL_MS, 0L)
    }

    fun isPaused(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val untilMs = prefs.getLong(KEY_PAUSE_UNTIL_MS, 0L)
        if (untilMs <= 0L) return false
        if (untilMs <= nowMs) {
            prefs.edit { putLong(KEY_PAUSE_UNTIL_MS, 0L) }
            return false
        }
        return true
    }

    fun getRemainingMillis(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        if (!isPaused(context, nowMs)) return 0L
        return (getPauseUntilMs(context) - nowMs).coerceAtLeast(0L)
    }

    fun formatRemainingLabel(context: Context, nowMs: Long = System.currentTimeMillis()): String {
        val remainingMs = getRemainingMillis(context, nowMs)
        if (remainingMs <= 0L) return ""
        val totalMinutes = ceil(remainingMs / 60_000.0).toInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> context.getString(R.string.pause_remaining_hours_minutes, hours, mins)
            hours > 0 -> context.getString(R.string.pause_remaining_hours, hours)
            else -> context.getString(R.string.pause_remaining_minutes, totalMinutes)
        }
    }
}
