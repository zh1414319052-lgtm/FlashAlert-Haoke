package fr.jnda.android.flashalert.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.FlashLog as Log

/**
 * Arrête le clignotement "infini" (nombre de flashs == 0) dès que l'utilisateur
 * déverrouille l'écran.
 *
 * Événement écouté : [Intent.ACTION_USER_PRESENT], envoyé par le système une fois
 * l'écran allumé ET le verrouillage levé (code PIN, schéma, biométrie ou simple
 * glissement). Il n'est pas déclenché par l'allumage seul de l'écran ni par la
 * réception d'une notification. Les clignotements à nombre de flashs fini ne sont
 * pas interrompus : la séquence configurée se termine normalement.
 *
 * Enregistré dynamiquement dans [fr.jnda.android.flashalert.FlashAlert] : le processus
 * est nécessairement vivant puisqu'un flash est en cours.
 */
class ScreenUnlockReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "ScreenUnlockReceiver"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_USER_PRESENT) {
            return
        }

        try {
            if (CameraAccess.stopInfiniteFlashIfRunning(context)) {
                Log.i(TAG, "Écran déverrouillé : clignotement infini arrêté.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur lors de l'arrêt du clignotement au déverrouillage", e)
        }
    }
}
