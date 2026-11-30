package fr.jnda.android.flashalert.tools

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.tools.FlashLog as Log

object AlertNotifier {

    private const val TAG = "AlertNotifier"
    const val CHANNEL_ID = "flashalert_alert_activity"
    const val NOTIFICATION_ID = 2001

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val localizedCtx = AppLocaleManager.localizedContext(context)
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (notificationManager != null) {
                    val name = localizedCtx.getString(R.string.notification_channel_alert_activity)
                    val descriptionText = localizedCtx.getString(R.string.notification_channel_alert_activity_desc)
                    val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW).apply {
                        description = descriptionText
                        setShowBadge(false)
                        enableLights(false)
                        enableVibration(false)
                        setSound(null, null)
                    }
                    notificationManager.createNotificationChannel(channel)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error creating notification channel", e)
            }
        }
    }

    fun isNotificationEnabled(context: Context): Boolean {
        return try {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            prefs.getBoolean("pref_show_alert_notification", true)
        } catch (e: Exception) {
            true
        }
    }

    fun notifyAlertActive(context: Context, eventType: String, sourceLabel: String? = null) {
        if (eventType == "test") {
            return
        }

        if (!isNotificationEnabled(context)) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "POST_NOTIFICATIONS permission not granted, skipping notification")
                return
            }
        }

        try {
            val notificationManagerCompat = NotificationManagerCompat.from(context)
            if (!notificationManagerCompat.areNotificationsEnabled()) {
                return
            }

            createNotificationChannel(context)

            val localizedCtx = AppLocaleManager.localizedContext(context)
            val title = when (eventType) {
                "call" -> localizedCtx.getString(R.string.alert_notif_title_call)
                "sms" -> localizedCtx.getString(R.string.alert_notif_title_sms)
                "reminder" -> localizedCtx.getString(R.string.alert_notif_title_reminder)
                else -> {
                    if (!sourceLabel.isNullOrBlank()) {
                        localizedCtx.getString(R.string.alert_notif_title_app, sourceLabel)
                    } else {
                        localizedCtx.getString(R.string.alert_notif_title_generic)
                    }
                }
            }

            val body = localizedCtx.getString(R.string.alert_notif_body_active)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(context, 0, openIntent, pendingIntentFlags)

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_flash_enabled)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setSilent(true)
                .setAutoCancel(true)

            notificationManagerCompat.notify(NOTIFICATION_ID, builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Error posting alert notification", e)
        }
    }

    fun cancelAlertNotification(context: Context) {
        try {
            val notificationManagerCompat = NotificationManagerCompat.from(context)
            notificationManagerCompat.cancel(NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling alert notification", e)
        }
    }
}
