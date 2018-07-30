package fr.jnda.android.flashalert

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.preference.PreferenceManager
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.tools.TAG


class MainActivity : AppCompatActivity(){


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupActionBar()
        if (savedInstanceState == null) {
            fragmentManager.beginTransaction().add(android.R.id.content, SettingsPreferenceFragment()).commit()
        }

    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val fragment = fragmentManager.findFragmentById(android.R.id.content)
        if ( fragment is SettingsPreferenceFragment){
            (fragment as IPermissionCallBack).onPermissionEvent(requestCode,permissions,grantResults)
        }
    }

    /**
     * Set up the [android.app.ActionBar], if the API is available.
     */
    private fun setupActionBar() {
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
    }


    /**
     * This fragment shows notification preferences only. It is used when the
     * activity is showing a two-pane settings UI.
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
                            // TODO change edittext for index
                            val input = EditText(activity)
                            val lp = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.MATCH_PARENT)
                            lp.marginStart = 10
                            lp.marginEnd = 10
                            input.layoutParams = lp
                            input.inputType = InputType.TYPE_CLASS_PHONE
                            AlertDialog.Builder(activity).apply {
                                setTitle("Entrez le numéro de téléphone")
                                setView(input)
                                setPositiveButton("Ok") { _, _ ->
                                    run {
                                        // TODO Fix phone number
                                        val switch = findPreference("settings_one") as androidx.preference.SwitchPreference
                                        switch.summary = input.text.toString()
                                        PreferenceManager.getDefaultSharedPreferences(activity).edit().putString("settings_number", input.text.toString()).apply()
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
}
