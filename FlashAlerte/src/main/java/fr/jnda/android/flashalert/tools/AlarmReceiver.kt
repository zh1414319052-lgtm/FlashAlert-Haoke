package fr.jnda.android.flashalert.tools

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.jnda.android.flashalert.tools.FlashLog as Log

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d("AlarmReceiver", "onReceive: Action = ${intent.action}")
        if (intent.action == "fr.jnda.android.flashalert.CHECK_REMINDERS") {
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            pendingIntent?.cancel()
            Log.d("AlarmReceiver", "onReceive: PendingIntent annulé avec succès.")

            NotificationService.instance?.runCheckReminders() 
                ?: Log.d("AlarmReceiver", "onReceive: NotificationService instance est null, le service n'est pas actif.")
        }
    }
}
