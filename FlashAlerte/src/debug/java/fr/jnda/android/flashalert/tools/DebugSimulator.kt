package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import android.service.notification.StatusBarNotification
import androidx.appcompat.app.AlertDialog
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.db.AppEntryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object DebugSimulator {

    @JvmStatic
    fun show(activity: MainActivity) {
        val options = arrayOf(
            activity.getString(R.string.debug_simulator_option_1),
            activity.getString(R.string.debug_simulator_option_2),
            activity.getString(R.string.debug_simulator_option_3)
        )

        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.debug_simulator_title))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> runInMemoryTests(activity)
                    1 -> sendTestNotification(activity, isSms = true, isBubble = false)
                    2 -> sendTestNotification(activity, isSms = true, isBubble = true)
                }
            }
            .setNegativeButton(activity.getString(R.string.debug_simulator_close), null)
            .show()
    }

    private fun runInMemoryTests(activity: MainActivity) {
        val context = activity.applicationContext
        
        CoroutineScope(Dispatchers.Main).launch {
            val progressDialog = AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.debug_simulator_running))
                .setMessage(activity.getString(R.string.debug_simulator_please_wait))
                .setCancelable(false)
                .create()
            progressDialog.show()

            val results = withContext(Dispatchers.IO) {
                val service = NotificationService()
                
                try {
                    val mContextField = NotificationService::class.java.getDeclaredField("mContext")
                    mContextField.isAccessible = true
                    mContextField.set(service, context)

                    val preferenceManagerField = NotificationService::class.java.getDeclaredField("preferenceManager")
                    preferenceManagerField.isAccessible = true
                    preferenceManagerField.set(service, androidx.preference.PreferenceManager.getDefaultSharedPreferences(context))
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                val appDao = AppDatabase.getAppDataBase(context).appSelector()
                val appEntry = AppEntryRepository(appDao)

                val testSuite = mutableListOf<String>()

                try {
                    val notification = Notification().apply {
                        flags = Notification.FLAG_AUTO_CANCEL
                        category = Notification.CATEGORY_MESSAGE
                    }
                    val sbn = createMockSbn(context, "com.google.android.apps.messaging", notification)
                    
                    val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
                    val wasSmsEnabled = prefs.getBoolean("event_sms", false)
                    prefs.edit().putBoolean("event_sms", true).apply()
                    
                    val (eligible, profile) = service.isNotificationEligible(sbn, appEntry)
                    
                    prefs.edit().putBoolean("event_sms", wasSmsEnabled).apply()

                    if (eligible && profile == "sms") {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_sms_pass))
                    } else {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_sms_fail, eligible.toString(), profile))
                    }
                } catch (e: Exception) {
                    testSuite.add(activity.getString(R.string.debug_simulator_test_exception, e.message ?: ""))
                }

                try {
                    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Notification.Builder(context, "dummy_channel")
                    } else {
                        @Suppress("DEPRECATION")
                        Notification.Builder(context)
                    }
                    builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        DebugBubbleHelper.setBubbleMetadata(builder, context)
                    }
                    val notification = builder.build().apply {
                        flags = flags or Notification.FLAG_AUTO_CANCEL or 0x00001000 // FLAG_BUBBLE
                        category = Notification.CATEGORY_MESSAGE
                    }
                    val sbn = createMockSbn(context, "com.google.android.apps.messaging", notification)

                    val (eligible, profile) = service.isNotificationEligible(sbn, appEntry)
                    if (!eligible) {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_bubble_pass))
                    } else {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_bubble_fail, eligible.toString(), profile))
                    }
                } catch (e: Exception) {
                    testSuite.add(activity.getString(R.string.debug_simulator_test_exception, e.message ?: ""))
                }

                try {
                    val notification = Notification().apply {
                        flags = Notification.FLAG_AUTO_CANCEL
                        category = Notification.CATEGORY_STATUS
                    }
                    @Suppress("DEPRECATION")
                    notification.priority = Notification.PRIORITY_LOW
                    
                    val sbn = createMockSbn(context, "fr.canalplus.itele", notification)
                    val (eligible, _) = service.isNotificationEligible(sbn, appEntry)
                    if (!eligible) {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_silent_pass))
                    } else {
                        testSuite.add(activity.getString(R.string.debug_simulator_test_silent_fail, eligible.toString()))
                    }
                } catch (e: Exception) {
                    testSuite.add(activity.getString(R.string.debug_simulator_test_exception, e.message ?: ""))
                }

                testSuite
            }

            progressDialog.dismiss()

            AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.debug_simulator_results))
                .setMessage(results.joinToString("\n\n"))
                .setPositiveButton(activity.getString(R.string.ok), null)
                .show()
        }
    }

    private fun createMockSbn(context: Context, packageName: String, notification: Notification): StatusBarNotification {
        return StatusBarNotification(
            packageName,
            packageName,
            1,
            "test_tag",
            1000,
            1000,
            0,
            notification,
            android.os.Process.myUserHandle(),
            System.currentTimeMillis()
        )
    }

    @android.annotation.SuppressLint("NotificationPermission")
    private fun sendTestNotification(activity: MainActivity, isSms: Boolean, isBubble: Boolean) {
        val notificationManager = activity.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "test_flashalert_channel"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Test FlashAlert", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }
        
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(activity, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(activity)
        }
        
        val title = activity.getString(
            if (isSms) R.string.debug_simulator_notif_title_sms else R.string.debug_simulator_notif_title_alert
        )
        val text = activity.getString(
            if (isBubble) R.string.debug_simulator_notif_text_bubble else R.string.debug_simulator_notif_text_standard
        )
        
        builder.setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            
        if (isBubble && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            DebugBubbleHelper.setBubbleMetadataWithHeight(builder, activity)
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 10101)
                android.widget.Toast.makeText(activity, activity.getString(R.string.debug_simulator_notif_permission_needed), android.widget.Toast.LENGTH_LONG).show()
                return
            }
        }
        
        notificationManager.notify(12345, builder.build())
        android.widget.Toast.makeText(activity, activity.getString(R.string.debug_simulator_notif_sent), android.widget.Toast.LENGTH_SHORT).show()
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private object DebugBubbleHelper {
    fun setBubbleMetadata(builder: Notification.Builder, context: Context) {
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val bubble = Notification.BubbleMetadata.Builder(pendingIntent, Icon.createWithResource(context, android.R.drawable.ic_dialog_info))
            .setSuppressNotification(true)
            .build()
        builder.setBubbleMetadata(bubble)
    }

    fun setBubbleMetadataWithHeight(builder: Notification.Builder, activity: MainActivity) {
        val intent = Intent(activity, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(activity, 0, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val bubble = Notification.BubbleMetadata.Builder(pendingIntent, Icon.createWithResource(activity, android.R.drawable.ic_dialog_info))
            .setDesiredHeight(600)
            .setSuppressNotification(true)
            .build()
        builder.setBubbleMetadata(bubble)
    }
}
