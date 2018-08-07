package fr.jnda.android.flashalert

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment




class MainActivity : AppCompatActivity(){


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupActionBar()
        val hasFlash = this.packageManager
                .hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (!hasFlash){
            val alert = AlertDialog.Builder(this)
            alert.apply {
                setTitle("Erreur")
                setMessage("Votre terminal semble ne pas avoir de flash.L'application ne pourra pas fonctionner.")
                setCancelable(false)
                setPositiveButton(android.R.string.ok){dialog, _ ->
                    dialog.dismiss()
                    finish()
                }
            }
            alert.create().show()
        } else {
            if (savedInstanceState == null) {
                fragmentManager.beginTransaction().add(android.R.id.content, SettingsPreferenceFragment()).commit()
            }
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
}
