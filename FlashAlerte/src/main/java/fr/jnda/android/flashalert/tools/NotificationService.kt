package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.app.NotificationChannel
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.annotation.RequiresApi
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.FlashAlert
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.FlashLog as Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationService : NotificationListenerService() {

    companion object {
        private const val TAG = "NotificationService"
        var instance: NotificationService? = null
            private set
    }

    private lateinit var mContext: Context
    lateinit var mCameraImpl: CameraAccess
    private val notificationScope = MainScope()
    private lateinit var preferenceManager: SharedPreferences
    private val seenNotificationKeys = java.util.Collections.synchronizedSet(HashSet<String>())

    fun runCheckReminders() {
        notificationScope.launch(Dispatchers.IO) {
            try {
                checkReminders()
            } catch (e: Exception) {
                Log.e(TAG, "Error checking reminders", e)
            }
        }
    }

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "pref_reminder_enabled") {
            val isEnabled = preferenceManager.getBoolean("pref_reminder_enabled", false)
            Log.d(TAG, "preferenceChangeListener: pref_reminder_enabled a changé -> $isEnabled")
            notificationScope.launch(Dispatchers.IO) {
                if (isEnabled) {
                    checkAndScheduleInitialReminder()
                } else {
                    cancelAlarm()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        mContext = applicationContext
        mCameraImpl = CameraAccess(mContext)
        preferenceManager = PreferenceManager.getDefaultSharedPreferences(mContext)
        preferenceManager.registerOnSharedPreferenceChangeListener(preferenceChangeListener)

        notificationScope.launch(Dispatchers.IO) {
            try {
                androidx.work.WorkManager.getInstance(mContext).cancelAllWork()
                androidx.work.WorkManager.getInstance(mContext).pruneWork()
            } catch (e: Exception) {
                Log.e(TAG, "Error cleaning up legacy WorkManager tasks", e)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "onListenerConnected: Service lié et actif au framework Android.")
        try {
            val activeNotifs = activeNotifications
            if (activeNotifs != null) {
                for (sbn in activeNotifs) {
                    seenNotificationKeys.add(sbn.key)
                }
            }
            Log.d(TAG, "onListenerConnected: ${seenNotificationKeys.size} notifications actives initialement enregistrées.")
        } catch (e: Exception) {
            Log.e(TAG, "Error populating active notifications on connection", e)
        }
        notificationScope.launch(Dispatchers.IO) {
            checkAndScheduleInitialReminder()
        }
    }

    override fun onDestroy() {
        instance = null
        preferenceManager.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
        notificationScope.cancel()
        seenNotificationKeys.clear()
        super.onDestroy()
    }

    private fun scheduleAlarm(triggerTime: Long) {
        ReminderScheduler.scheduleAlarm(mContext, triggerTime)
    }

    private fun cancelAlarm() {
        ReminderScheduler.cancelAlarm(mContext)
    }

    private fun isAlarmScheduled(): Boolean {
        return ReminderScheduler.isAlarmScheduled(mContext)
    }

    internal suspend fun isNotificationEligible(sbn: StatusBarNotification, appEntry: AppEntryRepository): Pair<Boolean, String> {
        return NotificationFilter.isNotificationEligible(mContext, sbn, appEntry, currentRanking, preferenceManager)
    }

    private suspend fun checkAndScheduleInitialReminder() {
        val isEnabled = preferenceManager.getBoolean("pref_reminder_enabled", false)
        Log.d(TAG, "checkAndScheduleInitialReminder: Vérification initiale (Rappels activés: $isEnabled, Alarme déjà active: ${isAlarmScheduled()})")
        if (isEnabled && !isAlarmScheduled()) {
            val isBatteryGuardEnabled = preferenceManager.getBoolean("pref_battery_guard", false)
            if (isBatteryGuardEnabled) {
                val threshold = preferenceManager.getInt("pref_battery_threshold", 15)
                if (DeviceController.isBatteryLow(mContext, threshold)) {
                    Log.d(TAG, "checkAndScheduleInitialReminder: Battery Guard is active and battery is low. Skipping scheduling.")
                    return
                }
            }
            val notifications = activeNotifications
            if (notifications != null && notifications.isNotEmpty()) {
                val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                val appEntry = AppEntryRepository(appDao)
                var hasEligibleNotification = false

                for (sbn in notifications) {
                    val (eligible, _) = isNotificationEligible(sbn, appEntry)
                    if (eligible) {
                        hasEligibleNotification = true
                        Log.d(TAG, "checkAndScheduleInitialReminder: Notification admissible détectée (pkg: ${sbn.packageName})")
                        break
                    }
                }

                if (hasEligibleNotification) {
                    val delayMinutes = preferenceManager.getInt("pref_reminder_delay", 15)
                    Log.d(TAG, "checkAndScheduleInitialReminder: Planification du premier rappel dans $delayMinutes minute(s).")
                    val triggerTime = System.currentTimeMillis() + (delayMinutes * 60 * 1000L)
                    scheduleAlarm(triggerTime)
                }
            } else {
                Log.d(TAG, "checkAndScheduleInitialReminder: Aucune notification active détectée au démarrage.")
            }
        }
    }

    private suspend fun checkReminders() {
        Log.d(TAG, "checkReminders: Exécution de la vérification de rappel demandée par l'alarme.")
        val pm = mContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:ReminderProcessing")
        wakeLock.acquire(10000L)
        try {
            val isEnabled = preferenceManager.getBoolean("pref_reminder_enabled", false)
            if (isEnabled) {
                val isBatteryGuardEnabled = preferenceManager.getBoolean("pref_battery_guard", false)
                if (isBatteryGuardEnabled) {
                    val threshold = preferenceManager.getInt("pref_battery_threshold", 15)
                    if (DeviceController.isBatteryLow(mContext, threshold)) {
                        Log.d(TAG, "checkReminders: Battery Guard is active and battery is low. Cancelling reminders.")
                        cancelAlarm()
                        return
                    }
                }
                val notifications = activeNotifications
                if (notifications != null && notifications.isNotEmpty()) {
                    val delayMinutes = preferenceManager.getInt("pref_reminder_delay", 10)
                    val intervalMinutes = preferenceManager.getInt("pref_reminder_interval", 5)
                    val delayMs = delayMinutes * 60 * 1000L
                    val intervalMs = intervalMinutes * 60 * 1000L

                    val currentTime = System.currentTimeMillis()

                    val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                    val appEntry = AppEntryRepository(appDao)

                    for (sbn in notifications) {
                        val (eligible, profileId) = isNotificationEligible(sbn, appEntry)
                        Log.d(TAG, "checkReminders: Notification active système -> pkg=${sbn.packageName}, flags=0x${Integer.toHexString(sbn.notification.flags)}, key=${sbn.key}, eligible=$eligible, profile=$profileId")
                    }

                    val eligibleNotifications = notifications.filter { sbn ->
                        isNotificationEligible(sbn, appEntry).first
                    }

                    if (eligibleNotifications.isEmpty()) {
                        Log.d(TAG, "checkReminders: Aucune notification active admissible trouvée, annulation de l'alarme.")
                        cancelAlarm()
                    } else {
                        if (!DeviceController.continueEvent(mContext)) {
                            Log.d(TAG, "checkReminders: continueEvent returned false (DND, screen-on, flat, or battery guard active). Rescheduling next check in $intervalMinutes min.")
                            val triggerTime = System.currentTimeMillis() + intervalMs
                            scheduleAlarm(triggerTime)
                            return
                        }

                        var shouldRemind = false
                        var profileIdToUse = "apps"

                        for (sbn in eligibleNotifications) {
                            val age = currentTime - sbn.postTime
                            Log.d(TAG, "checkReminders: Notification active pour ${sbn.packageName} (Age: ${age / 1000}s, Requis pour premier rappel: ${delayMs / 1000}s)")
                            if (age >= delayMs) {
                                shouldRemind = true
                                val (_, profileId) = isNotificationEligible(sbn, appEntry)
                                profileIdToUse = profileId
                                break
                            }
                        }

                        if (shouldRemind) {
                            val globalFlash = preferenceManager.getBoolean("pref_reminder_flash", true)
                            val globalSound = preferenceManager.getBoolean("pref_reminder_sound", false)
                            val globalVibrate = preferenceManager.getBoolean("pref_reminder_vibrate", false)

                            val shouldFlash = globalFlash && !FlashAlert.isRunning
                            val shouldSound = globalSound

                            val audioManager = mContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            val ringerMode = audioManager.ringerMode

                            val shouldVibrate = globalVibrate || (shouldSound && ringerMode == AudioManager.RINGER_MODE_VIBRATE)

                            Log.d(TAG, "checkReminders: Déclenchement du rappel (Flasher: $shouldFlash, Sonner: $shouldSound, Vibrer: $shouldVibrate)")

                            if (shouldSound && ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                                withContext(Dispatchers.Main) {
                                    val soundUriStr = preferenceManager.getString("pref_reminder_sound_uri", null)
                                    AlertPlayer.playSound(mContext, soundUriStr)
                                }
                            }

                            if (shouldVibrate) {
                                withContext(Dispatchers.Main) {
                                    AlertPlayer.vibrate(mContext)
                                }
                            }

                            if (shouldFlash) {
                                withContext(Dispatchers.Main) {
                                    val pattern = TemplateProvider.getPattern(mContext, profileIdToUse)
                                    val brightness = TemplateProvider.getBrightness(mContext, profileIdToUse)
                                    val flashCount = TemplateProvider.getFlashCount(mContext, profileIdToUse)
                                    FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount, "reminder")
                                }
                            }

                            val triggerTime = System.currentTimeMillis() + intervalMs
                            Log.d(TAG, "checkReminders: Rappel effectué avec succès. Planification du prochain rappel récurrent dans $intervalMinutes minute(s).")
                            scheduleAlarm(triggerTime)
                        } else {
                            var nextTriggerDelay = delayMs
                            for (sbn in eligibleNotifications) {
                                val age = currentTime - sbn.postTime
                                if (age < delayMs) {
                                    val remaining = delayMs - age
                                    if (remaining < nextTriggerDelay) {
                                        nextTriggerDelay = remaining
                                    }
                                }
                            }
                            val triggerTime = System.currentTimeMillis() + nextTriggerDelay
                            Log.d(TAG, "checkReminders: Aucun rappel déclenché (notifications trop récentes). Planification du prochain réveil d'évaluation dans ${nextTriggerDelay / 1000}s.")
                            scheduleAlarm(triggerTime)
                        }
                    }
                } else {
                    Log.d(TAG, "checkReminders: Aucune notification active trouvée, annulation de l'alarme.")
                    cancelAlarm()
                }
            } else {
                Log.d(TAG, "checkReminders: Rappels désactivés dans les paramètres, annulation de l'alarme.")
                cancelAlarm()
            }
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pack = sbn.packageName

        notificationScope.launch(Dispatchers.IO) {
            val pm = mContext.getSystemService(Context.POWER_SERVICE) as PowerManager
            val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:NotificationProcessing")
            wakeLock.acquire(10000L)
            try {
                val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                val appEntry = AppEntryRepository(appDao)

                val (eligible, profileId) = isNotificationEligible(sbn, appEntry)
                if (eligible) {
                    val onlyAlertOnce = (sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0
                    val key = sbn.key
                    val isAlreadySeen = seenNotificationKeys.contains(key)

                    if (onlyAlertOnce && isAlreadySeen) {
                        Log.d(TAG, "onNotificationPosted: Notification avec FLAG_ONLY_ALERT_ONCE déjà vue (key: $key). Ignorer le flash.")
                        return@launch
                    }

                    seenNotificationKeys.add(key)

                    if (DeviceController.continueEvent(mContext)) {
                        val smsPackage = Telephony.Sms.getDefaultSmsPackage(mContext)
                        if (pack == smsPackage) {
                            val timeDiff = System.currentTimeMillis() - FlashAlert.lastSmsHandledTime
                            if (timeDiff > 3000L) {
                                if (!FlashAlert.isRunning) {
                                    val pattern = TemplateProvider.getPattern(mContext, "sms")
                                    val brightness = TemplateProvider.getBrightness(mContext, "sms")
                                    val flashCount = TemplateProvider.getFlashCount(mContext, "sms")
                                    FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount, "sms", "SMS")
                                }
                            }
                        } else {
                            if (!FlashAlert.isRunning) {
                                val pattern = TemplateProvider.getPattern(mContext, profileId)
                                val brightness = TemplateProvider.getBrightness(mContext, profileId)
                                val flashCount = TemplateProvider.getFlashCount(mContext, profileId)
                                val appName = try {
                                    val pm = mContext.packageManager
                                    pm.getApplicationLabel(pm.getApplicationInfo(pack, 0)).toString()
                                } catch (e: Exception) {
                                    pack
                                }
                                FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness, flashCount, profileId, appName)
                            }
                        }
                    } else {
                        Log.d(TAG, "onNotificationPosted: continueEvent a retourné false, flash initial ignoré, mais planification du rappel autorisée.")
                    }
                    checkAndScheduleInitialReminder()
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
        val wasSeen = seenNotificationKeys.remove(sbn.key)
        if (isDefaultDialer(mContext, sbn.packageName)) {
            mCameraImpl.stopStroboscope()
        } else if (CameraAccess.isInfiniteFlashRunning()) {
            val isSms = sbn.packageName == Telephony.Sms.getDefaultSmsPackage(mContext)
            if (wasSeen || isSms) {
                CameraAccess.stopInfiniteFlashIfRunning(mContext, ignoreGracePeriod = true)
            } else {
                notificationScope.launch(Dispatchers.IO) {
                    try {
                        val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                        val appEntry = AppEntryRepository(appDao)
                        val (eligible, _) = isNotificationEligible(sbn, appEntry)
                        if (eligible) {
                            CameraAccess.stopInfiniteFlashIfRunning(mContext, ignoreGracePeriod = true)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error checking eligibility on notification removed", e)
                    }
                }
            }
        }

        notificationScope.launch(Dispatchers.IO) {
            delay(100L)
            val isEnabled = preferenceManager.getBoolean("pref_reminder_enabled", false)
            if (isEnabled) {
                val notifications = activeNotifications
                if (notifications == null || notifications.isEmpty()) {
                    cancelAlarm()
                } else {
                    val appDao = AppDatabase.getAppDataBase(mContext).appSelector()
                    val appEntry = AppEntryRepository(appDao)
                    var hasEligibleNotification = false

                    for (activeSbn in notifications) {
                        if (activeSbn.key == sbn.key) continue
                        val (eligible, _) = isNotificationEligible(activeSbn, appEntry)
                        if (eligible) {
                            hasEligibleNotification = true
                            break
                        }
                    }

                    if (!hasEligibleNotification) {
                        cancelAlarm()
                    }
                }
            }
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

    internal fun contactAllowed(nameOrNumber: String?): Boolean {
        return NotificationFilter.contactAllowed(mContext, preferenceManager, nameOrNumber)
    }
}
