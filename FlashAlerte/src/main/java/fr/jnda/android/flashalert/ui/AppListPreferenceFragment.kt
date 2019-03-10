package fr.jnda.android.flashalert.ui

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.poko.AppItem


class AppListPreferenceFragment: PreferenceFragmentCompat(), Preference.OnPreferenceClickListener {

    lateinit var checkBoxPreference: CheckBoxPreference
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.prefs_apps)
        val screen = preferenceScreen

        val pm = context?.packageManager
        val appList = mutableListOf<AppItem>()
        pm?.let {

            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            packages.filter { pm.getLaunchIntentForPackage(it.packageName) != null }.forEach {
                appList.add(AppItem(pm.getApplicationLabel(it).toString(),it.packageName,false))
            }

        }?:Log.d("Apps","Liste empty")

        appList.sortedBy { it.name.toString().toLowerCase() }.forEach {
            checkBoxPreference = CheckBoxPreference(context)
            checkBoxPreference.apply {
                title =it.name
                key = it.packageId
                onPreferenceClickListener = this@AppListPreferenceFragment
            }
            screen.addPreference(checkBoxPreference)
        }
    }

    override fun onPreferenceClick(preference: Preference?): Boolean {
        Log.d("Onclick","Option selectionnée ${preference?.key}")
        return true
    }
}