package fr.jnda.android.flashalert.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.preference.PreferenceManager
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.tools.RegexHelper
import fr.jnda.android.flashalert.tools.TAG
import java.util.*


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

    private val arrayKeys = arrayListOf("settings_all","settings_contacts","settings_one")
    private lateinit var permissionHelper: PermissionHelper
    private lateinit var mContext: Context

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
                "android.permission.READ_PHONE_STATE",
                "android.permission.READ_CALL_LOG"-> {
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

    @SuppressLint("InflateParams")
    override fun onSharedPreferenceChanged(p0: SharedPreferences?, p1: String?) {

        if (p0 != null && p1 != null ) {
            if (p1.equals("settings_number",false)){
                Log.d(TAG,"No action")
            } else if (p0.getBoolean(p1, false)){
                when (p1) {
                    "event_call" -> {
                        if (!permissionHelper.callHasPermission())
                            permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CALL_LOG)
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
                        val switch = findPreference("settings_one") as androidx.preference.SwitchPreference
                        AlertDialog.Builder(mContext).apply {
                            setTitle("Entrez le numéro de téléphone")

                            val inflater = LayoutInflater.from(this@SettingsPreferenceFragment.activity)
                            val v = inflater.inflate(R.layout.alertdial_event_one, null)
                            val prefix = v.findViewById<Spinner>(R.id.id_phoneprefix)
                            val label = v.findViewById<TextView>(R.id.id_prefixlbl)
                            val lines = resources.getStringArray(R.array.pays)
                            prefix.onItemSelectedListener = object : AdapterView.OnItemSelectedListener{
                                override fun onNothingSelected(parent: AdapterView<*>?) {
                                    Log.d("Event","=> onNothingSelected")
                                    label.text = ""
                                }

                                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                                    Log.d("Event","=> onNothingSelected")
                                    label.text = String.format(getString(R.string.select_pays), lines[position].toString())
                                }
                            }

                            val phoneNumber = v.findViewById<EditText>(R.id.id_phonenumber)
                            setView(v)

                            setPositiveButton("Ok") { _, _ ->
                                run {
                                    val regex = RegexHelper.getRegex(prefix.selectedItem as String)
                                    val concatPhone = prefix.selectedItem as String + phoneNumber.text.toString()
                                    if (concatPhone.matches(regex)){
                                        Log.d("Event", "$concatPhone match")
                                        PreferenceManager.getDefaultSharedPreferences(mContext).edit().putString("settings_number", concatPhone).apply()
                                        switch.summary = concatPhone
                                    } else {
                                        switch.summary =""
                                        switch.isChecked = false
                                        Log.d("Event", "$concatPhone does not match")
                                        PreferenceManager.getDefaultSharedPreferences(mContext).edit().putString("settings_number", "").apply()
                                        Toast.makeText(this@SettingsPreferenceFragment.mContext,"Le numéro $concatPhone n'est pas valide",Toast.LENGTH_LONG).show()
                                    }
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
        context?.let {
            mContext = context
        }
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
        val switchSMS = findPreference("event_sms") as androidx.preference.SwitchPreference
        val switchCall = findPreference("event_call") as androidx.preference.SwitchPreference
        val switchContact = findPreference("settings_contacts") as androidx.preference.SwitchPreference
        val switchOne = findPreference("settings_one") as androidx.preference.SwitchPreference
        if ("fr_fr".equals(Locale.getDefault().toString(),false)){
            switchOne.summary = PreferenceManager.getDefaultSharedPreferences(activity).getString("settings_number", "")
            switchOne.isVisible = true
        } else {
            switchOne.isVisible = false
        }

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