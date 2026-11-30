package fr.jnda.android.flashalert.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.tools.TemplateProvider

class ProfileListFragment : Fragment() {

    private lateinit var recyclerProfiles: RecyclerView
    private lateinit var adapter: ProfileListAdapter
    private var profilesList = mutableListOf<String>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_profile_list, container, false)
        
        val toolbar = view.findViewById<androidx.appcompat.widget.Toolbar>(R.id.profile_list_toolbar)
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        recyclerProfiles = view.findViewById(R.id.recycler_profiles)
        recyclerProfiles.layoutManager = LinearLayoutManager(requireContext())
        adapter = ProfileListAdapter()
        recyclerProfiles.adapter = adapter

        val fab = view.findViewById<View>(R.id.fab_add_profile)
        val initialRecyclerBottom = recyclerProfiles.paddingBottom
        val initialFabBottomMargin = (fab.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.findViewById<View>(R.id.app_bar_layout).updatePadding(top = insets.top)
            recyclerProfiles.updatePadding(bottom = initialRecyclerBottom + insets.bottom)
            (fab.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = initialFabBottomMargin + insets.bottom
                fab.layoutParams = lp
            }
            windowInsets
        }

        fab.setOnClickListener {
            showAddProfileDialog()
        }

        return view
    }

    override fun onResume() {
        super.onResume()
        loadProfiles()
    }

    private fun loadProfiles() {
        profilesList.clear()
        profilesList.add("call")
        profilesList.add("sms")
        profilesList.add("apps")
        
        val customProfiles = TemplateProvider.getCustomProfiles(requireContext())
        profilesList.addAll(customProfiles)
        
        adapter.notifyDataSetChanged()
    }

    private fun showAddProfileDialog() {
        val ctx = requireContext()
        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = android.widget.FrameLayout(ctx).apply {
            setPadding(pad, pad / 2, pad, 0)
        }
        val input = EditText(ctx).apply {
            hint = getString(R.string.profile_name_hint)
            isSingleLine = true
        }
        container.addView(input)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.new_profile)
            .setView(container)
            .setPositiveButton(R.string.btn_add) { _, _ ->
                val profileName = input.text.toString().trim()
                val reserved = setOf("call", "sms", "apps", "default")
                if (profileName.isEmpty()) return@setPositiveButton
                if (reserved.contains(profileName.lowercase()) || profilesList.any { it.equals(profileName, ignoreCase = true) }) {
                    view?.let {
                        com.google.android.material.snackbar.Snackbar.make(
                            it,
                            R.string.profile_name_duplicate,
                            com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                        ).show()
                    }
                    return@setPositiveButton
                }
                TemplateProvider.addCustomProfile(ctx, profileName)
                loadProfiles()
                view?.let {
                    com.google.android.material.snackbar.Snackbar.make(
                        it,
                        getString(R.string.profile_added, profileName),
                        com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteProfile(profileId: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_profile_title)
            .setMessage(R.string.delete_profile_confirmation)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                TemplateProvider.removeCustomProfile(requireContext(), profileId)
                loadProfiles()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openTemplateConfig(profileId: String) {
        val tx = requireActivity().supportFragmentManager.beginTransaction()
        val motionOn = try {
            android.provider.Settings.Global.getFloat(
                requireContext().contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
        if (motionOn) {
            tx.setCustomAnimations(
                R.anim.beacon_slide_in_right,
                R.anim.beacon_slide_out_left,
                R.anim.beacon_slide_in_left,
                R.anim.beacon_slide_out_right
            )
        }
        tx.replace(R.id.fragment_container, TemplateConfigFragment.newInstance(profileId), "TEMPLATE_CONFIG")
            .addToBackStack(null)
            .commit()
    }

    inner class ProfileListAdapter : RecyclerView.Adapter<ProfileListAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val nameText: TextView = view.findViewById(R.id.profile_name)
            val subtitleText: TextView = view.findViewById(R.id.profile_subtitle)
            val iconBadge: View = view.findViewById(R.id.badge_profile_icon)
            val iconImg: android.widget.ImageView = view.findViewById(R.id.img_profile_icon)
            val chevronImg: View = view.findViewById(R.id.img_profile_chevron)
            val btnDelete: ImageButton = view.findViewById(R.id.btn_delete_profile)

            init {
                view.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION && pos < profilesList.size) {
                        openTemplateConfig(profilesList[pos])
                    }
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_profile, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val ctx = holder.itemView.context
            val profileId = profilesList[position]
            val isBuiltin = profileId == "call" || profileId == "sms" || profileId == "apps"
            val displayName = when (profileId) {
                "call" -> getString(R.string.event_call)
                "sms" -> getString(R.string.event_sms)
                "apps" -> getString(R.string.event_apps)
                else -> profileId
            }
            holder.nameText.text = displayName
            holder.subtitleText.setText(if (isBuiltin) R.string.profile_builtin_badge else R.string.profile_custom_badge)

            val iconRes = when (profileId) {
                "call" -> R.drawable.ic_call
                "sms" -> R.drawable.ic_sms
                "apps" -> R.drawable.ic_notifications
                else -> R.drawable.ic_flash_enabled
            }
            holder.iconImg.setImageResource(iconRes)
            holder.iconBadge.setBackgroundResource(
                if (isBuiltin) R.drawable.bg_icon_badge_neutral else R.drawable.bg_icon_badge_amber
            )
            val iconTint = androidx.core.content.ContextCompat.getColor(
                ctx,
                if (isBuiltin) R.color.beacon_text_secondary else R.color.beacon_amber_ink
            )
            androidx.core.widget.ImageViewCompat.setImageTintList(
                holder.iconImg,
                android.content.res.ColorStateList.valueOf(iconTint)
            )

            if (isBuiltin) {
                holder.btnDelete.visibility = View.GONE
                holder.chevronImg.visibility = View.VISIBLE
            } else {
                holder.btnDelete.visibility = View.VISIBLE
                holder.chevronImg.visibility = View.GONE
                holder.btnDelete.setOnClickListener {
                    deleteProfile(profileId)
                }
            }
        }

        override fun getItemCount() = profilesList.size
    }
}
