package fr.jnda.android.flashalert

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.databinding.ActivityMainBinding
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.AlertHistoryStore
import fr.jnda.android.flashalert.tools.AppLocaleManager
import fr.jnda.android.flashalert.tools.FlashStopController
import fr.jnda.android.flashalert.tools.PauseManager
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.ui.AppListFragment
import fr.jnda.android.flashalert.ui.HistoryFragment
import fr.jnda.android.flashalert.ui.Informations
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment
import fr.jnda.android.flashalert.ui.TorchFragment


class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var permissionHelper: PermissionHelper
    private var suppressCallSwitchChange = false
    private var suppressSmsSwitchChange = false
    private var pendingCallToggle = false
    private var pendingSmsToggle = false
    private var pendingOpenAppList = false

    companion object {
        private const val REQ_CODE_CALL_TOGGLE = 201
        private const val REQ_CODE_SMS_TOGGLE = 202
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        setupActionBar()
        permissionHelper = PermissionHelper(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBar.updatePadding(top = insets.top)
            binding.dashboardScrollView.updatePadding(bottom = insets.bottom)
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
            syncContainerVisibility()
            if (supportFragmentManager.backStackEntryCount == 0) {
                refreshPauseAndQuickCards()
            }
            fr.jnda.android.flashalert.updates.HaokeUpdateController.getInstance().onRouteChanged(this)
        }
        syncContainerVisibility()
        refreshPauseAndQuickCards()
    }

    private fun syncContainerVisibility() {
        val isFragmentVisible = supportFragmentManager.backStackEntryCount > 0
        binding.appBar.isVisible = !isFragmentVisible
        binding.dashboardContent.isVisible = !isFragmentVisible
        binding.fragmentContainer.isVisible = isFragmentVisible
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
        invalidateOptionsMenu()
    }

    private fun initDashboard() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)

        binding.mainSwitch.isChecked = prefs.getBoolean("isActivate", true)
        binding.switchCalls.isChecked = prefs.getBoolean("event_call", false)
        binding.switchSms.isChecked = prefs.getBoolean("event_sms", false)

        updateStatusText(binding.mainSwitch.isChecked)
        refreshEventCardStyles()

        binding.mainSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                PauseManager.resumeNow(this)
            }
            prefs.edit().putBoolean("isActivate", isChecked).apply()
            updateStatusText(isChecked)
            refreshPauseAndQuickCards()
            pulseHeroFeedback()
            fr.jnda.android.flashalert.ui.FlashAlertWidget.updateAllWidgets(this)
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.btnPauseAction.setOnClickListener {
            if (PauseManager.isPaused(this)) {
                PauseManager.resumeNow(this)
                refreshPauseAndQuickCards()
                pulseHeroFeedback()
                fr.jnda.android.flashalert.ui.FlashAlertWidget.updateAllWidgets(this)
                fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
                com.google.android.material.snackbar.Snackbar.make(
                    binding.root,
                    R.string.pause_resumed_toast,
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                ).show()
            } else {
                showPauseOptionsDialog()
            }
        }

        binding.cardTorch.setOnClickListener {
            showFragment(TorchFragment(), "TORCH")
        }

        binding.cardHistory.setOnClickListener {
            showFragment(HistoryFragment(), "HISTORY")
        }

        binding.cardCalls.setOnClickListener {
            binding.switchCalls.toggle()
        }

        binding.cardSms.setOnClickListener {
            binding.switchSms.toggle()
        }

        binding.switchCalls.setOnCheckedChangeListener { _, isChecked ->
            if (suppressCallSwitchChange) return@setOnCheckedChangeListener
            if (isChecked && !permissionHelper.callHasPermission()) {
                pendingCallToggle = true
                val perms = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.O) {
                    arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
                } else {
                    arrayOf(Manifest.permission.READ_PHONE_STATE)
                }
                androidx.core.app.ActivityCompat.requestPermissions(this, perms, REQ_CODE_CALL_TOGGLE)
                return@setOnCheckedChangeListener
            }
            prefs.edit().putBoolean("event_call", isChecked).apply()
            refreshEventCardStyles()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.switchSms.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSmsSwitchChange) return@setOnCheckedChangeListener
            if (isChecked && !permissionHelper.smsHasPermission()) {
                pendingSmsToggle = true
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS),
                    REQ_CODE_SMS_TOGGLE
                )
                return@setOnCheckedChangeListener
            }
            prefs.edit().putBoolean("event_sms", isChecked).apply()
            refreshEventCardStyles()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
        }

        binding.cardApps.setOnClickListener {
            if (permissionHelper.canReadNotifications()) {
                showFragment(AppListFragment(), "NOTIFYAPP")
            } else {
                pendingOpenAppList = true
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

    private fun isMotionEnabled(): Boolean {
        return try {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        } catch (_: Exception) {
            true
        }
    }

    private fun pulseHeroFeedback() {
        if (!isMotionEnabled()) return
        binding.cardMasterHero.animate().cancel()
        binding.cardMasterHero.scaleX = 0.985f
        binding.cardMasterHero.scaleY = 0.985f
        binding.cardMasterHero.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .start()
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    private fun updateStatusText(isActive: Boolean) {
        val paused = PauseManager.isPaused(this)
        binding.statusText.text = when {
            !isActive -> getString(R.string.tile_disabled)
            paused -> getString(R.string.pause_status_active, PauseManager.formatRemainingLabel(this))
            else -> getString(R.string.tile_enabled)
        }
    }

    private fun refreshEventCardStyles() {
        val callsOn = binding.switchCalls.isChecked
        val smsOn = binding.switchSms.isChecked
        val amberStroke = ContextCompat.getColor(this, R.color.beacon_amber)
        val subtleStroke = ContextCompat.getColor(this, R.color.beacon_border_subtle)
        val amberInk = ContextCompat.getColor(this, R.color.beacon_amber_ink)
        val neutralIcon = ContextCompat.getColor(this, R.color.beacon_text_secondary)

        binding.cardCalls.strokeColor = if (callsOn) amberStroke else subtleStroke
        binding.cardCalls.strokeWidth = dp(if (callsOn) 1.5f else 1f)
        binding.badgeCallsIcon.setBackgroundResource(
            if (callsOn) R.drawable.bg_icon_badge_amber else R.drawable.bg_icon_badge_neutral
        )
        ImageViewCompat.setImageTintList(
            binding.imgCallsIcon,
            ColorStateList.valueOf(if (callsOn) amberInk else neutralIcon)
        )
        binding.txtMetaCalls.setText(if (callsOn) R.string.card_call_meta_on else R.string.card_call_meta_off)

        binding.cardSms.strokeColor = if (smsOn) amberStroke else subtleStroke
        binding.cardSms.strokeWidth = dp(if (smsOn) 1.5f else 1f)
        binding.badgeSmsIcon.setBackgroundResource(
            if (smsOn) R.drawable.bg_icon_badge_amber else R.drawable.bg_icon_badge_neutral
        )
        ImageViewCompat.setImageTintList(
            binding.imgSmsIcon,
            ColorStateList.valueOf(if (smsOn) amberInk else neutralIcon)
        )
        binding.txtMetaSms.setText(if (smsOn) R.string.card_sms_meta_on else R.string.card_sms_meta_off)
    }

    private fun refreshPauseAndQuickCards() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isActive = prefs.getBoolean("isActivate", true)
        val paused = PauseManager.isPaused(this)
        updateStatusText(isActive)
        refreshEventCardStyles()

        val amber = ContextCompat.getColor(this, R.color.beacon_amber)
        val amberBright = ContextCompat.getColor(this, R.color.beacon_amber_bright)
        val tealBright = ContextCompat.getColor(this, R.color.beacon_teal_bright)
        val mutedHero = ContextCompat.getColor(this, R.color.beacon_hero_text_secondary)
        val heroDot = binding.viewBeaconDot.background as? GradientDrawable

        when {
            !isActive -> {
                binding.cardMasterHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.beacon_hero_off_bg))
                binding.cardMasterHero.strokeColor = Color.parseColor("#475569")
                binding.cardMasterHero.strokeWidth = dp(1f)
                heroDot?.setColor(Color.parseColor("#64748B"))
                binding.textBeaconKicker.setText(R.string.beacon_kicker_off)
                binding.textBeaconKicker.setTextColor(mutedHero)
                binding.containerEventCards.alpha = 0.65f
            }
            paused -> {
                binding.cardMasterHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.beacon_hero_paused_bg))
                binding.cardMasterHero.strokeColor = tealBright
                binding.cardMasterHero.strokeWidth = dp(1.5f)
                heroDot?.setColor(tealBright)
                binding.textBeaconKicker.setText(R.string.beacon_kicker_paused)
                binding.textBeaconKicker.setTextColor(tealBright)
                binding.containerEventCards.alpha = 0.72f
            }
            else -> {
                binding.cardMasterHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.beacon_hero_bg))
                binding.cardMasterHero.strokeColor = amber
                binding.cardMasterHero.strokeWidth = dp(1.5f)
                heroDot?.setColor(amberBright)
                binding.textBeaconKicker.setText(R.string.beacon_kicker_active)
                binding.textBeaconKicker.setTextColor(amberBright)
                binding.containerEventCards.alpha = 1.0f
            }
        }

        if (paused) {
            binding.textPauseStatus.text = getString(R.string.pause_status_active, PauseManager.formatRemainingLabel(this))
            binding.textPauseStatus.setTextColor(amberBright)
            binding.btnPauseAction.text = getString(R.string.pause_resume_btn)
            binding.btnPauseAction.backgroundTintList = ColorStateList.valueOf(amber)
            binding.btnPauseAction.setTextColor(Color.parseColor("#111827"))
            binding.btnPauseAction.strokeWidth = 0
        } else {
            binding.textPauseStatus.text = getString(R.string.pause_idle_hint)
            binding.textPauseStatus.setTextColor(mutedHero)
            binding.btnPauseAction.text = getString(R.string.pause_action_btn)
            binding.btnPauseAction.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.beacon_hero_chip_bg)
            )
            binding.btnPauseAction.setTextColor(amberBright)
            binding.btnPauseAction.strokeColor = ColorStateList.valueOf(amber)
            binding.btnPauseAction.strokeWidth = dp(1f)
        }

        binding.textTorchCardSummary.text = when {
            CameraAccess.isSosRunning() -> getString(R.string.torch_status_sos)
            CameraAccess.isManualTorchOn() -> getString(R.string.torch_status_on)
            else -> getString(R.string.torch_card_summary)
        }
        val historyCount = AlertHistoryStore.getEntries(this).size
        binding.textHistoryCardSummary.text = if (historyCount > 0) {
            getString(R.string.history_card_count, historyCount)
        } else {
            getString(R.string.history_card_summary)
        }
    }

    private fun showPauseOptionsDialog() {
        val options = arrayOf(
            getString(R.string.pause_option_30m),
            getString(R.string.pause_option_1h),
            getString(R.string.pause_option_2h),
            getString(R.string.pause_option_morning)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pause_dialog_title)
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> PauseManager.pauseForMinutes(this, 30)
                    1 -> PauseManager.pauseForMinutes(this, 60)
                    2 -> PauseManager.pauseForMinutes(this, 120)
                    3 -> PauseManager.pauseUntilNextMorning(this)
                }
                refreshPauseAndQuickCards()
                pulseHeroFeedback()
                fr.jnda.android.flashalert.ui.FlashAlertWidget.updateAllWidgets(this)
                fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
                com.google.android.material.snackbar.Snackbar.make(
                    binding.root,
                    getString(R.string.pause_activated_toast, PauseManager.formatRemainingLabel(this)),
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                ).show()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (FlashStopController.handleForegroundVolumeKey(this)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun showFragment(fragment: androidx.fragment.app.Fragment, tag: String) {
        val tx = supportFragmentManager.beginTransaction()
        if (isMotionEnabled()) {
            tx.setCustomAnimations(
                R.anim.beacon_slide_in_right,
                R.anim.beacon_slide_out_left,
                R.anim.beacon_slide_in_left,
                R.anim.beacon_slide_out_right
            )
        }
        tx.replace(R.id.fragment_container, fragment, tag)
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
            when (this.itemId) {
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
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (requestCode == REQ_CODE_CALL_TOGGLE && pendingCallToggle) {
            pendingCallToggle = false
            val granted = permissionHelper.callHasPermission()
            prefs.edit().putBoolean("event_call", granted).apply()
            if (binding.switchCalls.isChecked != granted) {
                suppressCallSwitchChange = true
                binding.switchCalls.isChecked = granted
                suppressCallSwitchChange = false
            }
            refreshEventCardStyles()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
            if (!granted) {
                com.google.android.material.snackbar.Snackbar.make(
                    binding.root,
                    R.string.permission_required_toggle_cancelled,
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                ).show()
            }
            return
        }
        if (requestCode == REQ_CODE_SMS_TOGGLE && pendingSmsToggle) {
            pendingSmsToggle = false
            val granted = permissionHelper.smsHasPermission()
            prefs.edit().putBoolean("event_sms", granted).apply()
            if (binding.switchSms.isChecked != granted) {
                suppressSmsSwitchChange = true
                binding.switchSms.isChecked = granted
                suppressSmsSwitchChange = false
            }
            refreshEventCardStyles()
            fr.jnda.android.flashalert.ui.FlashAlertControlWidget.updateAllWidgets(this)
            if (!granted) {
                com.google.android.material.snackbar.Snackbar.make(
                    binding.root,
                    R.string.permission_required_toggle_cancelled,
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                ).show()
            }
            return
        }
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        fragment?.takeIf {
            it is SettingsPreferenceFragment
        }?.let {
            (it as SettingsPreferenceFragment).onPermissionEvent(requestCode, permissions, grantResults)
        }
    }

    private fun setupActionBar() {
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(false)
            setDisplayShowTitleEnabled(false)
        }
    }

    val notificationListenerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (fragment is SettingsPreferenceFragment) {
            fragment.onPermissionEvent(
                6719,
                arrayOf("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"),
                intArrayOf(PackageManager.PERMISSION_GRANTED)
            )
        } else if (pendingOpenAppList) {
            pendingOpenAppList = false
            if (permissionHelper.canReadNotifications()) {
                showFragment(AppListFragment(), "NOTIFYAPP")
            }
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
            suppressCallSwitchChange = true
            binding.switchCalls.isChecked = isCall
            suppressCallSwitchChange = false
        }
        if (binding.switchSms.isChecked != isSms) {
            suppressSmsSwitchChange = true
            binding.switchSms.isChecked = isSms
            suppressSmsSwitchChange = false
        }
        refreshPauseAndQuickCards()
        fr.jnda.android.flashalert.updates.HaokeUpdateController.getInstance().checkOnForeground(this)
    }

    override fun onPause() {
        fr.jnda.android.flashalert.updates.HaokeUpdateController.getInstance().onHostPaused(this)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        fr.jnda.android.flashalert.updates.HaokeUpdateController.getInstance().onHostWindowFocusChanged(this, hasFocus)
    }

}
