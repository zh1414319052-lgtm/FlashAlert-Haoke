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

        binding.switchReminder.isChecked = prefs.getBoolean("pref_reminder_enabled", false)
        binding.textReminderDelayValue.text = getString(R.string.minutes_suffix, prefs.getInt("pref_reminder_delay", 15))
        binding.textReminderIntervalValue.text = getString(R.string.minutes_suffix, prefs.getInt("pref_reminder_interval", 15))

        val soundMode = prefs.getString("pref_reminder_sound_mode", "flash")
        updateReminderSoundModeSummary(soundMode)
        val soundUriStr = prefs.getString("pref_reminder_sound_uri", null)
        updateReminderSoundSummary(soundUriStr)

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

        binding.rowReminderSoundMode.setOnClickListener {
            val modes = arrayOf("flash", "sound", "both")
            val modeLabels = arrayOf(
                getString(R.string.reminder_sound_mode_flash),
                getString(R.string.reminder_sound_mode_sound),
                getString(R.string.reminder_sound_mode_both)
            )
            val currentMode = prefs.getString("pref_reminder_sound_mode", "flash")
            val currentIndex = modes.indexOf(currentMode).takeIf { it >= 0 } ?: 0

            AlertDialog.Builder(requireContext())
                .setTitle(R.string.pref_reminder_sound_mode_title)
                .setSingleChoiceItems(modeLabels, currentIndex) { dialog, which ->
                    val selectedMode = modes[which]
                    prefs.edit { putString("pref_reminder_sound_mode", selectedMode) }
                    updateReminderSoundModeSummary(selectedMode)
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowReminderSound.setOnClickListener {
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
    }

    private fun updateReminderSoundModeSummary(mode: String?) {
        val summaryRes = when (mode) {
            "sound" -> R.string.reminder_sound_mode_sound
            "both" -> R.string.reminder_sound_mode_both
            else -> R.string.reminder_sound_mode_flash
        }
        binding.textReminderSoundModeValue.text = getString(summaryRes)
    }

    private fun updateReminderSoundSummary(uriStr: String?) {
        if (uriStr == null) {
            binding.textReminderSoundValue.text = "Silent"
            return
        }
        val uri = Uri.parse(uriStr)
        try {
            val ringtone = RingtoneManager.getRingtone(requireContext(), uri)
            binding.textReminderSoundValue.text = ringtone.getTitle(requireContext())
        } catch (e: Exception) {
            binding.textReminderSoundValue.text = "Default"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}