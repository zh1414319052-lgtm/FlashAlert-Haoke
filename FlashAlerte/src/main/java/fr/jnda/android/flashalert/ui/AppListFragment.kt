package fr.jnda.android.flashalert.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentAppListBinding
import fr.jnda.android.flashalert.db.AppDatabase
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.poko.AppItem
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar
import android.content.res.ColorStateList
import kotlinx.coroutines.*
import java.util.*
import kotlin.comparisons.compareByDescending
import kotlin.comparisons.thenBy

class AppListFragment : Fragment() {

    private var _binding: FragmentAppListBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var appEntry: AppEntryRepository
    private lateinit var adapter: AppListAdapter
    private var fullAppList = mutableListOf<AppItem>()
    
    private var showSystemApps = false
    private var currentSearch = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAppListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupToolbar()
        setupRecyclerView()
        setupSearch()
        
        val selectorDao = AppDatabase.getAppDataBase(requireContext()).appSelector()
        appEntry = AppEntryRepository(selectorDao)
        loadApps()

        val initialRecyclerBottom = binding.recyclerApps.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.root.findViewById<View>(R.id.app_bar_layout)?.updatePadding(top = insets.top)
            binding.recyclerApps.updatePadding(bottom = initialRecyclerBottom + insets.bottom)
            windowInsets
        }
    }

    private fun setupToolbar() {
        binding.appListToolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        binding.appListToolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        
        binding.btnFilterSystem.setOnClickListener {
            showSystemApps = !showSystemApps
            binding.btnFilterSystem.isChecked = showSystemApps
            updateFilterIcon()
            applyFilter()
        }
        binding.btnFilterSystem.isChecked = showSystemApps
        updateFilterIcon()
    }

    private fun updateFilterIcon() {
        val colorAttr = if (showSystemApps) {
            androidx.appcompat.R.attr.colorPrimary
        } else {
            androidx.appcompat.R.attr.colorControlNormal
        }
        val color = MaterialColors.getColor(binding.btnFilterSystem, colorAttr)
        binding.btnFilterSystem.setIconTint(ColorStateList.valueOf(color))
    }

    private fun setupRecyclerView() {
        adapter = AppListAdapter(requireContext().packageManager, { item, isSelected ->
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                appEntry.updateItemFromPackage(item.packageId, isSelected).join()
                withContext(Dispatchers.Main) {
                    if (_binding != null) {
                        applyFilter()
                    }
                }
            }
        }, { item ->
            showAppOptionsDialog(item)
        })
        binding.recyclerApps.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerApps.adapter = adapter
    }

    private fun setupSearch() {
        binding.searchEditText.addTextChangedListener {
            currentSearch = it?.toString() ?: ""
            applyFilter()
        }
    }

    fun refreshAppList() {
        if (_binding == null) return
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            appEntry.clearAll()
            fullAppList.clear()
            fullAppList = scanInstalledApps(emptyList())
            withContext(Dispatchers.Main) {
                if (_binding != null) {
                    applyFilter()
                }
            }
        }
    }

    private fun loadApps() {
        showLoading(true)
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val dbApps = appEntry.getAllApps()
            fullAppList = scanInstalledApps(dbApps)
            
            withContext(Dispatchers.Main) {
                if (_binding != null) {
                    applyFilter()
                    showLoading(false)
                }
            }
        }
    }

    private suspend fun scanInstalledApps(dbApps: List<AppItem>): MutableList<AppItem> {
        val pm = requireContext().packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        
        val myPackageName = requireContext().packageName
        val dbMap = dbApps.associateBy { it.packageId }
        val scannedApps = mutableListOf<AppItem>()
        val seenPackages = mutableSetOf<String>()
        
        resolveInfos.forEach { resolveInfo ->
            val appInfo = resolveInfo.activityInfo.applicationInfo
            val pkgName = appInfo.packageName
            if (pkgName != myPackageName && seenPackages.add(pkgName)) {
                val existingItem = dbMap[pkgName]
                if (existingItem != null) {
                    scannedApps.add(existingItem)
                } else {
                    val appLabel = try {
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (e: Exception) {
                        pkgName
                    }.ifBlank { pkgName }

                    val appItem = AppItem(
                        appLabel,
                        pkgName,
                        false
                    )
                    scannedApps.add(appItem)
                    appEntry.insertAppItem(appItem)
                }
            }
        }
        return scannedApps
    }

    private fun applyFilter() {
        val pm = requireContext().packageManager
        
        val activePackages = try {
            fr.jnda.android.flashalert.tools.NotificationService.instance?.activeNotifications
                ?.map { it.packageName }
                ?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
        adapter.setActivePackages(activePackages)

        val filtered = fullAppList.filter { app ->
            val matchesSearch = app.name.contains(currentSearch, ignoreCase = true) || 
                              app.packageId.contains(currentSearch, ignoreCase = true)
            
            if (!matchesSearch) return@filter false
            
            if (showSystemApps) return@filter true
            
            try {
                val appInfo = pm.getApplicationInfo(app.packageId, 0)
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            } catch (e: PackageManager.NameNotFoundException) {
                true 
            }
        }.sortedWith(compareByDescending<AppItem> { it.selected }.thenBy { it.name.lowercase() })
        
        adapter.submitList(filtered)
    }

    private fun showLoading(show: Boolean) {
        val dialog = requireActivity().supportFragmentManager.findFragmentByTag("dialog")
        if (show) {
            if (dialog == null) {
                WaitDialogFragment().show(requireActivity().supportFragmentManager, "dialog")
            }
        } else {
            (dialog as? WaitDialogFragment)?.dismiss()
        }
    }

    private fun showAppOptionsDialog(item: AppItem) {
        val options = arrayOf(
            getString(R.string.app_option_choose_profile),
            getString(R.string.app_option_choose_edge_color)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.name)
            .setItems(options) { dialog, which ->
                dialog.dismiss()
                if (which == 0) {
                    showProfileChooserDialog(item)
                } else {
                    showAppColorChooserDialog(item)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAppColorChooserDialog(item: AppItem) {
        val colorNames: Array<CharSequence> = arrayOf(
            getString(R.string.app_edge_color_follow_global),
            getString(R.string.screen_flash_color_white),
            getString(R.string.screen_flash_color_yellow),
            getString(R.string.screen_flash_color_red),
            getString(R.string.screen_flash_color_green),
            getString(R.string.screen_flash_color_blue),
            getString(R.string.screen_flash_color_cyan),
            getString(R.string.screen_flash_color_magenta)
        )
        val colorValues: Array<String?> = arrayOf(
            null,
            "#FFFFFF",
            "#FFD600",
            "#FF1744",
            "#4CAF50",
            "#2979FF",
            "#00E5FF",
            "#E040FB"
        )
        val currentHex = fr.jnda.android.flashalert.tools.ScreenFlashController.getAppCustomColorHex(requireContext(), item.packageId)
        val selectedIndex = colorValues.indexOfFirst { it?.equals(currentHex, ignoreCase = true) == true }
            .let { if (currentHex == null) 0 else if (it >= 0) it else 0 }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.choose_edge_color_for, item.name))
            .setSingleChoiceItems(colorNames, selectedIndex) { dialog, which ->
                fr.jnda.android.flashalert.tools.ScreenFlashController.setAppCustomColorHex(
                    requireContext(),
                    item.packageId,
                    colorValues[which]
                )
                adapter.notifyDataSetChanged()
                if (_binding != null) {
                    Snackbar.make(
                        binding.root,
                        getString(R.string.snackbar_app_color_updated, item.name),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showProfileChooserDialog(item: AppItem) {
        val customProfiles = fr.jnda.android.flashalert.tools.TemplateProvider.getCustomProfiles(requireContext()).toList()
        val profiles = mutableListOf(getString(R.string.default_apps_profile))
        profiles.addAll(customProfiles)

        val currentIndex = if (item.profileId == null || item.profileId == "apps") 0 else profiles.indexOf(item.profileId)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.choose_profile_for, item.name))
            .setSingleChoiceItems(profiles.toTypedArray(), if (currentIndex >= 0) currentIndex else 0) { dialog, which ->
                val selectedProfileId = if (which == 0) "apps" else profiles[which]
                item.profileId = selectedProfileId
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    appEntry.updateProfileFromPackage(item.packageId, selectedProfileId).join()
                    withContext(Dispatchers.Main) {
                        adapter.notifyDataSetChanged()
                        if (_binding != null) {
                            Snackbar.make(binding.root, getString(R.string.snackbar_profile_updated, item.name), Snackbar.LENGTH_SHORT).show()
                        }
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
