package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.poko.AppItem
import org.json.JSONArray
import org.json.JSONObject

object ConfigImporter {

    suspend fun importJson(context: Context, jsonString: String, appEntry: AppEntryRepository): Boolean {
        return try {
            val root = JSONObject(jsonString)
            if (!root.has("preferences")) return false

            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val prefsJson = root.getJSONObject("preferences")

            prefs.edit {
                val keys = prefsJson.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key.isBlank() || key == "lastFlash" || key == PauseManager.KEY_PAUSE_UNTIL_MS) continue
                    val value = prefsJson.get(key)
                    when (value) {
                        is Boolean -> putBoolean(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Double -> putFloat(key, value.toFloat())
                        is String -> putString(key, value)
                        is JSONArray -> {
                            val stringSet = LinkedHashSet<String>()
                            for (idx in 0 until value.length()) {
                                val entry = value.optString(idx, "")
                                if (entry.isNotEmpty()) {
                                    stringSet.add(entry)
                                }
                            }
                            putStringSet(key, stringSet)
                        }
                    }
                }
            }

            if (root.has("apps")) {
                val appsArray = root.getJSONArray("apps")
                for (i in 0 until appsArray.length()) {
                    val appObj = appsArray.getJSONObject(i)
                    val pkg = appObj.optString("packageId", "").trim()
                    if (pkg.isEmpty()) continue
                    val name = appObj.optString("name", pkg).ifBlank { pkg }
                    val selected = appObj.optBoolean("selected", false)
                    val profileId = if (appObj.has("profileId") && !appObj.isNull("profileId")) {
                        appObj.getString("profileId")
                    } else {
                        null
                    }

                    val existing = appEntry.getItemByPackage(pkg)
                    val item = AppItem(name, pkg, selected, profileId).apply {
                        if (existing != null) {
                            id = existing.id
                        }
                    }
                    appEntry.insertAppItem(item).join()
                }
            }

            true
        } catch (e: Exception) {
            false
        }
    }
}
