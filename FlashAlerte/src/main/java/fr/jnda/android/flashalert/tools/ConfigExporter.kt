package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.BuildConfig
import fr.jnda.android.flashalert.db.AppEntryRepository
import org.json.JSONArray
import org.json.JSONObject

object ConfigExporter {

    suspend fun exportJson(context: Context, appEntry: AppEntryRepository): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("appVersion", BuildConfig.VERSION_NAME ?: "3.0.0")
        root.put("timestamp", System.currentTimeMillis())

        // Preferences
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val prefsJson = JSONObject()
        for ((key, value) in prefs.all) {
            if (key == "lastFlash" || key == PauseManager.KEY_PAUSE_UNTIL_MS) continue
            when (value) {
                is Boolean -> prefsJson.put(key, value)
                is Int -> prefsJson.put(key, value)
                is Long -> prefsJson.put(key, value)
                is Float -> prefsJson.put(key, value.toDouble())
                is String -> prefsJson.put(key, value)
                is Set<*> -> {
                    val setArray = JSONArray()
                    value.filterIsInstance<String>().forEach { setArray.put(it) }
                    prefsJson.put(key, setArray)
                }
            }
        }
        root.put("preferences", prefsJson)

        // Apps
        val apps = appEntry.getAllApps()
        val appsArray = JSONArray()
        for (app in apps) {
            val appObj = JSONObject()
            appObj.put("packageId", app.packageId)
            appObj.put("name", app.name)
            appObj.put("selected", app.selected)
            if (app.profileId != null) {
                appObj.put("profileId", app.profileId)
            }
            appsArray.put(appObj)
        }
        root.put("apps", appsArray)

        return root.toString(2)
    }
}
