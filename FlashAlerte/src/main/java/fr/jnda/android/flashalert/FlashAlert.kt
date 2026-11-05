package fr.jnda.android.flashalert

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.tools.ScreenUnlockReceiver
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

    /**
     * Arrête le clignotement "infini" lorsque l'utilisateur déverrouille l'écran.
     * Enregistré dynamiquement : le processus est forcément vivant lorsqu'un flash est en cours.
     */
    private val screenUnlockReceiver = ScreenUnlockReceiver()

    override fun onCreate() {
        super.onCreate()
        instance = this
        ContextCompat.registerReceiver(
            this,
            screenUnlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        DynamicColors.applyToActivitiesIfAvailable(this)
        ThemeSelector.setTheme(this)
        AppDatabase.getAppDataBase(this)
        fr.jnda.android.flashalert.tools.AlertNotifier.createNotificationChannel(this)
    }
}