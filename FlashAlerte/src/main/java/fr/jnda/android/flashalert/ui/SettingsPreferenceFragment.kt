package fr.jnda.android.flashalert.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.edit
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreference
import androidx.core.view.updatePadding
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
        // Conditions
        binding.switchScreenOff.isChecked = prefs.getBoolean("event_screenon", false)
        binding.switchDnd.isChecked = prefs.getBoolean("event_dnd", false)
        binding.switchFlat.isChecked = prefs.getBoolean("event_onlyflat", false)
        binding.switchHighPriority.isChecked = prefs.getBoolean("event_notification_high_priority", false)
        updateHighPrioritySummary(binding.switchHighPriority.isChecked)

        // Contacts Filter Handling
        val isContactsOnly = prefs.getBoolean("settings_contacts", false)
        if (isContactsOnly && permissionHelper.contactsHasPermission()) {
            binding.radioContactsOnly.isChecked = true
            binding.radioContactsAll.isChecked = false
        } else {
            binding.radioContactsAll.isChecked = true
            binding.radioContactsOnly.isChecked = false
            if (isContactsOnly) {
                // Was checked but permission lost, revert to all
                prefs.edit { putBoolean("settings_contacts", false) }
            }
        }
    }

    private fun setupListeners() {
        // Conditions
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

        // Contact Filters (Mutually Exclusive Logic)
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
                    // Wait for result in onPermissionEvent
                } else {
                    enableContactsOnly()
                }
            }
        }

        // Template Configuration Link
        binding.rowConfigCalls.setOnClickListener {
            openTemplateConfig("call")
        }

        binding.rowConfigSms.setOnClickListener {
            openTemplateConfig("sms")
        }

        binding.rowConfigApps.setOnClickListener {
            openTemplateConfig("apps")
        }

        // Appearance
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
                    // Revert UI if permission denied
                    binding.radioContactsAll.isChecked = true
                    binding.radioContactsOnly.isChecked = false
                    prefs.edit { putBoolean("settings_contacts", false) }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}