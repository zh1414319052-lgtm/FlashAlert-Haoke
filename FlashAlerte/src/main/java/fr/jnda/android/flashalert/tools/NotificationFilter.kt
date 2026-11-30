package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.annotation.RequiresApi
import fr.jnda.android.flashalert.BuildConfig
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.tools.FlashLog as Log

object NotificationFilter {

    private const val TAG = "NotificationFilter"

    suspend fun isNotificationEligible(
        context: Context,
        sbn: StatusBarNotification,
        appEntry: AppEntryRepository,
        currentRanking: NotificationListenerService.RankingMap?,
        preferenceManager: SharedPreferences
    ): Pair<Boolean, String> {
        val FLAG_BUBBLE = 0x00001000
        val hasBubbleFlag = (sbn.notification.flags and FLAG_BUBBLE) != 0
        val hasBubbleMetadata = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            BubbleHelper.hasBubbleMetadata(sbn.notification)
        } else false
        val suppressNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            BubbleHelper.isNotificationSuppressed(sbn.notification)
        } else false

        var isConversation = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val ranking = NotificationListenerService.Ranking()
            if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    isConversation = ranking.isConversation
                }
            }
        }

        Log.d(TAG, "isNotificationEligible DIAGNOSTIC -> " +
            "pkg=${sbn.packageName}, " +
            "flags=0x${Integer.toHexString(sbn.notification.flags)}, " +
            "hasBubbleFlag=$hasBubbleFlag, " +
            "hasBubbleMetadata=$hasBubbleMetadata, " +
            "suppressNotification=$suppressNotification, " +
            "isConversation=$isConversation, " +
            "isClearable=${sbn.isClearable}, " +
            "isOngoing=${sbn.isOngoing}, " +
            "category=${sbn.notification.category}"
        )

        if (hasBubbleFlag || suppressNotification) return Pair(false, "apps")

        if (!sbn.isClearable) return Pair(false, "apps")
        if (sbn.isOngoing) return Pair(false, "apps")
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return Pair(false, "apps")

        val category = sbn.notification.category
        if (category == Notification.CATEGORY_SERVICE ||
            category == Notification.CATEGORY_TRANSPORT ||
            category == Notification.CATEGORY_STATUS ||
            category == Notification.CATEGORY_PROGRESS ||
            category == "navigation" ||
            category == "location_sharing"
        ) {
            return Pair(false, "apps")
        }

        val importance: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val ranking = NotificationListenerService.Ranking()
            if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                ranking.importance
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
        } else {
            @Suppress("DEPRECATION")
            sbn.notification.priority
        }

        val highPriorityOnly = preferenceManager.getBoolean("event_notification_high_priority", false)
        val isImportant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val minImportance = if (highPriorityOnly) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
            importance >= minImportance
        } else {
            @Suppress("DEPRECATION")
            val minPriority = if (highPriorityOnly) Notification.PRIORITY_HIGH else Notification.PRIORITY_DEFAULT
            importance >= minPriority
        }
        if (!isImportant) return Pair(false, "apps")

        val pack = sbn.packageName
        val smsPackage = Telephony.Sms.getDefaultSmsPackage(context)
        val extras = sbn.notification.extras
        val notifTitle = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val notifText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val notifBigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

        if (pack == smsPackage) {
            val isSmsEnabled = preferenceManager.getBoolean("event_sms", false)
            if (isSmsEnabled) {
                val isVip = VipContactManager.isVipMatch(context, preferenceManager, notifTitle)
                if (isVip || contactAllowed(context, preferenceManager, notifTitle)) {
                    val kwResult = KeywordFilter.evaluate(preferenceManager, notifTitle, notifText, notifBigText)
                    if (kwResult != KeywordFilter.Result.ALLOWED && !isVip) {
                        val reason = if (kwResult == KeywordFilter.Result.BLOCKED_BLACKLIST) {
                            AlertHistoryStore.REASON_KEYWORD_BLACKLIST
                        } else {
                            AlertHistoryStore.REASON_KEYWORD_WHITELIST
                        }
                        AlertHistoryStore.record(context, AlertHistoryStore.EVENT_SMS, notifTitle ?: "SMS", false, reason)
                        return Pair(false, "sms")
                    }
                    val profile = if (isVip) VipContactManager.getVipProfile(preferenceManager) else "sms"
                    return Pair(true, profile)
                }
            }
        } else {
            val isAppsEnabled = preferenceManager.getBoolean("event_apps", true)
            if (!isAppsEnabled) {
                return Pair(false, "apps")
            }
            if (BuildConfig.DEBUG && pack == context.packageName) {
                return Pair(true, "apps")
            }
            val item = appEntry.getItemByPackage(pack)
            if (item != null && item.selected) {
                val isVip = VipContactManager.isVipMatch(context, preferenceManager, notifTitle)
                val kwResult = KeywordFilter.evaluate(preferenceManager, notifTitle, notifText, notifBigText)
                if (kwResult != KeywordFilter.Result.ALLOWED && !isVip) {
                    val reason = if (kwResult == KeywordFilter.Result.BLOCKED_BLACKLIST) {
                        AlertHistoryStore.REASON_KEYWORD_BLACKLIST
                    } else {
                        AlertHistoryStore.REASON_KEYWORD_WHITELIST
                    }
                    AlertHistoryStore.record(context, AlertHistoryStore.EVENT_APPS, item.name, false, reason)
                    return Pair(false, "apps")
                }
                val profile = if (isVip) VipContactManager.getVipProfile(preferenceManager) else (item.profileId ?: "apps")
                return Pair(true, profile)
            }
        }
        return Pair(false, "apps")
    }

    fun contactAllowed(context: Context, preferenceManager: SharedPreferences, nameOrNumber: String?): Boolean {
        if (nameOrNumber.isNullOrEmpty()) return false
        if (preferenceManager.getBoolean("settings_all", true)) return true
        if (preferenceManager.getBoolean("settings_contacts", false)) {
            return try {
                val resolver = context.contentResolver
                if (nameOrNumber.any { it.isDigit() }) {
                    val uri = android.net.Uri.withAppendedPath(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(nameOrNumber))
                    val foundByPhone = resolver.query(uri, arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        cursor.count > 0
                    } ?: false
                    if (foundByPhone) return true
                }
                val uri = android.provider.ContactsContract.Contacts.CONTENT_URI
                val selection = "${android.provider.ContactsContract.Contacts.DISPLAY_NAME} = ?"
                resolver.query(uri, arrayOf(android.provider.ContactsContract.Contacts._ID), selection, arrayOf(nameOrNumber), null)?.use { cursor ->
                    cursor.count > 0
                } ?: false
            } catch (ex: Exception) {
                false
            }
        }
        return false
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object BubbleHelper {
        fun hasBubbleMetadata(notification: Notification): Boolean {
            return notification.bubbleMetadata != null
        }

        fun isNotificationSuppressed(notification: Notification): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return notification.bubbleMetadata?.isNotificationSuppressed == true
            }
            return false
        }
    }
}
