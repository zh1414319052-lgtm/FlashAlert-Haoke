package fr.jnda.android.flashalert.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import fr.jnda.android.flashalert.tools.FlashLog as Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReminderScheduler {

    private const val TAG = "ReminderScheduler"
    const val ACTION_CHECK_REMINDERS = "fr.jnda.android.flashalert.CHECK_REMINDERS"

    fun scheduleAlarm(context: Context, triggerTime: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_CHECK_REMINDERS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hasExactPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (hasExactPermission) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            }
            Log.d(TAG, "scheduleAlarm: Alarme EXACTE programmée")
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            }
            Log.d(TAG, "scheduleAlarm: Alarme INEXACTE programmée (fallback car non autorisé)")
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
        val formattedDate = sdf.format(Date(triggerTime))
        val delaySec = (triggerTime - System.currentTimeMillis()) / 1000
        Log.d(TAG, "scheduleAlarm: Alarme de rappel programmée pour le $formattedDate (dans ${delaySec}s, timestamp: $triggerTime)")
    }

    fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_CHECK_REMINDERS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            Log.d(TAG, "cancelAlarm: Alarme de rappel active trouvée et annulée avec succès.")
        } else {
            Log.d(TAG, "cancelAlarm: Aucune alarme de rappel active à annuler.")
        }
    }

    fun isAlarmScheduled(context: Context): Boolean {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_CHECK_REMINDERS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        return pendingIntent != null
    }
}
