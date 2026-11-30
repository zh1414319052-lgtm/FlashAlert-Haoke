package fr.jnda.android.flashalert.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.content.edit
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.google.android.material.snackbar.Snackbar
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentSettingsModernBinding
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.ConfigExporter
import fr.jnda.android.flashalert.tools.ConfigImporter
import fr.jnda.android.flashalert.tools.DeviceController
import fr.jnda.android.flashalert.tools.FlashStopController
import fr.jnda.android.flashalert.tools.KeywordFilter
import fr.jnda.android.flashalert.tools.NotificationService
import fr.jnda.android.flashalert.tools.PermissionDiagnosticsHelper
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider
import fr.jnda.android.flashalert.tools.ThemeSelector
import fr.jnda.android.flashalert.tools.VipContactManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsPreferenceFragment : androidx.fragment.app.Fragment(), IPermissionCallBack {

    private var _binding: FragmentSettingsModernBinding? = null
    private val binding get() = _binding!!
    private lateinit var permissionHelper: PermissionHelper
    private lateinit var prefs: SharedPreferences
    private lateinit var diagnosticsHelper: PermissionDiagnosticsHelper
    private var isRequestingFromDiagnostics = false

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            prefs.edit { putString("pref_reminder_sound_uri", uri?.toString()) }
            updateReminderSoundSummary(uri?.toString())
        }
    }

    private val vipContactPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickContact()
    ) { contactUri ->
        if (contactUri != null) {
            val resolved = resolvePickedContactLabel(contactUri)
            if (!resolved.isNullOrBlank()) {
                val added = VipContactManager.addVipEntry(requireContext(), resolved)
                updateVipSummary()
                if (_binding != null) {
                    Snackbar.make(
                        binding.root,
                        if (added) getString(R.string.vip_added_toast, resolved) else getString(R.string.vip_duplicate_toast),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private val exportConfigLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val appDao = AppDatabase.getAppDataBase(requireContext()).appSelector()
                    val appEntry = AppEntryRepository(appDao)
                    val jsonStr = ConfigExporter.exportJson(requireContext(), appEntry)

                    requireContext().contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(jsonStr.toByteArray(Charsets.UTF_8))
                    }
                    withContext(Dispatchers.Main) {
                        Snackbar.make(binding.root, R.string.export_config_success, Snackbar.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Snackbar.make(binding.root, R.string.export_config_failed, Snackbar.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private val importConfigLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val jsonStr = requireContext().contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (jsonStr.isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            Snackbar.make(binding.root, R.string.import_config_failed, Snackbar.LENGTH_LONG).show()
                        }
                        return@launch
                    }

                    val appDao = AppDatabase.getAppDataBase(requireContext()).appSelector()
                    val appEntry = AppEntryRepository(appDao)
                    val success = ConfigImporter.importJson(requireContext(), jsonStr, appEntry)

                    withContext(Dispatchers.Main) {
                        if (success) {
                            loadPreferences()
                            ThemeSelector.setTheme(requireContext())
                            FlashAlertWidget.updateAllWidgets(requireContext())
                            FlashAlertControlWidget.updateAllWidgets(requireContext())
                            Snackbar.make(binding.root, R.string.import_config_success, Snackbar.LENGTH_LONG).show()
                        } else {
                            Snackbar.make(binding.root, R.string.import_config_failed, Snackbar.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Snackbar.make(binding.root, R.string.import_config_failed, Snackbar.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        _binding = FragmentSettingsModernBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        permissionHelper = PermissionHelper(requireActivity())
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        diagnosticsHelper = PermissionDiagnosticsHelper(requireActivity(), permissionHelper) { action ->
            isRequestingFromDiagnostics = true
            diagnosticsHelper.dismissDialog()
            action()
        }

        setupToolbar()
        loadPreferences()
        setupListeners()
    }

    private fun setupToolbar() {
        binding.settingsToolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        binding.settingsToolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.updatePadding(top = insets.top)
            binding.settingsScrollView.updatePadding(bottom = insets.bottom)
            windowInsets
        }
    }

    private fun loadPreferences() {
        binding.switchScreenOff.isChecked = prefs.getBoolean("event_screenon", false)
        binding.switchDnd.isChecked = prefs.getBoolean("event_dnd", false)
        binding.switchFlat.isChecked = prefs.getBoolean("event_onlyflat", false)
        binding.switchSilentVibrateOnly.isChecked = prefs.getBoolean(DeviceController.KEY_ONLY_SILENT_OR_VIBRATE, false)
        binding.switchPocketGuard.isChecked = prefs.getBoolean(DeviceController.KEY_POCKET_GUARD, false)
        binding.switchStopFlip.isChecked = prefs.getBoolean(FlashStopController.KEY_STOP_ON_FLIP, true)
        binding.switchStopVolumeKey.isChecked = prefs.getBoolean(FlashStopController.KEY_STOP_ON_VOLUME_KEY, true)
        binding.switchHighPriority.isChecked = prefs.getBoolean("event_notification_high_priority", false)
        updateHighPrioritySummary(binding.switchHighPriority.isChecked)
        updateVipSummary()
        updateKeywordFilterSummary()
        binding.switchAlertNotification.isChecked = prefs.getBoolean("pref_show_alert_notification", true)
        binding.switchDebugLogs.isChecked = prefs.getBoolean("pref_debug_logs", false)

        val isQuietHoursEnabled = prefs.getBoolean("pref_quiet_hours_enabled", false)
        binding.switchQuietHours.isChecked = isQuietHoursEnabled
        val qStartHour = prefs.getInt("pref_quiet_hours_start_hour", 22)
        val qStartMin = prefs.getInt("pref_quiet_hours_start_minute", 0)
        updateQuietHoursStartDisplay(qStartHour, qStartMin)
        val qEndHour = prefs.getInt("pref_quiet_hours_end_hour", 7)
        val qEndMin = prefs.getInt("pref_quiet_hours_end_minute", 0)
        updateQuietHoursEndDisplay(qEndHour, qEndMin)
        updateQuietHoursVisibility(isQuietHoursEnabled)

        val isBatteryGuardEnabled = prefs.getBoolean("pref_battery_guard", false)
        binding.switchBatteryGuard.isChecked = isBatteryGuardEnabled
        binding.textBatteryThresholdValue.text = "${prefs.getInt("pref_battery_threshold", 15)}%"
        binding.rowBatteryThreshold.isEnabled = isBatteryGuardEnabled
        binding.textBatteryThresholdValue.alpha = if (isBatteryGuardEnabled) 1.0f else 0.5f

        binding.switchReminder.isChecked = prefs.getBoolean("pref_reminder_enabled", false)
        binding.textReminderDelayValue.text = getString(R.string.minutes_suffix, prefs.getInt("pref_reminder_delay", 15))
        binding.textReminderIntervalValue.text = getString(R.string.minutes_suffix, prefs.getInt("pref_reminder_interval", 15))

        // Migrate old sound mode preference if exists
        if (prefs.contains("pref_reminder_sound_mode")) {
            val oldMode = prefs.getString("pref_reminder_sound_mode", "flash")
            prefs.edit {
                putBoolean("pref_reminder_flash", oldMode == "flash" || oldMode == "both")
                putBoolean("pref_reminder_sound", oldMode == "sound" || oldMode == "both")
                remove("pref_reminder_sound_mode")
            }
        }

        val isFlashEnabled = prefs.getBoolean("pref_reminder_flash", true)
        val isSoundEnabled = prefs.getBoolean("pref_reminder_sound", false)
        binding.switchReminderFlash.isChecked = isFlashEnabled
        binding.switchReminderSound.isChecked = isSoundEnabled
        updateSoundPickerVisibility(isSoundEnabled)

        val soundUriStr = prefs.getString("pref_reminder_sound_uri", null)
        updateReminderSoundSummary(soundUriStr)
        binding.switchReminderVibrate.isChecked = prefs.getBoolean("pref_reminder_vibrate", false)

        val isContactsOnly = prefs.getBoolean("settings_contacts", false)
        if (isContactsOnly && permissionHelper.contactsHasPermission()) {
            binding.radioContactsOnly.isChecked = true
            binding.radioContactsAll.isChecked = false
        } else {
            binding.radioContactsAll.isChecked = true
            binding.radioContactsOnly.isChecked = false
            if (isContactsOnly) {
                prefs.edit { putBoolean("settings_contacts", false) }
            }
        }

        // Screen Flash Settings
        updateScreenFlashModeSummary()
        updateColorIndicator(binding.indicatorColorCalls, binding.textScreenColorCallsValue, "pref_screen_flash_color_calls", ScreenFlashController.COLOR_CALLS_DEFAULT)
        updateColorIndicator(binding.indicatorColorSms, binding.textScreenColorSmsValue, "pref_screen_flash_color_sms", ScreenFlashController.COLOR_SMS_DEFAULT)
        updateColorIndicator(binding.indicatorColorApps, binding.textScreenColorAppsValue, "pref_screen_flash_color_apps", ScreenFlashController.COLOR_APPS_DEFAULT)
    }

    private fun setupListeners() {
        binding.switchScreenOff.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("event_screenon", isChecked) }
        }

        binding.switchDnd.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("event_dnd", isChecked) }
        }

        binding.switchFlat.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("event_onlyflat", isChecked) }
        }

        binding.switchSilentVibrateOnly.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(DeviceController.KEY_ONLY_SILENT_OR_VIBRATE, isChecked) }
        }

        binding.switchPocketGuard.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(DeviceController.KEY_POCKET_GUARD, isChecked) }
        }

        binding.switchStopFlip.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(FlashStopController.KEY_STOP_ON_FLIP, isChecked) }
        }

        binding.switchStopVolumeKey.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(FlashStopController.KEY_STOP_ON_VOLUME_KEY, isChecked) }
        }

        binding.rowVipContacts.setOnClickListener {
            showVipSettingsDialog()
        }

        binding.cardKeywordFilter.setOnClickListener {
            showKeywordFilterDialog()
        }

        binding.switchHighPriority.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("event_notification_high_priority", isChecked) }
            updateHighPrioritySummary(isChecked)
        }

        binding.switchAlertNotification.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_show_alert_notification", isChecked) }
        }

        binding.switchDebugLogs.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_debug_logs", isChecked) }
        }

        binding.switchQuietHours.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_quiet_hours_enabled", isChecked) }
            updateQuietHoursVisibility(isChecked)
            NotificationService.instance?.runCheckReminders()
        }

        binding.rowQuietHoursStart.setOnClickListener {
            val currentHour = prefs.getInt("pref_quiet_hours_start_hour", 22)
            val currentMin = prefs.getInt("pref_quiet_hours_start_minute", 0)

            val picker = com.google.android.material.timepicker.MaterialTimePicker.Builder()
                .setTimeFormat(com.google.android.material.timepicker.TimeFormat.CLOCK_24H)
                .setHour(currentHour)
                .setMinute(currentMin)
                .setTitleText(getString(R.string.pref_quiet_hours_start_title))
                .build()

            picker.addOnPositiveButtonClickListener {
                prefs.edit {
                    putInt("pref_quiet_hours_start_hour", picker.hour)
                    putInt("pref_quiet_hours_start_minute", picker.minute)
                }
                updateQuietHoursStartDisplay(picker.hour, picker.minute)
                NotificationService.instance?.runCheckReminders()
            }
            picker.show(childFragmentManager, "quiet_hours_start_picker")
        }

        binding.rowQuietHoursEnd.setOnClickListener {
            val currentHour = prefs.getInt("pref_quiet_hours_end_hour", 7)
            val currentMin = prefs.getInt("pref_quiet_hours_end_minute", 0)

            val picker = com.google.android.material.timepicker.MaterialTimePicker.Builder()
                .setTimeFormat(com.google.android.material.timepicker.TimeFormat.CLOCK_24H)
                .setHour(currentHour)
                .setMinute(currentMin)
                .setTitleText(getString(R.string.pref_quiet_hours_end_title))
                .build()

            picker.addOnPositiveButtonClickListener {
                prefs.edit {
                    putInt("pref_quiet_hours_end_hour", picker.hour)
                    putInt("pref_quiet_hours_end_minute", picker.minute)
                }
                updateQuietHoursEndDisplay(picker.hour, picker.minute)
                NotificationService.instance?.runCheckReminders()
            }
            picker.show(childFragmentManager, "quiet_hours_end_picker")
        }

        binding.switchBatteryGuard.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_battery_guard", isChecked) }
            binding.rowBatteryThreshold.isEnabled = isChecked
            binding.textBatteryThresholdValue.alpha = if (isChecked) 1.0f else 0.5f
            if (isChecked) {
                NotificationService.instance?.runCheckReminders()
            }
            Snackbar.make(binding.root, if (isChecked) R.string.snackbar_battery_guard_enabled else R.string.snackbar_battery_guard_disabled, Snackbar.LENGTH_SHORT).show()
        }

        binding.switchReminder.setOnCheckedChangeListener(object : android.widget.CompoundButton.OnCheckedChangeListener {
            override fun onCheckedChanged(buttonView: android.widget.CompoundButton, isChecked: Boolean) {
                if (isChecked) {
                    if (!permissionHelper.canReadNotifications()) {
                        permissionHelper.buildNotificationServiceAlertDialog().show()
                        buttonView.setOnCheckedChangeListener(null)
                        buttonView.isChecked = false
                        buttonView.setOnCheckedChangeListener(this)
                        return
                    }

                    val alarmManager = requireContext().getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    val needPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()

                    val builder = MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.reminder_warning_title)
                        .setMessage(R.string.reminder_warning_message)
                        .setPositiveButton(R.string.ok) { _, _ ->
                            prefs.edit { putBoolean("pref_reminder_enabled", true) }
                            if (needPermission) {
                                try {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${requireContext().packageName}")
                                    }
                                    startActivity(intent)
                                } catch (e: Exception) {
                                    try {
                                        startActivity(Intent(Settings.ACTION_SETTINGS))
                                    } catch (ex: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                        .setNegativeButton(R.string.cancel) { _, _ ->
                            buttonView.setOnCheckedChangeListener(null)
                            buttonView.isChecked = false
                            buttonView.setOnCheckedChangeListener(this)
                        }
                        .setOnCancelListener {
                            buttonView.setOnCheckedChangeListener(null)
                            buttonView.isChecked = false
                            buttonView.setOnCheckedChangeListener(this)
                        }

                    builder.show()
                } else {
                    prefs.edit { putBoolean("pref_reminder_enabled", false) }
                }
            }
        })

        binding.rowBatteryThreshold.setOnClickListener {
            val thresholds = arrayOf("5%", "10%", "15%", "20%", "25%", "30%")
            val values = intArrayOf(5, 10, 15, 20, 25, 30)
            val currentThreshold = prefs.getInt("pref_battery_threshold", 15)
            val selectedIndex = values.indexOf(currentThreshold).coerceAtLeast(0)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pref_battery_threshold_title)
                .setSingleChoiceItems(thresholds, selectedIndex) { dialog, which ->
                    val chosen = values[which]
                    prefs.edit { putInt("pref_battery_threshold", chosen) }
                    binding.textBatteryThresholdValue.text = "$chosen%"
                    NotificationService.instance?.runCheckReminders()
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.rowReminderDelay.setOnClickListener {
            val delays: Array<CharSequence> = arrayOf(
                getString(R.string.minutes_suffix, 1),
                getString(R.string.minutes_suffix, 5),
                getString(R.string.minutes_suffix, 10),
                getString(R.string.minutes_suffix, 15),
                getString(R.string.minutes_suffix, 30)
            )
            val values = intArrayOf(1, 5, 10, 15, 30)
            val currentDelay = prefs.getInt("pref_reminder_delay", 15)
            val selectedIndex = values.indexOf(currentDelay).coerceAtLeast(0)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.first_reminder_delay)
                .setSingleChoiceItems(delays, selectedIndex) { dialog, which ->
                    val chosen = values[which]
                    prefs.edit { putInt("pref_reminder_delay", chosen) }
                    binding.textReminderDelayValue.text = getString(R.string.minutes_suffix, chosen)
                    NotificationService.instance?.runCheckReminders()
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.rowReminderInterval.setOnClickListener {
            val intervals: Array<CharSequence> = arrayOf(
                getString(R.string.minutes_suffix, 1),
                getString(R.string.minutes_suffix, 5),
                getString(R.string.minutes_suffix, 10),
                getString(R.string.minutes_suffix, 15),
                getString(R.string.minutes_suffix, 30)
            )
            val values = intArrayOf(1, 5, 10, 15, 30)
            val currentInterval = prefs.getInt("pref_reminder_interval", 15)
            val selectedIndex = values.indexOf(currentInterval).coerceAtLeast(0)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reminder_interval)
                .setSingleChoiceItems(intervals, selectedIndex) { dialog, which ->
                    val chosen = values[which]
                    prefs.edit { putInt("pref_reminder_interval", chosen) }
                    binding.textReminderIntervalValue.text = getString(R.string.minutes_suffix, chosen)
                    NotificationService.instance?.runCheckReminders()
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.switchReminderFlash.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_reminder_flash", isChecked) }
        }

        binding.switchReminderSound.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_reminder_sound", isChecked) }
            updateSoundPickerVisibility(isChecked)
        }

        binding.rowReminderSoundPicker.setOnClickListener {
            val currentUriStr = prefs.getString("pref_reminder_sound_uri", null)
            val currentUri = if (currentUriStr != null) Uri.parse(currentUriStr) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
            }
            ringtonePickerLauncher.launch(intent)
        }

        binding.switchReminderVibrate.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_reminder_vibrate", isChecked) }
        }

        val selectAllContacts = android.view.View.OnClickListener {
            binding.radioContactsAll.isChecked = true
            binding.radioContactsOnly.isChecked = false
            prefs.edit {
                putBoolean("settings_all", true)
                putBoolean("settings_contacts", false)
            }
        }
        binding.rowContactsAll.setOnClickListener(selectAllContacts)
        binding.radioContactsAll.setOnClickListener(selectAllContacts)

        val selectContactsOnly = android.view.View.OnClickListener {
            if (permissionHelper.contactsHasPermission()) {
                enableContactsOnly()
            } else {
                permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
            }
        }
        binding.rowContactsOnly.setOnClickListener(selectContactsOnly)
        binding.radioContactsOnly.setOnClickListener(selectContactsOnly)

        binding.rowConfigCalls.setOnClickListener {
            openTemplateConfig("call")
        }

        binding.rowConfigSms.setOnClickListener {
            openTemplateConfig("sms")
        }

        binding.rowConfigApps.setOnClickListener {
            openTemplateConfig("apps")
        }

        binding.rowConfigProfiles.setOnClickListener {
            val tx = requireActivity().supportFragmentManager.beginTransaction()
            if (isMotionEnabled()) {
                tx.setCustomAnimations(
                    R.anim.beacon_slide_in_right,
                    R.anim.beacon_slide_out_left,
                    R.anim.beacon_slide_in_left,
                    R.anim.beacon_slide_out_right
                )
            }
            tx.replace(R.id.fragment_container, ProfileListFragment(), "PROFILE_LIST")
                .addToBackStack(null)
                .commit()
        }

        binding.cardTheme.setOnClickListener {
            val alertDialogTheme = AlertDialogThemeSelector()
            alertDialogTheme.addDialogCloseListener(object : OnDialogCloseListener {
                override fun onDialogClose() {
                    val mainActivity = activity as? MainActivity ?: return
                    mainActivity.delegate.localNightMode = ThemeSelector.getTheme(mainActivity)
                }
            })
            alertDialogTheme.show(requireActivity().supportFragmentManager, "tag")
        }

        binding.cardDiagnostics.setOnClickListener {
            diagnosticsHelper.showDialog()
        }

        // Screen Flash Listeners
        binding.rowScreenFlashMode.setOnClickListener {
            showScreenFlashModeDialog()
        }

        binding.rowScreenColorCalls.setOnClickListener {
            showColorPickerDialog(
                getString(R.string.screen_flash_color_calls_title),
                "pref_screen_flash_color_calls",
                ScreenFlashController.COLOR_CALLS_DEFAULT,
                binding.indicatorColorCalls,
                binding.textScreenColorCallsValue
            )
        }

        binding.rowScreenColorSms.setOnClickListener {
            showColorPickerDialog(
                getString(R.string.screen_flash_color_sms_title),
                "pref_screen_flash_color_sms",
                ScreenFlashController.COLOR_SMS_DEFAULT,
                binding.indicatorColorSms,
                binding.textScreenColorSmsValue
            )
        }

        binding.rowScreenColorApps.setOnClickListener {
            showColorPickerDialog(
                getString(R.string.screen_flash_color_apps_title),
                "pref_screen_flash_color_apps",
                ScreenFlashController.COLOR_APPS_DEFAULT,
                binding.indicatorColorApps,
                binding.textScreenColorAppsValue
            )
        }

        // Backup & Restore Listeners
        binding.rowExportConfig.setOnClickListener {
            val defaultName = "flashalert_config_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.json"
            exportConfigLauncher.launch(defaultName)
        }

        binding.rowImportConfig.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.import_config_confirm_title)
                .setMessage(R.string.import_config_confirm_desc)
                .setPositiveButton(R.string.ok) { _, _ ->
                    importConfigLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun showScreenFlashModeDialog() {
        val modes: Array<CharSequence> = arrayOf(
            getString(R.string.screen_flash_mode_camera_only),
            getString(R.string.screen_flash_mode_screen_only),
            getString(R.string.screen_flash_mode_both),
            getString(R.string.screen_flash_mode_auto_flip)
        )
        val modeValues = arrayOf(
            ScreenFlashController.MODE_CAMERA_ONLY,
            ScreenFlashController.MODE_SCREEN_ONLY,
            ScreenFlashController.MODE_BOTH,
            ScreenFlashController.MODE_AUTO_FLIP
        )
        val currentMode = prefs.getString("pref_screen_flash_mode", ScreenFlashController.MODE_CAMERA_ONLY)
        val selectedIndex = modeValues.indexOf(currentMode).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.screen_flash_mode_title)
            .setSingleChoiceItems(modes, selectedIndex) { dialog, which ->
                val chosenMode = modeValues[which]
                prefs.edit { putString("pref_screen_flash_mode", chosenMode) }
                updateScreenFlashModeSummary()
                dialog.dismiss()

                if ((chosenMode == ScreenFlashController.MODE_SCREEN_ONLY ||
                        chosenMode == ScreenFlashController.MODE_BOTH ||
                        chosenMode == ScreenFlashController.MODE_AUTO_FLIP) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    !Settings.canDrawOverlays(requireContext())
                ) {
                    try {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${requireContext().packageName}")
                        )
                        startActivity(intent)
                    } catch (e: Exception) {
                        // Ignore
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateScreenFlashModeSummary() {
        val mode = prefs.getString("pref_screen_flash_mode", ScreenFlashController.MODE_CAMERA_ONLY)
        binding.textScreenFlashModeSummary.text = when (mode) {
            ScreenFlashController.MODE_SCREEN_ONLY -> getString(R.string.screen_flash_mode_screen_only)
            ScreenFlashController.MODE_BOTH -> getString(R.string.screen_flash_mode_both)
            ScreenFlashController.MODE_AUTO_FLIP -> getString(R.string.screen_flash_mode_auto_flip)
            else -> getString(R.string.screen_flash_mode_camera_only)
        }
    }

    private fun showColorPickerDialog(
        title: String,
        prefKey: String,
        defaultHex: String,
        indicatorView: android.view.View,
        textView: android.widget.TextView
    ) {
        val colorNames: Array<CharSequence> = arrayOf(
            getString(R.string.screen_flash_color_white),
            getString(R.string.screen_flash_color_yellow),
            getString(R.string.screen_flash_color_red),
            getString(R.string.screen_flash_color_green),
            getString(R.string.screen_flash_color_blue),
            getString(R.string.screen_flash_color_cyan),
            getString(R.string.screen_flash_color_magenta)
        )
        val colorHexes = arrayOf(
            "#FFFFFF",
            "#FFD600",
            "#FF1744",
            "#4CAF50",
            "#2979FF",
            "#00E5FF",
            "#E040FB"
        )
        val currentHex = prefs.getString(prefKey, defaultHex) ?: defaultHex
        val selectedIndex = colorHexes.indexOf(currentHex).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(colorNames, selectedIndex) { dialog, which ->
                val chosenHex = colorHexes[which]
                prefs.edit { putString(prefKey, chosenHex) }
                updateColorIndicator(indicatorView, textView, prefKey, defaultHex)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateColorIndicator(
        indicatorView: android.view.View,
        textView: android.widget.TextView,
        prefKey: String,
        defaultHex: String
    ) {
        val hex = prefs.getString(prefKey, defaultHex) ?: defaultHex
        val colorInt = try {
            Color.parseColor(hex)
        } catch (e: Exception) {
            Color.WHITE
        }

        val shape = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(colorInt)
            setStroke(dpToPx(1), Color.GRAY)
        }
        indicatorView.background = shape

        textView.text = when (hex.uppercase()) {
            "#FFFFFF" -> getString(R.string.screen_flash_color_white)
            "#FFD600" -> getString(R.string.screen_flash_color_yellow)
            "#FF1744" -> getString(R.string.screen_flash_color_red)
            "#4CAF50" -> getString(R.string.screen_flash_color_green)
            "#2979FF" -> getString(R.string.screen_flash_color_blue)
            "#00E5FF" -> getString(R.string.screen_flash_color_cyan)
            "#E040FB" -> getString(R.string.screen_flash_color_magenta)
            else -> hex
        }
    }

    private fun enableContactsOnly() {
        binding.radioContactsOnly.isChecked = true
        binding.radioContactsAll.isChecked = false
        prefs.edit {
            putBoolean("settings_contacts", true)
            putBoolean("settings_all", false)
        }
    }

    private fun updateHighPrioritySummary(enabled: Boolean) {
        binding.textHighPrioritySummary.text = getString(
            if (enabled) R.string.event_notification_high_priority_summary_enable
            else R.string.event_notification_high_priority_summary_disable
        )
    }

    private fun isMotionEnabled(): Boolean {
        val ctx = context ?: return false
        return try {
            android.provider.Settings.Global.getFloat(
                ctx.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    private fun openTemplateConfig(type: String) {
        val tx = requireActivity().supportFragmentManager.beginTransaction()
        if (isMotionEnabled()) {
            tx.setCustomAnimations(
                R.anim.beacon_slide_in_right,
                R.anim.beacon_slide_out_left,
                R.anim.beacon_slide_in_left,
                R.anim.beacon_slide_out_right
            )
        }
        tx.replace(R.id.fragment_container, TemplateConfigFragment.newInstance(type), "TEMPLATE_CONFIG")
            .addToBackStack(null)
            .commit()
    }

    override fun onPermissionEvent(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        for (i in permissions.indices) {
            if (permissions[i] == Manifest.permission.READ_CONTACTS) {
                if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                    enableContactsOnly()
                } else {
                    binding.radioContactsAll.isChecked = true
                    binding.radioContactsOnly.isChecked = false
                    prefs.edit { putBoolean("settings_contacts", false) }
                }
            }
        }
        if (isRequestingFromDiagnostics) {
            isRequestingFromDiagnostics = false
            diagnosticsHelper.showDialog()
        } else if (diagnosticsHelper.isShowing) {
            diagnosticsHelper.refreshDiagnostics()
        }
    }

    private fun updateSoundPickerVisibility(enabled: Boolean) {
        val visibility = if (enabled) android.view.View.VISIBLE else android.view.View.GONE
        binding.rowReminderSoundPicker.visibility = visibility
        binding.dividerReminderSoundPicker.visibility = visibility
    }

    private fun updateReminderSoundSummary(uriStr: String?) {
        if (uriStr == null) {
            binding.textReminderSoundValue.text = getString(R.string.reminder_sound_silent)
            return
        }
        val uri = Uri.parse(uriStr)
        try {
            val ringtone = RingtoneManager.getRingtone(requireContext(), uri)
            binding.textReminderSoundValue.text = ringtone.getTitle(requireContext())
        } catch (e: Exception) {
            binding.textReminderSoundValue.text = getString(R.string.reminder_sound_default)
        }
    }

    override fun onResume() {
        super.onResume()
        if (isRequestingFromDiagnostics) {
            isRequestingFromDiagnostics = false
            diagnosticsHelper.showDialog()
        } else if (diagnosticsHelper.isShowing) {
            diagnosticsHelper.refreshDiagnostics()
        }
    }

    private fun updateQuietHoursStartDisplay(hour: Int, minute: Int) {
        binding.textQuietHoursStartValue.text = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    private fun updateQuietHoursEndDisplay(hour: Int, minute: Int) {
        binding.textQuietHoursEndValue.text = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    private fun updateQuietHoursVisibility(enabled: Boolean) {
        val visibility = if (enabled) android.view.View.VISIBLE else android.view.View.GONE
        binding.dividerQuietHoursStart.visibility = visibility
        binding.rowQuietHoursStart.visibility = visibility
        binding.dividerQuietHoursEnd.visibility = visibility
        binding.rowQuietHoursEnd.visibility = visibility
    }

    private fun updateVipSummary() {
        val enabled = VipContactManager.isEnabled(prefs)
        val count = VipContactManager.getVipEntries(prefs).size
        binding.textVipSummary.text = if (!enabled) {
            getString(R.string.vip_summary_disabled)
        } else {
            getString(R.string.vip_summary_enabled, count)
        }
    }

    private fun updateKeywordFilterSummary() {
        val enabled = prefs.getBoolean(KeywordFilter.KEY_ENABLED, false)
        if (!enabled) {
            binding.textKeywordFilterSummary.text = getString(R.string.keyword_filter_summary_disabled)
            return
        }
        val wlCount = KeywordFilter.parseKeywords(prefs.getString(KeywordFilter.KEY_WHITELIST, "")).size
        val blCount = KeywordFilter.parseKeywords(prefs.getString(KeywordFilter.KEY_BLACKLIST, "")).size
        binding.textKeywordFilterSummary.text = getString(R.string.keyword_filter_summary_enabled, wlCount, blCount)
    }

    private fun showKeywordFilterDialog() {
        val ctx = requireContext()
        val scroll = androidx.core.widget.NestedScrollView(ctx)
        val container = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dpToPx(20), dpToPx(12), dpToPx(20), dpToPx(8))
        }
        scroll.addView(container)

        val enableSwitch = com.google.android.material.materialswitch.MaterialSwitch(ctx).apply {
            text = getString(R.string.keyword_filter_enable_label)
            isChecked = prefs.getBoolean(KeywordFilter.KEY_ENABLED, false)
        }
        container.addView(enableSwitch)

        val whitelistTitle = android.widget.TextView(ctx).apply {
            text = getString(R.string.keyword_whitelist_label)
            setPadding(0, dpToPx(12), 0, dpToPx(4))
        }
        container.addView(whitelistTitle)

        val whitelistEdit = android.widget.EditText(ctx).apply {
            hint = getString(R.string.keyword_whitelist_hint)
            setText(prefs.getString(KeywordFilter.KEY_WHITELIST, ""))
            minLines = 2
        }
        container.addView(whitelistEdit)

        val blacklistTitle = android.widget.TextView(ctx).apply {
            text = getString(R.string.keyword_blacklist_label)
            setPadding(0, dpToPx(12), 0, dpToPx(4))
        }
        container.addView(blacklistTitle)

        val blacklistEdit = android.widget.EditText(ctx).apply {
            hint = getString(R.string.keyword_blacklist_hint)
            setText(prefs.getString(KeywordFilter.KEY_BLACKLIST, ""))
            minLines = 2
        }
        container.addView(blacklistEdit)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.keyword_filter_title)
            .setView(scroll)
            .setPositiveButton(R.string.btn_save_config) { _, _ ->
                prefs.edit {
                    putBoolean(KeywordFilter.KEY_ENABLED, enableSwitch.isChecked)
                    putString(KeywordFilter.KEY_WHITELIST, whitelistEdit.text?.toString().orEmpty().trim())
                    putString(KeywordFilter.KEY_BLACKLIST, blacklistEdit.text?.toString().orEmpty().trim())
                }
                updateKeywordFilterSummary()
                Snackbar.make(binding.root, R.string.config_saved, Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showVipSettingsDialog() {
        val ctx = requireContext()
        val scroll = androidx.core.widget.NestedScrollView(ctx)
        val container = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dpToPx(20), dpToPx(12), dpToPx(20), dpToPx(8))
        }
        scroll.addView(container)

        val switchEnable = com.google.android.material.materialswitch.MaterialSwitch(ctx).apply {
            text = getString(R.string.vip_enable_label)
            isChecked = VipContactManager.isEnabled(prefs)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit { putBoolean(VipContactManager.KEY_ENABLED, isChecked) }
                updateVipSummary()
            }
        }
        container.addView(switchEnable)

        val switchBypass = com.google.android.material.materialswitch.MaterialSwitch(ctx).apply {
            text = getString(R.string.vip_bypass_quiet_label)
            isChecked = VipContactManager.isBypassQuietEnabled(prefs)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit { putBoolean(VipContactManager.KEY_BYPASS_QUIET, isChecked) }
            }
        }
        container.addView(switchBypass)

        val btnRow = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(0, dpToPx(10), 0, dpToPx(6))
        }
        val btnProfile = com.google.android.material.button.MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.vip_profile_btn, formatProfileName(VipContactManager.getVipProfile(prefs)))
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dpToPx(8), dpToPx(6), dpToPx(8), dpToPx(6))
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(6)
            }
            setOnClickListener {
                showVipProfilePicker { chosen ->
                    text = getString(R.string.vip_profile_btn, formatProfileName(chosen))
                }
            }
        }
        val btnColor = com.google.android.material.button.MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.vip_color_btn, colorHexToName(VipContactManager.getVipColorHex(prefs)))
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dpToPx(8), dpToPx(6), dpToPx(8), dpToPx(6))
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(6)
            }
            setOnClickListener {
                showVipColorPicker { chosenHex ->
                    text = getString(R.string.vip_color_btn, colorHexToName(chosenHex))
                }
            }
        }
        btnRow.addView(btnProfile)
        btnRow.addView(btnColor)
        container.addView(btnRow)

        val listTitle = android.widget.TextView(ctx).apply {
            text = getString(R.string.vip_list_title)
            setPadding(0, dpToPx(10), 0, dpToPx(4))
        }
        container.addView(listTitle)

        val listContainer = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        container.addView(listContainer)

        fun rebuildVipList() {
            listContainer.removeAllViews()
            val entries = VipContactManager.getVipEntries(prefs)
            if (entries.isEmpty()) {
                val empty = android.widget.TextView(ctx).apply {
                    text = getString(R.string.vip_list_empty)
                    alpha = 0.7f
                    setPadding(0, dpToPx(4), 0, dpToPx(8))
                }
                listContainer.addView(empty)
            } else {
                for (entry in entries) {
                    val row = android.widget.LinearLayout(ctx).apply {
                        orientation = android.widget.LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                        setPadding(0, dpToPx(4), 0, dpToPx(4))
                    }
                    val label = android.widget.TextView(ctx).apply {
                        text = entry
                        layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val removeBtn = com.google.android.material.button.MaterialButton(ctx, null, android.R.attr.borderlessButtonStyle).apply {
                        text = getString(R.string.btn_delete)
                        setOnClickListener {
                            VipContactManager.removeVipEntry(ctx, entry)
                            updateVipSummary()
                            rebuildVipList()
                        }
                    }
                    row.addView(label)
                    row.addView(removeBtn)
                    listContainer.addView(row)
                }
            }
        }
        rebuildVipList()

        val addInputRow = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(8), 0, 0)
        }
        val inputEdit = android.widget.EditText(ctx).apply {
            hint = getString(R.string.vip_input_hint)
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val addBtn = com.google.android.material.button.MaterialButton(ctx).apply {
            text = getString(R.string.btn_add)
            setOnClickListener {
                val value = inputEdit.text?.toString().orEmpty().trim()
                if (value.isNotEmpty()) {
                    val added = VipContactManager.addVipEntry(ctx, value)
                    if (added) {
                        inputEdit.setText("")
                        if (!VipContactManager.isEnabled(prefs)) {
                            prefs.edit { putBoolean(VipContactManager.KEY_ENABLED, true) }
                            switchEnable.isChecked = true
                        }
                        updateVipSummary()
                        rebuildVipList()
                    } else {
                        Snackbar.make(binding.root, R.string.vip_duplicate_toast, Snackbar.LENGTH_SHORT).show()
                    }
                }
            }
        }
        addInputRow.addView(inputEdit)
        addInputRow.addView(addBtn)
        container.addView(addInputRow)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.vip_title)
            .setView(scroll)
            .setNeutralButton(R.string.vip_pick_from_contacts) { _, _ ->
                if (permissionHelper.contactsHasPermission()) {
                    try {
                        vipContactPickerLauncher.launch(null)
                    } catch (_: Exception) {}
                } else {
                    permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
                }
            }
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun showVipProfilePicker(onPicked: (String) -> Unit) {
        val customProfiles = TemplateProvider.getCustomProfiles(requireContext()).toList()
        val ids = mutableListOf("call", "sms", "apps").apply { addAll(customProfiles) }
        val labels = ids.map { formatProfileName(it) }.toTypedArray()
        val current = VipContactManager.getVipProfile(prefs)
        val selectedIdx = ids.indexOf(current).coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.vip_choose_profile_title)
            .setSingleChoiceItems(labels, selectedIdx) { dialog, which ->
                val chosen = ids[which]
                prefs.edit { putString(VipContactManager.KEY_PROFILE, chosen) }
                onPicked(chosen)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showVipColorPicker(onPicked: (String) -> Unit) {
        val colorNames: Array<CharSequence> = arrayOf(
            getString(R.string.screen_flash_color_white),
            getString(R.string.screen_flash_color_yellow),
            getString(R.string.screen_flash_color_red),
            getString(R.string.screen_flash_color_green),
            getString(R.string.screen_flash_color_blue),
            getString(R.string.screen_flash_color_cyan),
            getString(R.string.screen_flash_color_magenta)
        )
        val colorHexes = ScreenFlashController.PRESET_COLOR_HEXES
        val current = VipContactManager.getVipColorHex(prefs)
        val selectedIdx = colorHexes.indexOfFirst { it.equals(current, ignoreCase = true) }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.vip_choose_color_title)
            .setSingleChoiceItems(colorNames, selectedIdx) { dialog, which ->
                val chosenHex = colorHexes[which]
                prefs.edit { putString(VipContactManager.KEY_COLOR, chosenHex) }
                onPicked(chosenHex)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun formatProfileName(profileId: String): String {
        return when (profileId) {
            "call" -> getString(R.string.event_call)
            "sms" -> getString(R.string.event_sms)
            "apps" -> getString(R.string.default_apps_profile)
            else -> profileId
        }
    }

    private fun colorHexToName(hex: String): String {
        return when (hex.uppercase()) {
            "#FFFFFF" -> getString(R.string.screen_flash_color_white)
            "#FFD600" -> getString(R.string.screen_flash_color_yellow)
            "#FF1744" -> getString(R.string.screen_flash_color_red)
            "#4CAF50" -> getString(R.string.screen_flash_color_green)
            "#2979FF" -> getString(R.string.screen_flash_color_blue)
            "#00E5FF" -> getString(R.string.screen_flash_color_cyan)
            "#E040FB" -> getString(R.string.screen_flash_color_magenta)
            else -> hex
        }
    }

    private fun resolvePickedContactLabel(contactUri: Uri): String? {
        return try {
            val resolver = requireContext().contentResolver
            var contactId: String? = null
            var displayName: String? = null
            resolver.query(
                contactUri,
                arrayOf(
                    android.provider.ContactsContract.Contacts._ID,
                    android.provider.ContactsContract.Contacts.DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    contactId = cursor.getString(0)
                    displayName = cursor.getString(1)
                }
            }
            var phone: String? = null
            if (!contactId.isNullOrBlank()) {
                resolver.query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { pCursor ->
                    if (pCursor.moveToFirst()) {
                        phone = pCursor.getString(0)?.trim()
                    }
                }
            }
            when {
                !displayName.isNullOrBlank() && !phone.isNullOrBlank() -> "$displayName ($phone)"
                !displayName.isNullOrBlank() -> displayName
                !phone.isNullOrBlank() -> phone
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun dpToPx(dp: Int): Int {
        val density = resources.displayMetrics.density
        return (dp * density).toInt()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        diagnosticsHelper.cleanUp()
        _binding = null
    }
}