package fr.jnda.android.flashalert.ui

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.preference.PreferenceManager
import android.util.Log
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.tools.TAG



/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class SettingsPreferenceFragment : androidx.preference.PreferenceFragment(),
        SharedPreferences.OnSharedPreferenceChangeListener,
        IPermissionCallBack {

    private val arrayKeys = arrayListOf("settings_all","settings_contacts","settings_one")
    private lateinit var permissionHelper: PermissionHelper


    override fun onPermissionEvent(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {

        for(i in permissions.indices){
            when(permissions[i]){
                "android.permission.RECEIVE_MMS",
                "android.permission.RECEIVE_SMS" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED){
                        val switch = findPreference("event_sms") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    }
                }
                "android.permission.READ_PHONE_STATE" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED){
                        val switch = findPreference("event_call") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    }
                }
                "settings_contacts" -> {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED){
                        val switch = findPreference("settings_contacts") as androidx.preference.SwitchPreference
                        switch.isChecked = false
                    } else {
                        disableOther("settings_contacts")
                    }
                }
            }
        }
    }

    override fun onSharedPreferenceChanged(p0: SharedPreferences?, p1: String?) {

        if (p0 != null && p1 != null ) {
            if (p1.equals("settings_number",false)){
                Log.d(TAG,"No action")
            } else if (p0.getBoolean(p1, false)){
                when (p1) {
                    "event_call" -> {
                        if (!permissionHelper.callHasPermission())
                            permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE)
                    }
                    "event_sms" -> {
                        if (!permissionHelper.smsHasPermission())
                            permissionHelper.askPermission(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)
                    }
                    "settings_contacts" -> {
                        if (!permissionHelper.contactsHasPermission())
                            permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
                        else
                            disableOther(p1)
                    }
                    "settings_one" -> {
                        AlertDialog.Builder(activity).apply {
                            setTitle("Entrez le numéro de téléphone")

                            val inflater = LayoutInflater.from(this@SettingsPreferenceFragment.activity)
                            val v = inflater.inflate(R.layout.alertdial_event_one, null)
                            val prefix = v.findViewById<Spinner>(R.id.id_phoneprefix)
                            val phoneNumber = v.findViewById<EditText>(R.id.id_phonenumber)
                            setView(v)

                            setPositiveButton("Ok") { _, _ ->
                                run {
                                    // TODO Fix phone number
                                   Log.d("Event","Prefix => ${prefix.selectedItem}")
                                   Log.d("Event","PhoneNumber => ${phoneNumber.text}")
                                  //  val switch = findPreference("settings_one") as androidx.preference.SwitchPreference
                                  //  switch.summary = input.text.toString()
                                  //  PreferenceManager.getDefaultSharedPreferences(activity).edit().putString("settings_number", input.text.toString()).apply()
                                }
                            }
                        }.create().show()
                        disableOther(p1)
                    }
                    else -> disableOther(p1)
                }
            }
        }
    }

    override fun onAttach(context: Context?) {
        super.onAttach(context)
        PreferenceManager.getDefaultSharedPreferences(activity).registerOnSharedPreferenceChangeListener(this)

    }

    override fun onDetach() {
        super.onDetach()
        PreferenceManager.getDefaultSharedPreferences(activity).unregisterOnSharedPreferenceChangeListener(this)

    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        permissionHelper = PermissionHelper(activity)
        if (!permissionHelper.cameraHasPermission()) {
            permissionHelper.displayInfo()
        }

        addPreferencesFromResource(R.xml.pref_event)
        addPreferencesFromResource(R.xml.pref_settings)
        val switchSMS = findPreference("event_sms") as androidx.preference.SwitchPreference
        val switchCall = findPreference("event_call") as androidx.preference.SwitchPreference
        val switchContact = findPreference("settings_contacts") as androidx.preference.SwitchPreference
        switchSMS.isChecked = permissionHelper.smsHasPermission()
        switchCall.isChecked = permissionHelper.callHasPermission()
        switchContact.isChecked = (PreferenceManager.getDefaultSharedPreferences(activity).getBoolean("settings_contacts",false) && permissionHelper.contactsHasPermission())
    }

    private fun disableOther(str: String){
        arrayKeys.filter { it != str }.forEach {
            val switch = findPreference(it) as androidx.preference.SwitchPreference
            switch.isChecked = false

        }
    }
}