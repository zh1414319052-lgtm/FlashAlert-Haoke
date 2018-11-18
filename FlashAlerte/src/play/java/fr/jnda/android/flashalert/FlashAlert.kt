package fr.jnda.android.flashalert

import android.app.Application
import android.preference.PreferenceManager
import androidx.appcompat.app.AppCompatDelegate
import com.crashlytics.android.Crashlytics
import io.fabric.sdk.android.Fabric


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
        val dayAndNight = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("settings_dayAndNight",false)

        if (dayAndNight){
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        Fabric.with(this, Crashlytics())
    }
}