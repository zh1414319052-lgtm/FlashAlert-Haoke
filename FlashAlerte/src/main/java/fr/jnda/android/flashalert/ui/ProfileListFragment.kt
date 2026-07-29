package fr.jnda.android.flashalert.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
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

        ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.findViewById<View>(R.id.app_bar_layout).updatePadding(top = insets.top)
            windowInsets
        }

        recyclerProfiles = view.findViewById(R.id.recycler_profiles)
        recyclerProfiles.layoutManager = LinearLayoutManager(requireContext())
        adapter = ProfileListAdapter()
        recyclerProfiles.adapter = adapter

        view.findViewById<View>(R.id.fab_add_profile).setOnClickListener {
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
        val input = EditText(requireContext())
        input.hint = getString(R.string.profile_name_hint)
        
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.new_profile)
            .setView(input)
            .setPositiveButton(R.string.btn_add) { _, _ ->
                val profileName = input.text.toString().trim()
                if (profileName.isNotEmpty() && !profilesList.contains(profileName)) {
                    TemplateProvider.addCustomProfile(requireContext(), profileName)
                    loadProfiles()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteProfile(profileId: String) {
        AlertDialog.Builder(requireContext())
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
        requireActivity().supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, TemplateConfigFragment.newInstance(profileId), "TEMPLATE_CONFIG")
            .addToBackStack(null)
            .commit()
    }

    inner class ProfileListAdapter : RecyclerView.Adapter<ProfileListAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val nameText: TextView = view.findViewById(R.id.profile_name)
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
            val profileId = profilesList[position]
            val displayName = when (profileId) {
                "call" -> getString(R.string.event_call)
                "sms" -> getString(R.string.event_sms)
                "apps" -> getString(R.string.event_apps)
                else -> profileId
            }
            holder.nameText.text = displayName
            
            if (profileId == "call" || profileId == "sms" || profileId == "apps") {
                holder.btnDelete.visibility = View.GONE
            } else {
                holder.btnDelete.visibility = View.VISIBLE
                holder.btnDelete.setOnClickListener {
                    deleteProfile(profileId)
                }
            }
        }

        override fun getItemCount() = profilesList.size
    }
}
