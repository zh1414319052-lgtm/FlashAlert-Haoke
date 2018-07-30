package fr.jnda.android.flashalert

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment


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
}
