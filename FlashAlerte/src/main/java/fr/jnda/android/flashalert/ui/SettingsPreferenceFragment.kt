package fr.jnda.android.flashalert.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.preference.PreferenceManager
import android.util.Log
import androidx.preference.Preference
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.PermissionHelper


/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class SettingsPreferenceFragment : androidx.preference.PreferenceFragmentCompat(),
        SharedPreferences.OnSharedPreferenceChangeListener,
        IPermissionCallBack {

    private val arrayKeys = arrayListOf("settings_all", "settings_contacts")
    private lateinit var permissionHelper: PermissionHelper
    private lateinit var mContext: Context
    private lateinit var mActivity: MainActivity


    override fun onResume() {
        super.onResume()
        val startSwitch = findPreference("isActivate") as androidx.preference.SwitchPreference
        startSwitch.isChecked = PreferenceManager.getDefaultSharedPreferences(mContext).getBoolean("isActivate", true)
    }
    override fun onPermissionEvent(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {

        for (i in permissions.indices) {
            Log.d("JNDA","Permissions " + permissions[i])
            when (permissions[i]) {
                "android.permission.RECEIVE_MMS",
                "android.permission.RECEIVE_SMS" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                        val switch = findPreference("event_sms") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    }
                }
                "android.permission.READ_PHONE_STATE",
                "android.permission.READ_CALL_LOG" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                        val switch = findPreference("event_call") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    }
                }
                "android.permission.READ_CONTACTS" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                        val switch = findPreference("settings_contacts") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    } else {
                        disableOther("settings_contacts")
                    }
                }
                "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" -> {
                    Log.d("JNDA","Notification")
                    val notification = findPreference<Preference>("event_apps")
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                        notification.summary = getString(R.string.notify_list_apps)
                    } else {
                        notification.summary = getString(R.string.notify_grant_permission)
                    }
                }
            }
        }
    }

    @SuppressLint("InflateParams")
    override fun onSharedPreferenceChanged(p0: SharedPreferences?, p1: String?) {

        if (p0 != null && p1 != null) {
            val checked = p0.getBoolean(p1, false)

            when {
                p1 == "settings_dayAndNight" -> {
                    mActivity.changeNightStyle(checked)
                }
                p1 == "event_call" && checked -> {
                    if (!permissionHelper.callHasPermission())
                        permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
                }
                p1 == "event_sms" && checked -> {
                    if (!permissionHelper.smsHasPermission())
                        permissionHelper.askPermission(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)
                }
                p1 == "settings_contacts" && checked -> {
                    if (!permissionHelper.contactsHasPermission())
                        permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
                    else
                        disableOther(p1)
                }
                p1 == "isActivate" -> {
                    val intent = Intent(context, Widget::class.java)
                    intent.action = ACTION_WIDGET
                    intent.putExtra("state",checked)
                    mContext.sendBroadcast(intent)
                }
                checked -> disableOther(p1)
            }

        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mContext = context
        mActivity = context as MainActivity

        PreferenceManager.getDefaultSharedPreferences(mContext).registerOnSharedPreferenceChangeListener(this)

    }

    override fun onDetach() {
        super.onDetach()
        PreferenceManager.getDefaultSharedPreferences(mContext).unregisterOnSharedPreferenceChangeListener(this)

    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        permissionHelper = PermissionHelper(activity!!)
        if (!permissionHelper.cameraHasPermission()) {
            permissionHelper.displayInfo()
        }

        addPreferencesFromResource(R.xml.pref_event)
        addPreferencesFromResource(R.xml.pref_settings)
        addPreferencesFromResource(R.xml.pref_other)
        val switchSMS = findPreference("event_sms") as androidx.preference.SwitchPreference
        val switchCall = findPreference("event_call") as androidx.preference.SwitchPreference
        val switchContact = findPreference("settings_contacts") as androidx.preference.SwitchPreference
        switchSMS.isChecked = (PreferenceManager.getDefaultSharedPreferences(activity).getBoolean("event_sms", false) && permissionHelper.smsHasPermission())
        switchCall.isChecked = (PreferenceManager.getDefaultSharedPreferences(activity).getBoolean("event_call", false) && permissionHelper.callHasPermission())
        switchContact.isChecked = (PreferenceManager.getDefaultSharedPreferences(activity).getBoolean("settings_contacts", false) && permissionHelper.contactsHasPermission())

        val notifyapps = findPreference<Preference>("event_apps")

        val granted = permissionHelper.canReadNotifications()

        if(granted)
            notifyapps.summary = getString(R.string.notify_list_apps)
        else
            notifyapps.summary = getString(R.string.notify_grant_permission)

        notifyapps.setOnPreferenceClickListener{
            if (granted) {
                mActivity.invalidateOptionsMenu()
                mActivity.supportFragmentManager.beginTransaction().replace(android.R.id.content, AppListPreferenceFragment(), "NOTIFYAPP").addToBackStack("NOTIFYAPP").commit()
            } else {
                permissionHelper.buildNotificationServiceAlertDialog().show()
            }
            true
        }
    }

    private fun disableOther(str: String) {
        if (arrayKeys.contains(str)) {

            arrayKeys.filter { it != str }.forEach {
                val switch = findPreference(it) as androidx.preference.SwitchPreference
                switch.isChecked = false
            }
        }
    }
}