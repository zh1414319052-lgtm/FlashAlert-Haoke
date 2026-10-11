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
        @Volatile
        var isRunning = false
        @Volatile
        var lastSmsHandledTime = 0L
        lateinit var instance: FlashAlert
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        DynamicColors.applyToActivitiesIfAvailable(this)
        ThemeSelector.setTheme(this)
        AppDatabase.getAppDataBase(this)
        fr.jnda.android.flashalert.tools.AlertNotifier.createNotificationChannel(this)
    }
}