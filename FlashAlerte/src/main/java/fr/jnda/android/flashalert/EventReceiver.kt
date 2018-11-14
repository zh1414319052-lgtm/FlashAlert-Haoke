package fr.jnda.android.flashalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.preference.PreferenceManager
import android.provider.ContactsContract.PhoneLookup
import android.provider.Settings
import android.provider.Telephony
import android.telephony.SmsMessage
import android.telephony.TelephonyManager
import fr.jnda.android.flashalert.impl.CameraImpl
import java.util.*




class EventReceiver : BroadcastReceiver() {

    lateinit var mCameraImpl: CameraImpl
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var mContext: Context
    private val actionMMSReceived = "android.provider.Telephony.WAP_PUSH_RECEIVED"
    private val mmsDataType = "application/vnd.wap.mms-message"
    private val zenMode = "zen_mode"
    private val zenModeOff = 0

    override fun onReceive(context: Context, intent: Intent) {

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        mCameraImpl = CameraImpl.newInstance(context)
        mContext = context
        val hasFlash = context.packageManager
                .hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

        if (!hasFlash)
            return

        val isActive = sharedPreferences.getBoolean("isActivate",true)
        if (!isActive)
            return

        val onScreeOn = sharedPreferences.getBoolean("event_screenon",false)
        val isScreenOn = isScreenOn(mContext)

        if (onScreeOn && isScreenOn && !FlashAlert.isRunning)
            return

        val dnd = getDNDMode(context)
        // 0 - If DnD is off.
        // 1 - If DnD is on -RenderScript.Priority Only
        // 2 - If DnD is on - Total Silence
        // 3 - If DnD is on - Alarms Only
        if (dnd > 0 && !sharedPreferences.getBoolean("event_dnd", false) && !FlashAlert.isRunning){
            return
        }
        when(intent.action){
            "android.provider.Telephony.SMS_RECEIVED",
            "android.provider.Telephony.WAP_PUSH_RECEIVED" -> {
                if (sharedPreferences.getBoolean("event_sms",false)){
                    doStuffSMS(intent)
                }
            }
            "android.intent.action.PHONE_STATE" -> {
                if (sharedPreferences.getBoolean("event_call",false)){
                    doStuffCall(intent)
                }
            }
        }
    }



    private fun getMMSPhoneNumber(intent: Intent?): String?{
        val action = intent?.action
        val type = intent?.type

        if(action.equals(actionMMSReceived) && type.equals(mmsDataType)) {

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

    private fun doStuffSMS(intent: Intent){

        val msgs = getMessage(intent)
        val number = if (msgs == null){
            getMMSPhoneNumber(intent)
        } else {
            msgs[0].displayOriginatingAddress
        }
        if (contactAllowed(number)) {
            if (!FlashAlert.isRunning)
                FlashAlert.isRunning = mCameraImpl.toggleStroboscope()

            Timer().schedule(object : TimerTask() {
                override fun run() {
                    if (FlashAlert.isRunning) {
                        FlashAlert.isRunning = false
                        mCameraImpl.stopStroboscope()
                    }
                }
            }, 1500)
        }
    }

    private fun doStuffCall(intent: Intent){
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        state?.apply {
            when (this) {
                "RINGING" -> {
                    if (contactAllowed(number)) {
                        if (!FlashAlert.isRunning)
                            FlashAlert.isRunning = mCameraImpl.toggleStroboscope()
                    }
                }
                "IDLE","OFFHOOK" -> {
                    if (FlashAlert.isRunning) {
                        FlashAlert.isRunning = false
                        mCameraImpl.stopStroboscope()
                    }

                }
            }

        }
    }

    private fun contactAllowed(number: String?) : Boolean{
        if (number == null)
            return false

        when {
            sharedPreferences.getBoolean("settings_all",false) -> return true
            sharedPreferences.getBoolean("settings_contacts",false) -> return try {
                val resolver = mContext.contentResolver
                val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                val c = resolver.query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)

                if (c != null && c.count > 0) {
                    c.close()
                    true
                } else {
                    false
                }
            } catch (ex: Exception) {
                false
            }
            else -> return false
        }
    }

    private fun isScreenOn(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            pm.isInteractive
        } else {
            @Suppress("DEPRECATION")
            pm.isScreenOn
        }
    }

    private fun getDNDMode(context: Context): Int{
        val resolver = context.contentResolver
        return try {
            Settings.Global.getInt(resolver, zenMode)
        } catch (e: Settings.SettingNotFoundException) {
            zenModeOff
        }
    }

    /**
     * Methode de vérification des messages suite à un bug constaté sur android M
     * NPE getMessagesFromIntent ligne 1088
     */
    private fun getMessage(intent: Intent):Array<SmsMessage>? {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.N){
            val messages: Array<Any>?
            try {
                messages = intent.getSerializableExtra("pdus") as? Array<Any>?
            } catch (e: ClassCastException) {
                return null
            }
            return if (messages.isNullOrEmpty()) {
                null
            } else
                Telephony.Sms.Intents.getMessagesFromIntent(intent)
        } else {
            return Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }
    }
}
