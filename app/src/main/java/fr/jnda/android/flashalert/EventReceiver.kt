package fr.jnda.android.flashalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.preference.PreferenceManager
import android.provider.ContactsContract.PhoneLookup
import android.provider.Telephony
import android.telephony.TelephonyManager
import android.util.Log
import android.view.Display
import fr.jnda.android.flashalert.impl.CameraImpl
import fr.jnda.android.flashalert.tools.TAG
import java.util.*






class EventReceiver : BroadcastReceiver() {

    lateinit var mCameraImpl: CameraImpl
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var mContext: Context

    override fun onReceive(context: Context, intent: Intent) {

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        mCameraImpl = CameraImpl.newInstance(context)
        mContext = context

        val onScreeOn = sharedPreferences.getBoolean("event_screenon",false)
        val isScreenOn = isScreenOn(mContext)

        if (onScreeOn && isScreenOn)
            return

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

    private fun doStuffSMS(intent: Intent){
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val number = msgs[0].displayOriginatingAddress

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


        state?.let {
            Log.d("EVENT","=> $it")
            when (it) {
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
        Log.d(TAG,"Number is $number")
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
        return if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            var screenOn = false
            for (display in dm.displays) {
                if (display.state != Display.STATE_OFF) {
                    screenOn = true
                }
            }
            screenOn
        } else {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isScreenOn
        }
    }
}
