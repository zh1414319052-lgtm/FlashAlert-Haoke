package fr.jnda.android.flashalert.tools

import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log


class NotificationService : NotificationListenerService() {

    lateinit var mContext: Context

    override fun onCreate() {
        super.onCreate()
        mContext = applicationContext
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pack = sbn.packageName
        var ticker = ""
        if (sbn.notification.tickerText != null) {
            ticker = sbn.notification.tickerText.toString()
        }

        val extras = sbn.notification.extras
        val title = extras.getString("android.title")
        val text = extras.getCharSequence("android.text")
        val id = sbn.id

        Log.i("Notification", "Package $pack")
        Log.i("Notification","Ticker $ticker")
        Log.i("Notification","Title $title")
        Log.i("Notification","Text $text")
        Log.i("Notification","Id $id")

    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        Log.i("Msg", "Notification Removed")

    }
}
