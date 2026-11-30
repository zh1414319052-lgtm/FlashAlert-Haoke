package fr.jnda.android.flashalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.ContactsContract.PhoneLookup
import android.provider.Telephony
import android.telephony.SmsMessage
import android.telephony.TelephonyManager
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.AlertHistoryStore
import fr.jnda.android.flashalert.tools.DeviceController
import fr.jnda.android.flashalert.tools.FlashLog as Log
import fr.jnda.android.flashalert.tools.KeywordFilter
import fr.jnda.android.flashalert.tools.TemplateProvider
import fr.jnda.android.flashalert.tools.VipContactManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

private const val TAG = "EventReceiver"

class EventReceiver : BroadcastReceiver() {

    lateinit var mCameraImpl: CameraAccess
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var mContext: Context
    private val actionMMSReceived = "android.provider.Telephony.WAP_PUSH_RECEIVED"
    private val mmsDataType = "application/vnd.wap.mms-message"
    private val evenScope = MainScope()

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        mCameraImpl = CameraAccess(context)
        mContext = context
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:EventProcessing")
        wakeLock.acquire(10000L)

        evenScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "onReceive: action ${intent.action}")
                when (intent.action) {
                    "android.provider.Telephony.SMS_RECEIVED",
                    "android.provider.Telephony.WAP_PUSH_RECEIVED" -> {
                        if (sharedPreferences.getBoolean("event_sms", false)) {
                            doStuffSMS(intent)
                        }
                    }
                    "android.intent.action.PHONE_STATE" -> {
                        if (sharedPreferences.getBoolean("event_call", false)) {
                            doStuffCall(intent)
                        }
                    }
                }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
                pendingResult.finish()
            }
        }
    }

    private fun getMMSPhoneNumber(intent: Intent?): String? {
        val action = intent?.action
        val type = intent?.type

        if (action.equals(actionMMSReceived) && type.equals(mmsDataType)) {
            val bundle: Bundle? = intent?.extras
            if (bundle != null) {
                val buffer = bundle.getByteArray("data")
                if (buffer != null) {
                    var incomingNumber = String(buffer)
                    var indx = incomingNumber.indexOf("/TYPE")
                    if (indx > 0 && (indx - 15) > 0) {
                        val newIndx = indx - 15
                        incomingNumber = incomingNumber.substring(newIndx, indx)
                        indx = incomingNumber.indexOf("+")
                        if (indx > 0) {
                            incomingNumber = incomingNumber.substring(indx)
                            return incomingNumber
                        }
                    }
                }
            }
        }
        return null
    }

    private suspend fun doStuffSMS(intent: Intent) {
        val msgs = getMessage(intent)
        val number = if (msgs == null) {
            getMMSPhoneNumber(intent)
        } else {
            msgs.firstOrNull()?.displayOriginatingAddress
        }
        val body = msgs?.joinToString(" ") { it.messageBody.orEmpty() }
        val sourceName = number?.takeIf { it.isNotBlank() } ?: "SMS"
        val isVip = VipContactManager.isVipMatch(mContext, sharedPreferences, number)

        if (!isVip && !contactAllowed(number)) {
            return
        }

        if (!isVip) {
            val kwResult = KeywordFilter.evaluate(sharedPreferences, number, body)
            if (kwResult != KeywordFilter.Result.ALLOWED) {
                val reason = if (kwResult == KeywordFilter.Result.BLOCKED_BLACKLIST) {
                    AlertHistoryStore.REASON_KEYWORD_BLACKLIST
                } else {
                    AlertHistoryStore.REASON_KEYWORD_WHITELIST
                }
                AlertHistoryStore.record(mContext, AlertHistoryStore.EVENT_SMS, sourceName, false, reason)
                return
            }
        }

        val decision = DeviceController.evaluateEvent(mContext, isVip = isVip)
        if (!decision.allowed) {
            AlertHistoryStore.record(mContext, AlertHistoryStore.EVENT_SMS, sourceName, false, decision.reasonCode)
            return
        }

        FlashAlert.lastSmsHandledTime = System.currentTimeMillis()
        if (!FlashAlert.isRunning) {
            val profileId = if (isVip) VipContactManager.getVipProfile(sharedPreferences) else "sms"
            val colorOverride = if (isVip) VipContactManager.getVipColorInt(sharedPreferences) else null
            val pattern = TemplateProvider.getPattern(mContext, profileId)
            val brightness = TemplateProvider.getBrightness(mContext, profileId)
            val flashCount = TemplateProvider.getFlashCount(mContext, profileId)
            val started = mCameraImpl.toggleStroboscope(
                templates = pattern,
                brightness = brightness,
                flashCount = flashCount,
                eventType = "sms",
                sourceLabel = sourceName,
                colorOverride = colorOverride
            )
            FlashAlert.isRunning = started
            if (started) {
                AlertHistoryStore.record(mContext, AlertHistoryStore.EVENT_SMS, sourceName, true, decision.reasonCode)
            }
        }
    }

    private suspend fun doStuffCall(intent: Intent) {
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        Log.d(TAG, "doStuffCall state : $state")
        when (state) {
            "RINGING" -> {
                val sourceName = number?.takeIf { it.isNotBlank() } ?: "Call"
                val isVip = VipContactManager.isVipMatch(mContext, sharedPreferences, number)
                if (!isVip && !contactAllowed(number)) {
                    return
                }
                val decision = DeviceController.evaluateEvent(mContext, isVip = isVip)
                if (!decision.allowed) {
                    AlertHistoryStore.record(mContext, AlertHistoryStore.EVENT_CALL, sourceName, false, decision.reasonCode)
                    return
                }
                if (!FlashAlert.isRunning) {
                    val profileId = if (isVip) VipContactManager.getVipProfile(sharedPreferences) else "call"
                    val colorOverride = if (isVip) VipContactManager.getVipColorInt(sharedPreferences) else null
                    val pattern = TemplateProvider.getPattern(mContext, profileId)
                    val brightness = TemplateProvider.getBrightness(mContext, profileId)
                    val flashCount = TemplateProvider.getFlashCount(mContext, profileId)
                    val started = mCameraImpl.toggleStroboscope(
                        templates = pattern,
                        brightness = brightness,
                        flashCount = flashCount,
                        eventType = "call",
                        sourceLabel = sourceName,
                        colorOverride = colorOverride
                    )
                    FlashAlert.isRunning = started
                    if (started) {
                        AlertHistoryStore.record(mContext, AlertHistoryStore.EVENT_CALL, sourceName, true, decision.reasonCode)
                    }
                }
            }
            "IDLE", "OFFHOOK" -> {
                FlashAlert.isRunning = false
                mCameraImpl.stopStroboscope()
            }
        }
    }

    private fun contactAllowed(number: String?): Boolean {
        return when {
            sharedPreferences.getBoolean("settings_all", true) -> true
            sharedPreferences.getBoolean("settings_contacts", false) -> try {
                if (number == null) return false
                val resolver = mContext.contentResolver
                val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                resolver.query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    cursor.count > 0
                } ?: false
            } catch (_: Exception) {
                false
            }
            else -> false
        }
    }

    private fun getMessage(intent: Intent): Array<SmsMessage>? {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.N) {
            val messages: Array<Any>?
            try {
                @Suppress("UNCHECKED_CAST")
                messages = intent.getSerializableExtra("pdus") as? Array<Any>?
            } catch (_: ClassCastException) {
                return null
            }
            return if (messages.isNullOrEmpty()) {
                null
            } else {
                Telephony.Sms.Intents.getMessagesFromIntent(intent)
            }
        } else {
            return Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }
    }
}
