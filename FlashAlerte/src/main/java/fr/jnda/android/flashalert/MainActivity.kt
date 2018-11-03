package fr.jnda.android.flashalert

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Html
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.ui.Informations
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
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem?): Boolean {
        item?.run {
            when(this.itemId){
                R.id.action_info -> {
                    startActivity( Intent(this@MainActivity,Informations::class.java))
                }
                else -> {
                }
            }
        }
        return super.onOptionsItemSelected(item)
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
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(false)
            val title = "<font color=\"#000000\">" + getString(R.string.app_name) + "</font>"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                this.title = Html.fromHtml(title, Html.FROM_HTML_MODE_COMPACT)
            } else {
                @Suppress("DEPRECATION")
                this.title = Html.fromHtml(title)
            }
        }
    }
}
