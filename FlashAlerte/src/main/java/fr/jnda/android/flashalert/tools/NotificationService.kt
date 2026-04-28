package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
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


class NotificationService : NotificationListenerService() {

    private lateinit var mContext: Context
    lateinit var mCameraImpl: CameraAccess//CameraImpl
    private val notificationScope = MainScope()
    private val TAG = "NotificationService"
    private lateinit var preferenceManager: SharedPreferences

    override fun onCreate() {
        super.onCreate()
        mContext = applicationContext
        mCameraImpl = CameraAccess(mContext)
        preferenceManager = PreferenceManager.getDefaultSharedPreferences(mContext)
    }

    override fun onDestroy() {
        notificationScope.cancel()
        super.onDestroy()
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
            try {
                val smsPackage = Telephony.Sms.getDefaultSmsPackage(mContext)
                val callerPackage = mContext.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?:"empty"

                if (pack != smsPackage && pack != callerPackage && DeviceController.continueEvent(mContext)) {

                    val selectorDao = AppDatabase.INSTANCE?.appSelector()
                    if (selectorDao != null) {
                        val appEntry = AppEntryRepository(selectorDao)
                        val item = appEntry.getItemByPackage(pack)
                        if (item != null && item.selected) {
                            if (!FlashAlert.isRunning) {
                                val profileId = item.profileId ?: "apps"
                                val pattern = TemplateProvider.getPattern(mContext, profileId)
                                val brightness = TemplateProvider.getBrightness(mContext, profileId)
                                FlashAlert.isRunning = mCameraImpl.toggleStroboscope(pattern, brightness)
                            }

                            delay(1500)

                            if (FlashAlert.isRunning) {
                                FlashAlert.isRunning = false
                                withContext(Dispatchers.Main) {
                                    mCameraImpl.stopStroboscope()
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in onNotificationPosted", e)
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

}
