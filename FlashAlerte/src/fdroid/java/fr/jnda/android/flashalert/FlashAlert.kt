package fr.jnda.android.flashalert

import android.app.Application
import android.content.res.Configuration
import android.preference.PreferenceManager
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit


/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class FlashAlert: Application() {
    companion object {
        var isRunning = false
    }

    override fun onCreate() {
        super.onCreate()
        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
Log.d("DayNight","State $currentNightMode")
        resources.configuration.uiMode = Configuration.UI_MODE_NIGHT_NO
        when (currentNightMode) {
            Configuration.UI_MODE_NIGHT_NO -> {
                PreferenceManager.getDefaultSharedPreferences(this).edit {
                    putBoolean("settings_dayAndNight", false)
                }
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            Configuration.UI_MODE_NIGHT_YES-> {
                PreferenceManager.getDefaultSharedPreferences(this).edit {
                    putBoolean("settings_dayAndNight", true)
                }
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
            Configuration.UI_MODE_NIGHT_UNDEFINED-> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_AUTO)
            }
        }
    }
}