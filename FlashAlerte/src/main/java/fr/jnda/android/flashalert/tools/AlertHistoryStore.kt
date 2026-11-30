package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Purely local ring buffer storing the most recent 50 alert trigger/skip/stop records
 * in a dedicated SharedPreferences file (isolated from config export/import).
 */
object AlertHistoryStore {

    private const val PREF_FILE = "flash_alert_history"
    private const val KEY_ENTRIES = "history_entries_v1"
    const val MAX_ENTRIES = 50

    const val EVENT_CALL = "call"
    const val EVENT_SMS = "sms"
    const val EVENT_APPS = "apps"
    const val EVENT_REMINDER = "reminder"
    const val EVENT_TORCH = "torch"
    const val EVENT_SOS = "sos"
    const val EVENT_STOP = "stop"

    const val REASON_TRIGGERED = "triggered"
    const val REASON_TRIGGERED_VIP = "triggered_vip"
    const val REASON_INACTIVE = "inactive"
    const val REASON_PAUSED = "paused"
    const val REASON_DEBOUNCE = "debounce"
    const val REASON_SCREEN_ON = "screen_on"
    const val REASON_DND = "dnd"
    const val REASON_QUIET_HOURS = "quiet_hours"
    const val REASON_NOT_FLAT = "not_flat"
    const val REASON_BATTERY_LOW = "battery_low"
    const val REASON_RINGER_NORMAL = "ringer_normal"
    const val REASON_POCKET = "pocket"
    const val REASON_KEYWORD_BLACKLIST = "keyword_blacklist"
    const val REASON_KEYWORD_WHITELIST = "keyword_whitelist"
    const val REASON_STOPPED_FLIP = "stopped_flip"
    const val REASON_STOPPED_VOLUME = "stopped_volume"
    const val REASON_TORCH_ON = "torch_on"
    const val REASON_SOS_ON = "sos_on"

    data class Entry(
        val timestampMs: Long,
        val eventType: String,
        val source: String,
        val triggered: Boolean,
        val reasonCode: String
    )

    private val lock = Any()

    fun record(
        context: Context,
        eventType: String,
        source: String,
        triggered: Boolean,
        reasonCode: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        synchronized(lock) {
            try {
                val appCtx = context.applicationContext ?: context
                val list = getEntriesLocked(appCtx).toMutableList()
                list.add(
                    0,
                    Entry(
                        timestampMs = timestampMs,
                        eventType = eventType,
                        source = source.ifBlank { eventType },
                        triggered = triggered,
                        reasonCode = reasonCode
                    )
                )
                if (list.size > MAX_ENTRIES) {
                    list.subList(MAX_ENTRIES, list.size).clear()
                }
                saveEntriesLocked(appCtx, list)
            } catch (_: Exception) {
                // Never block alert flow on history persistence failure
            }
        }
    }

    fun getEntries(context: Context): List<Entry> {
        synchronized(lock) {
            val appCtx = context.applicationContext ?: context
            return getEntriesLocked(appCtx)
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            val appCtx = context.applicationContext ?: context
            appCtx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit {
                remove(KEY_ENTRIES)
            }
        }
    }

    private fun getEntriesLocked(context: Context): List<Entry> {
        val raw = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<Entry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                result.add(
                    Entry(
                        timestampMs = obj.optLong("ts", 0L),
                        eventType = obj.optString("type", EVENT_APPS),
                        source = obj.optString("src", ""),
                        triggered = obj.optBoolean("ok", false),
                        reasonCode = obj.optString("reason", REASON_TRIGGERED)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveEntriesLocked(context: Context, entries: List<Entry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
            obj.put("ts", entry.timestampMs)
            obj.put("type", entry.eventType)
            obj.put("src", entry.source)
            obj.put("ok", entry.triggered)
            obj.put("reason", entry.reasonCode)
            array.put(obj)
        }
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit {
            putString(KEY_ENTRIES, array.toString())
        }
    }
}
