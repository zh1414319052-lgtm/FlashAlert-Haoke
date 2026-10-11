package fr.jnda.android.flashalert

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Html
import android.view.Menu
import android.view.MenuItem
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.databinding.ActivityMainBinding
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.ui.AppListFragment
import fr.jnda.android.flashalert.ui.Informations
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment


class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var permissionHelper: PermissionHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setSupportActionBar(binding.toolbar)
        setupActionBar()
        permissionHelper = PermissionHelper(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars())
            binding.appBar.updatePadding(top = insets.top)
            binding.dashboardContent.updatePadding(bottom = insets.bottom)
            binding.fragmentContainer.updatePadding(bottom = insets.bottom)
            windowInsets
        }

        initDashboard()
        checkOnboarding()
        
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (supportFragmentManager.backStackEntryCount > 0) {
                    supportFragmentManager.popBackStack()
                    invalidateOptionsMenu()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        supportFragmentManager.addOnBackStackChangedListener {
            val isFragmentVisible = supportFragmentManager.backStackEntryCount > 0
            val isAppList = if (isFragmentVisible) {
                val lastEntry = supportFragmentManager.getBackStackEntryAt(supportFragmentManager.backStackEntryCount - 1)
                lastEntry.name == "NOTIFYAPP"
            } else {
                false
            }
            
            binding.appBar.isVisible = !isAppList
            binding.toolbar.title = if (isFragmentVisible) "" else getString(R.string.app_name)
            binding.dashboardContent.isVisible = !isFragmentVisible
            binding.fragmentContainer.isVisible = isFragmentVisible
            supportActionBar?.setDisplayHomeAsUpEnabled(isFragmentVisible && !isAppList)
        }
    }



    private fun initDashboard() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        
        binding.mainSwitch.isChecked = prefs.getBoolean("isActivate", true)
        binding.switchCalls.isChecked = prefs.getBoolean("event_call", false)
        binding.switchSms.isChecked = prefs.getBoolean("event_sms", false)
        
        updateStatusText(binding.mainSwitch.isChecked)

        binding.mainSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("isActivate", isChecked).apply()
            updateStatusText(isChecked)
            fr.jnda.android.flashalert.ui.FlashAlertWidget.updateAllWidgets(this)
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.switchCalls.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && !permissionHelper.callHasPermission()) {
                permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
            }
            prefs.edit().putBoolean("event_call", isChecked).apply()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.switchSms.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && !permissionHelper.smsHasPermission()) {
                permissionHelper.askPermission(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)
            }
            prefs.edit().putBoolean("event_sms", isChecked).apply()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.cardApps.setOnClickListener {
            if (permissionHelper.canReadNotifications()) {
                showFragment(AppListFragment(), "NOTIFYAPP")
            } else {
                permissionHelper.buildNotificationServiceAlertDialog().show()
            }
        }

        binding.btnSettings.setOnClickListener {
            showFragment(SettingsPreferenceFragment(), "SETTINGS")
        }

        binding.btnInfo.setOnClickListener {
            startActivity(Intent(this, Informations::class.java))
        }
    }

    private fun checkOnboarding() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (!prefs.getBoolean("onboarding_completed", false)) {
            startActivity(Intent(this, fr.jnda.android.flashalert.ui.onboarding.OnboardingActivity::class.java))
        }
    }

    private fun updateStatusText(isActive: Boolean) {
        binding.statusText.text = getString(if (isActive) R.string.tile_enabled else R.string.tile_disabled)
    }

    private fun showFragment(fragment: androidx.fragment.app.Fragment, tag: String) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment, tag)
            .addToBackStack(tag)
            .commit()
        invalidateOptionsMenu()
    }


    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        if (BuildConfig.DEBUG) {
            menu?.add(Menu.NONE, 999, Menu.NONE, getString(R.string.menu_debug_simulator))
        }
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu?): Boolean {
        val fragment = supportFragmentManager.findFragmentByTag("NOTIFYAPP")
        val refresh = fragment != null && fragment.isVisible
        menu?.findItem(R.id.action_refresh_apps)?.apply { isVisible = refresh }
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        item.run {
            when(this.itemId){
                R.id.action_refresh_apps -> {
                    val fragment = supportFragmentManager.findFragmentByTag("NOTIFYAPP")
                    if (fragment != null && fragment is AppListFragment) {
                        fragment.refreshAppList()
                    }
                }
                android.R.id.home -> {
                    supportFragmentManager.popBackStackImmediate()
                    supportActionBar?.setDisplayHomeAsUpEnabled(false)
                    invalidateOptionsMenu()
                }
                999 -> {
                    if (BuildConfig.DEBUG) {
                        try {
                            val clazz = Class.forName("fr.jnda.android.flashalert.tools.DebugSimulator")
                            val method = clazz.getMethod("show", Class.forName("fr.jnda.android.flashalert.MainActivity"))
                            method.invoke(null, this@MainActivity)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
                else -> {
                }
            }
        }
        return true
    }


    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        fragment?.takeIf {
            it is SettingsPreferenceFragment
        }?.let {
            (it as SettingsPreferenceFragment).onPermissionEvent(requestCode,permissions,grantResults)
        }
    }

    private fun setupActionBar() {
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(false)
            val title = getString(R.string.app_name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                this.title = Html.fromHtml(title, Html.FROM_HTML_MODE_COMPACT)
            } else {
                @Suppress("DEPRECATION")
                this.title = Html.fromHtml(title)
            }
        }
    }

    val notificationListenerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        fragment?.takeIf {
            it is SettingsPreferenceFragment
        }?.let {
            (it as SettingsPreferenceFragment).onPermissionEvent(
                6719,
                arrayOf("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"),
                intArrayOf(PackageManager.PERMISSION_GRANTED)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isActivated = prefs.getBoolean("isActivate", true)
        val isCall = prefs.getBoolean("event_call", false)
        val isSms = prefs.getBoolean("event_sms", false)
        if (binding.mainSwitch.isChecked != isActivated) {
            binding.mainSwitch.isChecked = isActivated
            updateStatusText(isActivated)
        }
        if (binding.switchCalls.isChecked != isCall) {
            binding.switchCalls.isChecked = isCall
        }
        if (binding.switchSms.isChecked != isSms) {
            binding.switchSms.isChecked = isSms
        }
    }

}
