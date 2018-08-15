package fr.jnda.android.flashalert

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment
import java.util.*


class MainActivity : AppCompatActivity(){


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupActionBar()
        val hasFlash = this.packageManager
                .hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (!hasFlash){
            val alert = AlertDialog.Builder(this)
            alert.apply {
                setTitle(getString(R.string.error))
                setMessage(getString(R.string.alert_no_flash))
                setCancelable(false)
                setPositiveButton(android.R.string.ok){dialog, _ ->
                    dialog.dismiss()
                    finish()
                }
            }
            alert.create().show()
        } else {
            if (savedInstanceState == null) {
                supportFragmentManager.beginTransaction().add(android.R.id.content, SettingsPreferenceFragment()).commit()
            }
        }
        Log.d("Local","=> " + Locale.getDefault().displayLanguage)

    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val fragment = supportFragmentManager.findFragmentById(android.R.id.content)
        fragment?.takeIf {
            it is SettingsPreferenceFragment
        }?.let {
            (it as SettingsPreferenceFragment).onPermissionEvent(requestCode,permissions,grantResults)
        }
    }

    /**
     * Set up the [android.app.ActionBar], if the API is available.
     */
    private fun setupActionBar() {
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
    }
}
