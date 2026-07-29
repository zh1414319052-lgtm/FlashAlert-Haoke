package fr.jnda.android.flashalert.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.edit
import androidx.core.view.updatePadding
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.impl.IPermissionCallBack
import fr.jnda.android.flashalert.tools.PermissionHelper
import fr.jnda.android.flashalert.tools.ThemeSelector
import fr.jnda.android.flashalert.tools.NotificationService
import android.widget.ImageView
import android.widget.TextView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar


/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class SettingsPreferenceFragment : androidx.fragment.app.Fragment(), IPermissionCallBack {

    private var _binding: fr.jnda.android.flashalert.databinding.FragmentSettingsModernBinding? = null
    private val binding get() = _binding!!
    private lateinit var permissionHelper: PermissionHelper
    private lateinit var prefs: SharedPreferences
    private var diagnosticDialog: AlertDialog? = null
    private var diagnosticContainer: LinearLayout? = null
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

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        _binding = fr.jnda.android.flashalert.databinding.FragmentSettingsModernBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        permissionHelper = PermissionHelper(requireActivity())
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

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
            val insets = windowInsets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            binding.appBarLayout.updatePadding(top = insets.top)
            windowInsets
        }
    }

    private fun loadPreferences() {
        binding.switchScreenOff.isChecked = prefs.getBoolean("event_screenon", false)
        binding.switchDnd.isChecked = prefs.getBoolean("event_dnd", false)
        binding.switchFlat.isChecked = prefs.getBoolean("event_onlyflat", false)
        binding.switchHighPriority.isChecked = prefs.getBoolean("event_notification_high_priority", false)
        updateHighPrioritySummary(binding.switchHighPriority.isChecked)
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

        binding.switchHighPriority.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("event_notification_high_priority", isChecked) }
            updateHighPrioritySummary(isChecked)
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
                    val needPermission = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()
                    
                    val builder = AlertDialog.Builder(requireContext())
                        .setTitle(R.string.reminder_warning_title)
                        .setMessage(R.string.reminder_warning_message)
                        .setCancelable(false)
                    
                    if (needPermission) {
                        builder.setPositiveButton(R.string.grant_permission) { dialog, _ ->
                            prefs.edit { putBoolean("pref_reminder_enabled", true) }
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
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
                            dialog.dismiss()
                        }
                        builder.setNeutralButton(R.string.activate_without_permission) { dialog, _ ->
                            prefs.edit { putBoolean("pref_reminder_enabled", true) }
                            dialog.dismiss()
                        }
                    } else {
                        builder.setPositiveButton(R.string.btn_continue) { dialog, _ ->
                            prefs.edit { putBoolean("pref_reminder_enabled", true) }
                            dialog.dismiss()
                        }
                    }
                    
                    builder.setNegativeButton(R.string.cancel) { dialog, _ ->
                        buttonView.setOnCheckedChangeListener(null)
                        buttonView.isChecked = false
                        buttonView.setOnCheckedChangeListener(this)
                        prefs.edit { putBoolean("pref_reminder_enabled", false) }
                        dialog.dismiss()
                    }
                    
                    builder.show()
                } else {
                    prefs.edit { putBoolean("pref_reminder_enabled", false) }
                }
            }
        })

        binding.switchReminderVibrate.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("pref_reminder_vibrate", isChecked) }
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
            val currentUri = if (currentUriStr != null) Uri.parse(currentUriStr) else null
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(R.string.select_reminder_sound))
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            }
            ringtonePickerLauncher.launch(intent)
        }

        binding.rowReminderDelay.setOnClickListener {
            val options = arrayOf(1, 2, 5, 10, 15, 30, 60)
            val current = prefs.getInt("pref_reminder_delay", 15)
            val index = options.indexOf(current).takeIf { it >= 0 } ?: 4
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.first_reminder_delay)
                .setSingleChoiceItems(options.map { getString(R.string.minutes_suffix, it) }.toTypedArray(), index) { dialog, which ->
                    val value = options[which]
                    prefs.edit { putInt("pref_reminder_delay", value) }
                    binding.textReminderDelayValue.text = getString(R.string.minutes_suffix, value)
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowReminderInterval.setOnClickListener {
            val options = arrayOf(1, 2, 5, 10, 15, 30, 60)
            val current = prefs.getInt("pref_reminder_interval", 15)
            val index = options.indexOf(current).takeIf { it >= 0 } ?: 4
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.reminder_interval)
                .setSingleChoiceItems(options.map { getString(R.string.minutes_suffix, it) }.toTypedArray(), index) { dialog, which ->
                    val value = options[which]
                    prefs.edit { putInt("pref_reminder_interval", value) }
                    binding.textReminderIntervalValue.text = getString(R.string.minutes_suffix, value)
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowBatteryThreshold.setOnClickListener {
            val options = arrayOf(5, 10, 15, 20, 25, 30)
            val current = prefs.getInt("pref_battery_threshold", 15)
            val index = options.indexOf(current).takeIf { it >= 0 } ?: 2
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.pref_battery_threshold_title)
                .setSingleChoiceItems(options.map { "$it%" }.toTypedArray(), index) { dialog, which ->
                    val value = options[which]
                    prefs.edit { putInt("pref_battery_threshold", value) }
                    binding.textBatteryThresholdValue.text = "$value%"
                    dialog.dismiss()
                    NotificationService.instance?.runCheckReminders()
                }
                .show()
        }

        binding.rowContactsAll.setOnClickListener {
            if (!binding.radioContactsAll.isChecked) {
                binding.radioContactsAll.isChecked = true
                binding.radioContactsOnly.isChecked = false
                prefs.edit {
                    putBoolean("settings_contacts", false)
                    putBoolean("settings_all", true)
                }
            }
        }

        binding.rowContactsOnly.setOnClickListener {
            if (!binding.radioContactsOnly.isChecked) {
                if (!permissionHelper.contactsHasPermission()) {
                    permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
                } else {
                    enableContactsOnly()
                }
            }
        }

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
            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, ProfileListFragment(), "PROFILE_LIST")
                .addToBackStack(null)
                .commit()
        }

        binding.cardTheme.setOnClickListener {
            val alertDialogTheme = AlertDialogThemeSelector()
            alertDialogTheme.show(requireActivity().supportFragmentManager, "tag")
            alertDialogTheme.addDialogCloseListener(object : OnDialogCloseListener {
                override fun onDialogClose() {
                    (requireActivity() as MainActivity).delegate.localNightMode = ThemeSelector.getTheme(requireContext())
                }
            })
        }

        binding.cardDiagnostics.setOnClickListener {
            showPermissionDiagnosticsDialog()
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

    private fun openTemplateConfig(type: String) {
        requireActivity().supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, TemplateConfigFragment.newInstance(type), "TEMPLATE_CONFIG")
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
            showPermissionDiagnosticsDialog()
        } else if (diagnosticDialog?.isShowing == true) {
            refreshDiagnostics()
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
            showPermissionDiagnosticsDialog()
        } else if (diagnosticDialog?.isShowing == true) {
            refreshDiagnostics()
        }
    }

    private fun showPermissionDiagnosticsDialog() {
        val context = requireContext()
        val builder = AlertDialog.Builder(context)
        builder.setTitle(R.string.permission_diagnostic_title)

        val scrollView = androidx.core.widget.NestedScrollView(context).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(container)
        builder.setView(scrollView)

        builder.setPositiveButton(R.string.ok) { dialog, _ -> dialog.dismiss() }
        val dialog = builder.create()
        diagnosticDialog = dialog
        diagnosticContainer = container
        refreshDiagnostics()
        dialog.show()
    }

    private fun requestDiagnosticPermission(action: () -> Unit) {
        isRequestingFromDiagnostics = true
        diagnosticDialog?.dismiss()
        action()
    }

    private fun refreshDiagnostics() {
        val container = diagnosticContainer ?: return
        container.removeAllViews()

        // 1. Camera (Only required for SDK < 30)
        val cameraGranted = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R || permissionHelper.cameraHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_flash_enabled,
            R.string.permission_camera_title,
            R.string.permission_camera_desc,
            cameraGranted
        ) {
            requestDiagnosticPermission {
                permissionHelper.askPermission(Manifest.permission.CAMERA)
            }
        }

        // 2. Notification Access
        val notifGranted = permissionHelper.canReadNotifications()
        addDiagnosticRow(
            container,
            R.drawable.ic_notifications,
            R.string.permission_notification_title,
            R.string.permission_notification_desc,
            notifGranted
        ) {
            requestDiagnosticPermission {
                permissionHelper.buildNotificationServiceAlertDialog().show()
            }
        }

        // 3. SMS
        val smsGranted = permissionHelper.smsHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_sms,
            R.string.permission_sms_title,
            R.string.permission_sms_desc,
            smsGranted
        ) {
            requestDiagnosticPermission {
                permissionHelper.askPermission(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)
            }
        }

        // 4. Calls
        val callGranted = permissionHelper.callHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_call,
            R.string.permission_calls_title,
            R.string.permission_calls_desc,
            callGranted
        ) {
            requestDiagnosticPermission {
                permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
            }
        }

        // 5. Contacts
        val contactsGranted = permissionHelper.contactsHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_contacts_24dp,
            R.string.permission_contacts_title,
            R.string.permission_contacts_desc,
            contactsGranted
        ) {
            requestDiagnosticPermission {
                permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
            }
        }

        // 6. Exact Alarms
        val alarmManager = requireContext().getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarmsGranted = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        addDiagnosticRow(
            container,
            R.drawable.ic_android_24dp,
            R.string.permission_alarms_title,
            R.string.permission_alarms_desc,
            alarmsGranted
        ) {
            requestDiagnosticPermission {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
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
        }
    }

    private fun addDiagnosticRow(
        container: LinearLayout,
        iconRes: Int,
        titleRes: Int,
        descRes: Int,
        isGranted: Boolean,
        onRequest: () -> Unit
    ) {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(8), 0, dpToPx(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val imageView = ImageView(context).apply {
            setImageResource(iconRes)
            layoutParams = LinearLayout.LayoutParams(dpToPx(24), dpToPx(24)).apply {
                marginEnd = dpToPx(16)
            }
            val typedValue = android.util.TypedValue()
            context.theme.resolveAttribute(android.R.attr.colorPrimary, typedValue, true)
            imageTintList = android.content.res.ColorStateList.valueOf(typedValue.data)
        }
        row.addView(imageView)

        val textContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(16)
            }
        }

        val titleView = TextView(context).apply {
            text = getString(titleRes)
            setTextAppearance(android.R.style.TextAppearance_Medium)
            textSize = 15f
        }
        textContainer.addView(titleView)

        val descView = TextView(context).apply {
            text = getString(descRes)
            setTextAppearance(android.R.style.TextAppearance_Small)
            setTextColor(ContextCompat.getColor(context, android.R.color.darker_gray))
        }
        textContainer.addView(descView)
        row.addView(textContainer)

        if (isGranted) {
            val badge = TextView(context).apply {
                text = getString(R.string.permission_status_authorized)
                setTextColor(ContextCompat.getColor(context, android.R.color.holo_green_dark))
                setTextAppearance(android.R.style.TextAppearance_Medium)
                textSize = 14f
                setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
                gravity = android.view.Gravity.CENTER
            }
            row.addView(badge)
        } else {
            val button = com.google.android.material.button.MaterialButton(context).apply {
                text = getString(R.string.btn_grant)
                textSize = 12f
                setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dpToPx(36)
                )
                setOnClickListener {
                    onRequest()
                }
            }
            row.addView(button)
        }

        container.addView(row)

        val separator = android.view.View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(1)
            ).apply {
                topMargin = dpToPx(4)
                bottomMargin = dpToPx(4)
            }
            setBackgroundColor(ContextCompat.getColor(context, android.R.color.darker_gray))
            alpha = 0.2f
        }
        container.addView(separator)
    }

    private fun updateQuietHoursStartDisplay(hour: Int, minute: Int) {
        binding.textQuietHoursStartValue.text = String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    private fun updateQuietHoursEndDisplay(hour: Int, minute: Int) {
        binding.textQuietHoursEndValue.text = String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    private fun updateQuietHoursVisibility(enabled: Boolean) {
        val visibility = if (enabled) android.view.View.VISIBLE else android.view.View.GONE
        binding.dividerQuietHoursStart.visibility = visibility
        binding.rowQuietHoursStart.visibility = visibility
        binding.dividerQuietHoursEnd.visibility = visibility
        binding.rowQuietHoursEnd.visibility = visibility
    }

    private fun dpToPx(dp: Int): Int {
        val density = resources.displayMetrics.density
        return (dp * density).toInt()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        diagnosticDialog = null
        diagnosticContainer = null
        _binding = null
    }
}