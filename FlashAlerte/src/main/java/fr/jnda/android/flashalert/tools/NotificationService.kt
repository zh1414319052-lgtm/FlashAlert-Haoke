package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.FlashAlert
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.TemplateProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.BroadcastReceiver
import android.content.IntentFilter
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit


class NotificationService : NotificationListenerService() {

    private lateinit var mContext: Context
    lateinit var mCameraImpl: CameraAccess//CameraImpl
    private val notificationScope = MainScope()
    private val TAG = "NotificationService"
    private lateinit var preferenceManager: SharedPreferences
    private var lastReminderTime: Long = 0

    private val reminderReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            notificationScope.launch(Dispatchers.IO) {
                try {
                    checkReminders()
                } catch (e: Exception) {
                    Log.e(TAG, "Error checking reminders", e)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        mContext = applicationContext
        mCameraImpl = CameraAccess(mContext)
        preferenceManager = PreferenceManager.getDefaultSharedPreferences(mContext)
        
        val filter = IntentFilter("fr.jnda.android.flashalert.CHECK_REMINDERS")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(reminderReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(reminderReceiver, filter)
        }

        setupWorkManager()
    }

    override fun onDestroy() {
        unregisterReceiver(reminderReceiver)
        notificationScope.cancel()
        super.onDestroy()
    }

    private fun setupWorkManager() {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(mContext).enqueueUniquePeriodicWork(
            "flashalert_reminder_job",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }



    private suspend fun checkReminders() {
        val pm = mContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:ReminderProcessing")
        wakeLock.acquire(10000L)
        try {
            val isEnabled = preferenceManager.getBoolean("pref_reminder_enabled", false)
            if (isEnabled) {
                val notifications = activeNotifications
                if (notifications != null && notifications.isNotEmpty()) {
                    val delayMinutes = preferenceManager.getInt("pref_reminder_delay", 10)
                    val intervalMinutes = preferenceManager.getInt("pref_reminder_interval", 5)
                    val delayMs = delayMinutes * 60 * 1000L
                    val intervalMs = intervalMinutes * 60 * 1000L

                    val currentTime = System.currentTimeMillis()

                    if (currentTime - lastReminderTime >= intervalMs) {
                        val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                        val appEntry = AppEntryRepository(appDao)
                        var shouldRemind = false
                        var profileIdToUse = "apps"

                        for (sbn in notifications) {
                            val item = appEntry.getItemByPackage(sbn.packageName)
                            if (item != null && item.selected) {
                                if (!sbn.isOngoing) {
                                    val age = currentTime - sbn.postTime
                                    if (age >= delayMs) {
                                        shouldRemind = true
                                        profileIdToUse = item.profileId ?: "apps"
                                        break
                                    }
                                }
                            }
                        }

                        if (shouldRemind) {
                            lastReminderTime = currentTime
                            val soundMode = preferenceManager.getString("pref_reminder_sound_mode", "flash")
                            val shouldFlash = (soundMode == "flash" || soundMode == "both") && !FlashAlert.isRunning
                            val shouldSound = soundMode == "sound" || soundMode == "both"

                            if (shouldSound) {
                                withContext(Dispatchers.Main) {
                                    val soundUriStr = preferenceManager.getString("pref_reminder_sound_uri", null)
                                    val soundUri = if (!soundUriStr.isNullOrEmpty()) {
                                        android.net.Uri.parse(soundUriStr)
                                    } else {
                                        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                                    }
                                    soundUri?.let {
                                        try {
                                            val ringtone = android.media.RingtoneManager.getRingtone(mContext, it)
                                            ringtone.play()
                                        } catch (e: Exception) {
                                            Log.e(TAG, "Error playing reminder sound", e)
                                        }
                                    }
                                }
                            }

                            if (shouldFlash) {
                                withContext(Dispatchers.Main) {
                                    val pattern = TemplateProvider.getPattern(mContext, profileIdToUse)
                                    val brightness = TemplateProvider.getBrightness(mContext, profileIdToUse)
                                    val flashCount = TemplateProvider.getFlashCount(mContext, profileIdToUse)
                                    FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount)
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pack = sbn.packageName
        val notification = sbn.notification
        val all = !preferenceManager.getBoolean("event_notification_high_priority", true)

        val importance: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val ranking = Ranking()
            if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                ranking.importance
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
        } else {
            @Suppress("DEPRECATION")
            notification.priority
        }

        if(!all && importance < 3){
            Log.d(TAG, "onNotificationPosted: cancel")
            return
        }

        notificationScope.launch(Dispatchers.IO)  {
            val pm = mContext.getSystemService(Context.POWER_SERVICE) as PowerManager
            val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:NotificationProcessing")
            wakeLock.acquire(10000L)
            try {
                val smsPackage = Telephony.Sms.getDefaultSmsPackage(mContext)
                val callerPackage = mContext.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?:"empty"

                if (DeviceController.continueEvent(mContext)) {
                    if (pack == smsPackage) {
                        val isSmsEnabled = preferenceManager.getBoolean("event_sms", false)
                        val timeDiff = System.currentTimeMillis() - FlashAlert.lastSmsHandledTime
                        if (isSmsEnabled && timeDiff > 3000L) {
                            val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                            if (contactAllowed(title)) {
                                if (!FlashAlert.isRunning) {
                                    val pattern = TemplateProvider.getPattern(mContext, "sms")
                                    val brightness = TemplateProvider.getBrightness(mContext, "sms")
                                    val flashCount = TemplateProvider.getFlashCount(mContext, "sms")
                                    FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount)
                                }
                            }
                        }
                    } else if (pack != callerPackage) {
                        val selectorDao = AppDatabase.INSTANCE?.appSelector()
                        if (selectorDao != null) {
                            val appEntry = AppEntryRepository(selectorDao)
                            val item = appEntry.getItemByPackage(pack)
                            if (item != null && item.selected) {
                                if (!FlashAlert.isRunning) {
                                    val profileId = item.profileId ?: "apps"
                                    val pattern = TemplateProvider.getPattern(mContext, profileId)
                                    val brightness = TemplateProvider.getBrightness(mContext, profileId)
                                    val flashCount = TemplateProvider.getFlashCount(mContext, profileId)
                                    FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in onNotificationPosted", e)
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {

        Log.i("Msg", "Notification Removed ${sbn.packageName}")
        if (isDefaultDialer(mContext,sbn.packageName)){
            mCameraImpl.stopStroboscope()
        }

    }

    private fun isDefaultDialer(context: Context, packageNameToCheck: String = context.packageName): Boolean {
        val dialingIntent = Intent(Intent.ACTION_DIAL)
        val resolveInfoList = packageManager.queryIntentActivities(dialingIntent, 0)
        if (resolveInfoList.size != 1)
            return false
        return packageNameToCheck == resolveInfoList[0].activityInfo.packageName
    }
    @RequiresApi(Build.VERSION_CODES.O)
    private fun getChannels(): List<NotificationChannel> {
        val channelsList = ArrayList<NotificationChannel>()
        try {
            val ranking = currentRanking ?: return emptyList()
            val notifications = activeNotifications ?: return emptyList()

            for (notification in notifications) {
                val currentRanking = Ranking()
                if (ranking.getRanking(notification.key, currentRanking)) {
                    currentRanking.channel?.let { channelsList.add(it) }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting channels", e)
        }
        return channelsList
    }

    private fun contactAllowed(nameOrNumber: String?): Boolean {
        if (nameOrNumber.isNullOrEmpty()) return false
        if (preferenceManager.getBoolean("settings_all", false)) return true
        if (preferenceManager.getBoolean("settings_contacts", false)) {
            return try {
                val resolver = mContext.contentResolver
                if (nameOrNumber.any { it.isDigit() }) {
                    val uri = android.net.Uri.withAppendedPath(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(nameOrNumber))
                    val c = resolver.query(uri, arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                    if (c != null && c.count > 0) {
                        c.close()
                        return true
                    }
                }
                val uri = android.provider.ContactsContract.Contacts.CONTENT_URI
                val selection = "${android.provider.ContactsContract.Contacts.DISPLAY_NAME} = ?"
                val c = resolver.query(uri, arrayOf(android.provider.ContactsContract.Contacts._ID), selection, arrayOf(nameOrNumber), null)
                if (c != null && c.count > 0) {
                    c.close()
                    return true
                }
                false
            } catch (ex: Exception) {
                false
            }
        }
        return false
    }

}
