package fr.jnda.android.flashalert

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.tools.AlertNotifier
import fr.jnda.android.flashalert.tools.AppLocaleManager
import fr.jnda.android.flashalert.tools.ScreenUnlockReceiver
import fr.jnda.android.flashalert.tools.ThemeSelector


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

    /**
     * Arrête le clignotement "infini" lorsque l'utilisateur déverrouille l'écran.
     * Enregistré dynamiquement : le processus est forcément vivant lorsqu'un flash est en cours.
     */
    private val screenUnlockReceiver = ScreenUnlockReceiver()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        ContextCompat.registerReceiver(
            this,
            screenUnlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        ThemeSelector.setTheme(this)
        AppDatabase.getAppDataBase(this)
        AlertNotifier.createNotificationChannel(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AlertNotifier.createNotificationChannel(this)
    }
}