package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.poko.AppItem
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
                    val value = prefsJson.get(key)
                    when (value) {
                        is Boolean -> putBoolean(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Double -> putFloat(key, value.toFloat())
                        is String -> putString(key, value)
                    }
                }
            }

            if (root.has("apps")) {
                val appsArray = root.getJSONArray("apps")
                for (i in 0 until appsArray.length()) {
                    val appObj = appsArray.getJSONObject(i)
                    val pkg = appObj.getString("packageId")
                    val name = appObj.optString("name", pkg)
                    val selected = appObj.optBoolean("selected", false)
                    val profileId = if (appObj.has("profileId")) appObj.getString("profileId") else null

                    val item = AppItem(name, pkg, selected, profileId)
                    appEntry.insertAppItem(item).join()
                }
            }

            true
        } catch (e: Exception) {
            false
        }
    }
}
