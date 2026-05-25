package fr.jnda.android.flashalert

import android.app.Application
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.tools.ThemeSelector
import com.google.android.material.color.DynamicColors


/**
 * @author Jose N
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class FlashAlert: Application() {
    companion object {
        var isRunning = false
        var lastSmsHandledTime = 0L
    }

    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
        ThemeSelector.setTheme(this)
        AppDatabase.getAppDataBase(this)
    }
}